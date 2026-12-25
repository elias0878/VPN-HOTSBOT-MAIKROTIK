package com.agon.app.server

import android.content.Context
import com.agon.app.data.ConfigRepository
import com.agon.app.db.VoucherAuthResult
import com.agon.app.db.VoucherRepository
import com.agon.app.model.AdminCredentials
import com.agon.app.model.BlockedClientRecord
import com.agon.app.model.ClientRestriction
import com.agon.app.model.ClientSession
import com.agon.app.model.ClientStatus
import com.agon.app.model.LoginCustomization
import com.agon.app.model.PortalConfig
import com.agon.app.model.RestrictionType
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherProfile
import com.agon.app.model.VoucherStatus
import com.agon.app.root.ClientIdentityResolver
import com.agon.app.root.IptablesController
import com.agon.app.root.TetheringController
import com.agon.app.root.TrafficControlManager
import com.agon.app.root.computeClientStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket

data class TrafficDelta(
    val bytesDown: Long,
    val bytesUp: Long,
    val rateDownKbps: Double,
    val rateUpKbps: Double
)

class MikrotikHttpServer(
    private val appContext: Context,
    private val repository: VoucherRepository,
    private val iptablesController: IptablesController,
    private val tcManager: TrafficControlManager,
    private val tetheringController: TetheringController,
    private val identityResolver: ClientIdentityResolver,
    private val dnsFilterServer: DnsFilterServer,
    private val configRepository: ConfigRepository,
    private val adminSessionManager: AdminSessionManager
) {

    companion object {
        const val HTTPS_PORT = 8443
        private const val KEYSTORE_PASSWORD = "android"
        private const val KEYSTORE_ASSET = "mt_tls_keystore.jks"
    }

    /** Set by CaptivePortalService to rebuild iptables/DNS rules immediately on client changes. */
    var onRulesDirty: (suspend () -> Unit)? = null

    private var serverSocket: ServerSocket? = null
    private var secureServerSocket: SSLServerSocket? = null
    private var serverJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isHttpsEnabled = MutableStateFlow(false)
    val isHttpsEnabled: StateFlow<Boolean> = _isHttpsEnabled.asStateFlow()

    private val _activeSessions = MutableStateFlow<Map<String, ClientSession>>(emptyMap())
    val activeSessions: StateFlow<Map<String, ClientSession>> = _activeSessions.asStateFlow()

    private val sessionMap = ConcurrentHashMap<String, ClientSession>() // IP -> session
    private val macToIp = ConcurrentHashMap<String, String>()           // MAC -> IP (dedup)

    private val config: PortalConfig get() = configRepository.configFlow.value
    private val customization: LoginCustomization get() = configRepository.loginCustomizationFlow.value

    fun getHttpsRedirectPort(): Int = if (_isHttpsEnabled.value) HTTPS_PORT else config.serverPort

    fun start() {
        if (_isRunning.value) return
        serverJob = scope.launch {
            try {
                val port = config.serverPort.coerceIn(1, 65535)
                serverSocket = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", port))
                }
                secureServerSocket = buildSslServerSocket(HTTPS_PORT).also {
                    _isHttpsEnabled.value = (it != null)
                }
                _isRunning.value = true

                launch {
                    while (isActive && serverSocket?.isClosed == false) {
                        val client = serverSocket?.accept() ?: break
                        launch { handleClient(client) }
                    }
                }
                secureServerSocket?.let { sslSocket ->
                    launch {
                        while (isActive && !sslSocket.isClosed) {
                            val client = try { sslSocket.accept() } catch (e: Exception) { break }
                            launch { handleClient(client) }
                        }
                    }
                }
            } catch (e: Exception) {
                _isRunning.value = false
            } finally {
                if (!_isRunning.value) _isHttpsEnabled.value = false
            }
        }
    }

    private fun buildSslServerSocket(port: Int): SSLServerSocket? = try {
        val keyStore = KeyStore.getInstance("PKCS12")
        appContext.assets.open(KEYSTORE_ASSET).use { keyStore.load(it, KEYSTORE_PASSWORD.toCharArray()) }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(keyStore, KEYSTORE_PASSWORD.toCharArray())
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(kmf.keyManagers, null, null)
        val socket = ctx.serverSocketFactory.createServerSocket(port, 50, InetAddress.getByName("0.0.0.0")) as SSLServerSocket
        socket.enabledProtocols = socket.enabledProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
        socket.needClientAuth = false
        socket
    } catch (e: Exception) { null }

    fun stop() {
        try { serverSocket?.close() } catch (e: Exception) {}
        try { secureServerSocket?.close() } catch (e: Exception) {}
        serverJob?.cancel()
        serverSocket = null
        secureServerSocket = null
        _isRunning.value = false
        _isHttpsEnabled.value = false
    }

    fun restart() { stop(); start() }

    // -----------------------------------------------------------------------------------------
    // Client registry: dedup by MAC, enrich with DHCP hostname + vendor, accurate status
    // -----------------------------------------------------------------------------------------

    @Synchronized
    fun ensureClientSession(ip: String, mac: String?, hostname: String? = null): ClientSession {
        val now = System.currentTimeMillis()
        val cleanMac = mac?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.contains(":") && it != "00:00:00:00:00:00" }
        var changed = false

        // Deduplicate: if this MAC already has a session under a different IP, retire the old one.
        if (cleanMac != null) {
            val previousIp = macToIp[cleanMac]
            if (previousIp != null && previousIp != ip && sessionMap.containsKey(previousIp)) {
                sessionMap.remove(previousIp)
                changed = true
            }
            macToIp[cleanMac] = ip
        }

        val existing = sessionMap[ip]
        val resolved = if (existing == null) {
            val created = ClientSession(
                ipAddress = ip,
                macAddress = cleanMac.orEmpty(),
                hostname = hostname.orEmpty(),
                vendor = "",
                isAuthenticated = false,
                lastSeenTime = now
            )
            sessionMap[ip] = identityResolver.enrich(created)
            changed = true
            sessionMap[ip]!!
        } else {
            val enriched = identityResolver.enrich(
                existing.copy(
                    macAddress = cleanMac ?: existing.macAddress,
                    hostname = hostname?.takeIf { it.isNotBlank() } ?: existing.hostname,
                    lastSeenTime = now
                )
            )
            if (enriched != existing) { sessionMap[ip] = enriched; changed = true }
            sessionMap[ip]!!
        }
        if (changed) _activeSessions.value = HashMap(sessionMap)
        return resolved
    }

    @Synchronized
    fun removeStaleClientSessions(activeIps: Set<String>, offlineAfterMs: Long = 120_000L) {
        val now = System.currentTimeMillis()
        var changed = false
        val iterator = sessionMap.entries.iterator()
        while (iterator.hasNext()) {
            val (ip, s) = iterator.next()
            if (!s.isAuthenticated && ip !in activeIps && now - s.lastSeenTime > offlineAfterMs) {
                iterator.remove()
                if (s.macAddress.isNotBlank()) macToIp.remove(s.macAddress)
                changed = true
            }
        }
        if (changed) _activeSessions.value = HashMap(sessionMap)
    }

    fun getAuthenticatedClients(): Map<String, String?> =
        sessionMap.filterValues { it.isAuthenticated }
            .mapValues { (_, s) -> s.macAddress.takeIf { it.contains(":") } }

    fun clientStatus(ip: String): ClientStatus {
        val session = sessionMap[ip] ?: return ClientStatus.OFFLINE
        val voucher = session.voucherCode?.let { repository.getVoucherByCode(it) }
        return computeClientStatus(session, voucher, configRepository.blockedClientsFlow.value.contains(ip))
    }

    /** One StateFlow emission per monitoring tick instead of N emissions per client. */
    @Synchronized
    fun updateClientTrafficStatsBatch(updates: Map<String, TrafficDelta>) {
        if (updates.isEmpty()) return
        for ((ip, d) in updates) {
            val current = sessionMap[ip] ?: continue
            sessionMap[ip] = current.copy(
                bytesDown = current.bytesDown + d.bytesDown,
                bytesUp = current.bytesUp + d.bytesUp,
                currentRateDownKbps = d.rateDownKbps,
                currentRateUpKbps = d.rateUpKbps,
                lastSeenTime = System.currentTimeMillis()
            )
        }
        _activeSessions.value = HashMap(sessionMap)
    }

    fun updateClientSpeedLimit(ip: String, downKbps: Int, upKbps: Int) {
        val current = sessionMap[ip] ?: return
        sessionMap[ip] = current.copy(
            speedLimitDownKbps = downKbps,
            speedLimitUpKbps = upKbps,
            isThrottled = downKbps > 0 || upKbps > 0
        )
        _activeSessions.value = HashMap(sessionMap)
    }

    // -----------------------------------------------------------------------------------------
    // HTTP / HTTPS request handling
    // -----------------------------------------------------------------------------------------

    private suspend fun handleClient(socket: Socket) = withContext(Dispatchers.IO) {
        val clientIp = socket.inetAddress.hostAddress ?: "127.0.0.1"
        try {
            socket.soTimeout = 15000
            val request = parseRequest(socket.getInputStream()) ?: run { socket.close(); return@withContext }
            val output = socket.getOutputStream()
            val path = request.path.trimEnd('/').ifEmpty { "/" }
            val method = request.method.uppercase(Locale.ROOT)

            if (path == "/admin" || path.startsWith("/admin/")) {
                handleAdminRequest(request.copy(path = path), output)
                socket.close()
                return@withContext
            }

            val mac = tetheringController.resolveMacForIp(clientIp)
            val hostHeader = request.headers["host"]?.substringBefore(':')
            ensureClientSession(clientIp, mac, identityResolver.hostnameFor(mac))

            val blockedRecord = configRepository.blockedRecordsFlow.value.firstOrNull { it.ip == clientIp }
            if (blockedRecord != null) {
                sendHtmlResponse(output, 403, "Forbidden", PortalTemplateEngine.renderBlockedPage(clientIp, blockedRecord.reason, customization))
                socket.close()
                return@withContext
            }

            // Per-client domain/keyword check on plain HTTP (defense in depth alongside DNS filter)
            val domainRules = configRepository.restrictionsFor(clientIp)
                .filter { it.type == RestrictionType.DOMAIN || it.type == RestrictionType.KEYWORD }
            if (domainRules.isNotEmpty() && !hostHeader.isNullOrBlank()) {
                val host = hostHeader.lowercase(Locale.ROOT)
                val matched = domainRules.any { r ->
                    val t = r.target.lowercase(Locale.ROOT).trimStart('.')
                    (r.type == RestrictionType.DOMAIN && (host == t || host.endsWith(".$t"))) ||
                        (r.type == RestrictionType.KEYWORD && host.contains(t))
                }
                if (matched && !isLocalPortalHost(host, config.gatewayIp)) {
                    sendHtmlResponse(output, 403, "Forbidden", PortalTemplateEngine.renderBlockedPage(clientIp, "الموقع محظور لهذا الجهاز", customization))
                    socket.close()
                    return@withContext
                }
            }

            if (isCaptiveProbe(path)) {
                val currentSession = sessionMap[clientIp]
                if (currentSession != null && currentSession.isAuthenticated) {
                    sendCaptiveSuccess(output, path, method)
                } else {
                    sendRedirect(output, "/login")
                }
                socket.close()
                return@withContext
            }

            when {
                path == "/" || path == "/login" || path == "/index.html" -> {
                    if (method == "POST") handleLoginPost(clientIp, request, output)
                    else handleLoginGet(clientIp, output)
                }
                path == "/status" || path == "/rstatus" -> handleStatusGet(clientIp, output)
                path == "/logout" -> { disconnectClient(clientIp); sendRedirect(output, "/login") }
                path == "/api/login" && method == "POST" -> handleApiLogin(clientIp, request, output)
                path == "/api/status" -> handleApiStatus(clientIp, output)
                path == "/api/logout" -> { disconnectClient(clientIp); sendJsonResponse(output, 200, """{"success":true}""") }
                path == "/api/clients" -> handleApiClients(output)
                path == "/api/speedtest" -> handleSpeedTest(output)
                else -> sendRedirect(
                    output,
                    if (sessionMap[clientIp]?.isAuthenticated == true) "/status" else "/login"
                )
            }
        } catch (e: Exception) {
            // disconnect / timeout
        } finally {
            try { socket.close() } catch (e: Exception) {}
        }
    }

    private fun isLocalPortalHost(host: String, gateway: String): Boolean =
        host == gateway || host == "127.0.0.1" || host == "localhost" ||
            host == configRepository.configFlow.value.gatewayIp

    // -----------------------------------------------------------------------------------------
    // ADMIN PANEL
    // -----------------------------------------------------------------------------------------

    private suspend fun handleAdminRequest(request: HttpRequest, output: OutputStream) {
        val path = request.path
        val method = request.method.uppercase(Locale.ROOT)
        val cookieToken = request.cookies[AdminSessionManager.COOKIE_NAME]

        if (path == "/admin/login") {
            if (method == "POST") {
                val username = request.params["username"]?.trim().orEmpty()
                val password = request.params["password"].orEmpty()
                val creds = configRepository.credentialsFlow.value
                if (username == creds.username && password == creds.password) {
                    val token = adminSessionManager.createSession()
                    sendRedirectWithCookie(output, "/admin/dashboard", "${AdminSessionManager.COOKIE_NAME}=$token; Path=/; HttpOnly; SameSite=Lax")
                } else {
                    sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderLoginPage(config.companyName, "اسم المستخدم أو كلمة المرور غير صحيحة"))
                }
            } else {
                if (adminSessionManager.isValid(cookieToken)) sendRedirect(output, "/admin/dashboard")
                else sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderLoginPage(config.companyName))
            }
            return
        }
        if (path == "/admin/logout") {
            adminSessionManager.invalidate(cookieToken)
            sendRedirectWithCookie(output, "/admin/login", "${AdminSessionManager.COOKIE_NAME}=deleted; Path=/; Max-Age=0; HttpOnly; SameSite=Lax")
            return
        }
        if (!adminSessionManager.isValid(cookieToken)) { sendRedirect(output, "/admin/login"); return }

        when {
            path == "/admin" || path == "/admin/dashboard" -> {
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderDashboard(
                    config, repository.getAllVouchersSync(), repository.getAllProfilesSync(),
                    sessionMap.values.toList(), _isRunning.value
                ))
            }

            path == "/admin/vouchers" && method == "GET" ->
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderVouchers(
                    config, repository.getAllVouchersSync(), repository.getAllProfilesSync(), request.params["msg"]))

            path == "/admin/vouchers/edit" && method == "GET" -> {
                val voucher = request.params["code"]?.let { repository.getVoucherByCode(it) }
                if (voucher == null) sendRedirect(output, "/admin/vouchers")
                else sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderVoucherEdit(config, voucher, repository.getAllProfilesSync()))
            }

            path == "/admin/vouchers/create" && method == "POST" -> {
                val code = request.params["code"]?.trim().orEmpty()
                if (code.isNotBlank()) {
                    val profile = request.params["profileId"]?.let { repository.getProfileById(it) }
                    repository.insertVoucher(Voucher(
                        code = code.uppercase(Locale.ROOT),
                        profileName = profile?.name ?: "Custom",
                        timeLimitMinutes = request.params["timeLimitMinutes"]?.toIntOrNull() ?: (profile?.timeLimitMinutes ?: 60),
                        dataLimitMb = request.params["dataLimitMb"]?.toLongOrNull() ?: (profile?.dataLimitMb ?: 1024L),
                        downloadSpeedKbps = request.params["downloadSpeedKbps"]?.toIntOrNull() ?: (profile?.downloadSpeedKbps ?: 2048),
                        uploadSpeedKbps = request.params["uploadSpeedKbps"]?.toIntOrNull() ?: (profile?.uploadSpeedKbps ?: 1024),
                        status = VoucherStatus.UNUSED,
                        customerNotes = request.params["customerNotes"] ?: ""
                    ))
                }
                sendRedirect(output, "/admin/vouchers?msg=Voucher+created")
            }

            path == "/admin/vouchers/batch" && method == "POST" -> {
                val profile = request.params["profileId"]?.let { repository.getProfileById(it) }
                    ?: VoucherProfile.DEFAULT_PROFILES.first()
                val count = request.params["count"]?.toIntOrNull()?.coerceIn(1, 500) ?: 10
                repository.generateBatchVouchers(count, profile, request.params["prefix"]?.ifBlank { "MT-" } ?: "MT-", 6, request.params["notes"] ?: "")
                sendRedirect(output, "/admin/vouchers?msg=$count+vouchers+generated")
            }

            path == "/admin/vouchers/edit" && method == "POST" -> {
                val code = request.params["code"].orEmpty()
                if (code.isNotBlank()) {
                    val status = try { VoucherStatus.valueOf(request.params["status"] ?: "UNUSED") } catch (e: Exception) { VoucherStatus.UNUSED }
                    repository.editVoucher(
                        code, request.params["profileName"] ?: "Default Plan",
                        request.params["timeLimitMinutes"]?.toIntOrNull() ?: 0,
                        request.params["dataLimitMb"]?.toLongOrNull() ?: 0L,
                        request.params["downloadSpeedKbps"]?.toIntOrNull() ?: 0,
                        request.params["uploadSpeedKbps"]?.toIntOrNull() ?: 0,
                        request.params["simultaneousDevices"]?.toIntOrNull() ?: 1,
                        status, request.params["customerNotes"] ?: ""
                    )
                    if (status == VoucherStatus.REVOKED || status == VoucherStatus.EXPIRED) adminKickByVoucherCode(code)
                }
                sendRedirect(output, "/admin/vouchers?msg=Voucher+updated")
            }

            path == "/admin/vouchers/extend" && method == "POST" -> {
                val code = request.params["code"].orEmpty()
                val minutes = request.params["minutes"]?.toIntOrNull() ?: 0
                val mb = request.params["mb"]?.toLongOrNull() ?: 0L
                if (code.isNotBlank()) {
                    if (minutes > 0) repository.extendVoucherTime(code, minutes)
                    if (mb > 0) repository.extendVoucherData(code, mb)
                }
                sendRedirect(output, "/admin/vouchers?msg=Voucher+extended")
            }

            path == "/admin/vouchers/revoke" && method == "POST" -> {
                val code = request.params["code"].orEmpty()
                if (code.isNotBlank()) { repository.revokeVoucher(code); adminKickByVoucherCode(code) }
                sendRedirect(output, "/admin/vouchers?msg=Voucher+revoked")
            }

            path == "/admin/vouchers/delete" && method == "POST" -> {
                request.params["id"]?.toLongOrNull()?.let { repository.deleteVoucher(it) }
                sendRedirect(output, "/admin/vouchers?msg=Voucher+deleted")
            }

            path == "/admin/vouchers/deleteall" && method == "POST" -> {
                repository.deleteAllVouchers()
                sendRedirect(output, "/admin/vouchers?msg=All+vouchers+cleared")
            }

            path == "/admin/profiles" && method == "GET" -> {
                val profiles = repository.getAllProfilesSync()
                val editing = request.params["edit"]?.let { id -> profiles.firstOrNull { it.id == id } }
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderProfiles(config, profiles, editing))
            }

            path == "/admin/profiles/save" && method == "POST" -> {
                val name = request.params["name"]?.trim().orEmpty()
                if (name.isNotBlank()) {
                    val id = request.params["id"]?.ifBlank { null } ?: "prof_${UUID.randomUUID().toString().take(8)}"
                    repository.saveProfile(VoucherProfile(
                        id = id, name = name,
                        timeLimitMinutes = request.params["timeLimitMinutes"]?.toIntOrNull() ?: 60,
                        dataLimitMb = request.params["dataLimitMb"]?.toLongOrNull() ?: 1024L,
                        downloadSpeedKbps = request.params["downloadSpeedKbps"]?.toIntOrNull() ?: 2048,
                        uploadSpeedKbps = request.params["uploadSpeedKbps"]?.toIntOrNull() ?: 1024,
                        priceDisplay = request.params["priceDisplay"] ?: "Free",
                        description = request.params["description"] ?: ""
                    ))
                }
                sendRedirect(output, "/admin/profiles")
            }

            path == "/admin/profiles/delete" && method == "POST" -> {
                request.params["profileId"]?.takeIf { it.isNotBlank() }?.let { repository.deleteProfile(it) }
                sendRedirect(output, "/admin/profiles")
            }

            // ---- CLIENTS + PER-CLIENT SPEED / RESTRICTIONS ----
            path == "/admin/clients" && method == "GET" -> {
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderClients(
                    config = config,
                    sessions = sessionMap.values.sortedBy { it.ipAddress },
                    statuses = sessionMap.keys.associateWith { clientStatus(it) },
                    blockedRecords = configRepository.blockedRecordsFlow.value,
                    restrictions = configRepository.restrictionsFlow.value,
                    profiles = repository.getAllProfilesSync()
                ))
            }

            path == "/admin/clients/kick" && method == "POST" -> {
                request.params["ip"]?.takeIf { it.isNotBlank() }?.let { adminKickClient(it) }
                sendRedirect(output, "/admin/clients")
            }

            path == "/admin/clients/block" && method == "POST" -> {
                val ip = request.params["ip"].orEmpty()
                if (ip.isNotBlank()) {
                    val s = sessionMap[ip]
                    configRepository.blockClient(ip, s?.macAddress.orEmpty(), s?.displayName.orEmpty(), request.params["reason"] ?: "حظر من قِبل المدير")
                    adminKickClient(ip)
                    onRulesDirty?.invoke()
                }
                sendRedirect(output, "/admin/clients")
            }

            path == "/admin/clients/unblock" && method == "POST" -> {
                val ip = request.params["ip"].orEmpty()
                if (ip.isNotBlank()) { configRepository.unblockClient(ip); onRulesDirty?.invoke() }
                sendRedirect(output, "/admin/clients")
            }

            path == "/admin/clients/authorize" && method == "POST" -> {
                val ip = request.params["ip"].orEmpty()
                val mac = request.params["mac"].orEmpty()
                val profile = request.params["profileId"]?.let { repository.getProfileById(it) }
                    ?: repository.getAllProfilesSync().firstOrNull() ?: VoucherProfile.DEFAULT_PROFILES.first()
                val down = request.params["downKbps"]?.toIntOrNull() ?: profile.downloadSpeedKbps
                val up = request.params["upKbps"]?.toIntOrNull() ?: profile.uploadSpeedKbps
                if (ip.isNotBlank()) {
                    configRepository.unblockClient(ip)
                    val code = "MANUAL-${(1000..9999).random()}"
                    repository.insertVoucher(Voucher(
                        code = code, profileName = profile.name,
                        timeLimitMinutes = profile.timeLimitMinutes, dataLimitMb = profile.dataLimitMb,
                        downloadSpeedKbps = down, uploadSpeedKbps = up,
                        status = VoucherStatus.ACTIVE, boundIp = ip, boundMac = mac.ifBlank { null },
                        customerNotes = "Admin Manual Bypass"
                    ))
                    tcManager.applyBandwidthLimit(config.hotspotInterface, ip, down, up)
                    ensureClientSession(ip, mac.ifBlank { null })
                    manuallyAuthorizeClient(ip, mac, code, profile.copy(downloadSpeedKbps = down, uploadSpeedKbps = up))
                    onRulesDirty?.invoke()
                }
                sendRedirect(output, "/admin/clients")
            }

            path == "/admin/clients/speed" && method == "POST" -> {
                val ip = request.params["ip"].orEmpty()
                val down = (request.params["downKbps"]?.toIntOrNull() ?: 0).coerceIn(0, 1_000_000)
                val up = (request.params["upKbps"]?.toIntOrNull() ?: 0).coerceIn(0, 1_000_000)
                if (ip.isNotBlank()) applyClientSpeed(ip, down, up)
                sendRedirect(output, "/admin/clients")
            }

            path == "/admin/clients/restrictions" && method == "GET" -> {
                val key = request.params["ip"].orEmpty()
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderRestrictions(
                    config, key, configRepository.restrictionsFlow.value.filter { it.clientKey == key || it.clientKey == "*" }
                ))
            }

            path == "/admin/clients/restrictions/add" && method == "POST" -> {
                val key = request.params["clientKey"]?.trim().orEmpty()
                val type = try { RestrictionType.valueOf(request.params["type"] ?: "DOMAIN") } catch (e: Exception) { RestrictionType.DOMAIN }
                val target = request.params["target"]?.trim().orEmpty()
                if (key.isNotBlank() && target.isNotBlank()) {
                    configRepository.addRestriction(key, type, target, request.params["note"] ?: "")
                    onRulesDirty?.invoke()
                    dnsFilterServer.start()
                }
                sendRedirect(output, "/admin/clients/restrictions?ip=${java.net.URLEncoder.encode(key, "UTF-8")}")
            }

            path == "/admin/clients/restrictions/delete" && method == "POST" -> {
                val key = request.params["clientKey"].orEmpty()
                request.params["id"]?.let { configRepository.removeRestriction(it) }
                onRulesDirty?.invoke()
                sendRedirect(output, "/admin/clients/restrictions?ip=${java.net.URLEncoder.encode(key, "UTF-8")}")
            }

            path == "/admin/clients/restrictions/toggle" && method == "POST" -> {
                val key = request.params["clientKey"].orEmpty()
                request.params["id"]?.let { configRepository.toggleRestriction(it) }
                onRulesDirty?.invoke()
                sendRedirect(output, "/admin/clients/restrictions?ip=${java.net.URLEncoder.encode(key, "UTF-8")}")
            }

            // ---- FULL LOGIN PAGE CUSTOMIZATION ----
            path == "/admin/appearance" && method == "GET" -> {
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderAppearance(
                    config, configRepository.loginCustomizationFlow.value, request.params["msg"]))
            }

            path == "/admin/appearance/save" && method == "POST" -> {
                val current = configRepository.loginCustomizationFlow.value
                val updated = current.copy(
                    useCustomHtml = request.params.containsKey("useCustomHtml"),
                    customHtml = request.params["customHtml"] ?: current.customHtml,
                    customCss = request.params["customCss"] ?: "",
                    customJs = request.params["customJs"] ?: "",
                    title = request.params["title"] ?: current.title,
                    companyName = request.params["companyName"] ?: current.companyName,
                    welcomeMessage = request.params["welcomeMessage"] ?: current.welcomeMessage,
                    buttonText = request.params["buttonText"] ?: current.buttonText,
                    codePlaceholder = request.params["codePlaceholder"] ?: current.codePlaceholder,
                    footerText = request.params["footerText"] ?: current.footerText,
                    logoText = request.params["logoText"] ?: current.logoText,
                    announcementText = request.params["announcementText"] ?: "",
                    primaryColor = request.params["primaryColor"] ?: current.primaryColor,
                    secondaryColor = request.params["secondaryColor"] ?: current.secondaryColor,
                    backgroundColor = request.params["backgroundColor"] ?: current.backgroundColor,
                    surfaceColor = request.params["surfaceColor"] ?: current.surfaceColor,
                    textColor = request.params["textColor"] ?: current.textColor,
                    mutedColor = request.params["mutedColor"] ?: current.mutedColor,
                    borderRadius = (request.params["borderRadius"]?.toIntOrNull() ?: current.borderRadius).coerceIn(0, 40),
                    direction = if (request.params["direction"] == "ltr") "ltr" else "rtl",
                    showClientInfo = request.params.containsKey("showClientInfo"),
                    showFooter = request.params.containsKey("showFooter"),
                    showLogo = request.params.containsKey("showLogo"),
                    fontFamily = request.params["fontFamily"]?.ifBlank { current.fontFamily } ?: current.fontFamily
                )
                configRepository.updateLoginCustomization(updated)
                sendRedirect(output, "/admin/appearance?msg=Saved")
            }

            path == "/admin/appearance/reset" && method == "POST" -> {
                configRepository.resetLoginCustomization()
                sendRedirect(output, "/admin/appearance?msg=Reset")
            }

            path == "/admin/preview/login" -> {
                val c = configRepository.loginCustomizationFlow.value
                sendHtmlResponse(output, 200, "OK", PortalTemplateEngine.renderLoginPage(config, config.gatewayIp, c))
            }

            // ---- SETTINGS ----
            path == "/admin/settings" && method == "GET" ->
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderSettings(
                    config, configRepository.credentialsFlow.value, configRepository.powerSaveFlow.value, request.params["msg"]))

            path == "/admin/settings/save" && method == "POST" -> {
                val requestedPort = request.params["serverPort"]?.toIntOrNull() ?: config.serverPort
                val safePort = if (requestedPort == HTTPS_PORT) config.serverPort else requestedPort.coerceIn(1, 65535)
                configRepository.updateConfig(config.copy(
                    portalTitle = request.params["portalTitle"] ?: config.portalTitle,
                    companyName = request.params["companyName"] ?: config.companyName,
                    welcomeMessage = request.params["welcomeMessage"] ?: config.welcomeMessage,
                    supportContact = request.params["supportContact"] ?: config.supportContact,
                    serverPort = safePort,
                    gatewayIp = request.params["gatewayIp"]?.trim().orEmpty().ifBlank { config.gatewayIp },
                    hotspotInterface = request.params["hotspotInterface"]?.trim().orEmpty().ifBlank { config.hotspotInterface },
                    sessionCheckIntervalSeconds = (request.params["sessionCheckIntervalSeconds"]?.toIntOrNull() ?: config.sessionCheckIntervalSeconds).coerceIn(3, 300),
                    enableTcThrottling = request.params.containsKey("enableTcThrottling"),
                    enableDnsmasqSpoofing = request.params.containsKey("enableDnsmasqSpoofing"),
                    enableAutoDropUnauth = request.params.containsKey("enableAutoDropUnauth"),
                    simulateTrafficInDemo = request.params.containsKey("simulateTrafficInDemo")
                ))
                configRepository.updatePowerSave(request.params.containsKey("powerSaveMode"))
                sendRedirect(output, "/admin/settings?msg=Settings+saved")
            }

            path == "/admin/settings/credentials" && method == "POST" -> {
                val username = request.params["username"]?.trim().orEmpty()
                val password = request.params["password"].orEmpty()
                if (username.isNotBlank() && password.isNotBlank()) configRepository.updateCredentials(AdminCredentials(username, password))
                sendRedirect(output, "/admin/settings?msg=Credentials+updated")
            }

            else -> sendRedirect(output, "/admin/dashboard")
        }
    }

    private suspend fun applyClientSpeed(ip: String, downKbps: Int, upKbps: Int) {
        updateClientSpeedLimit(ip, downKbps, upKbps)
        tcManager.applyBandwidthLimit(config.hotspotInterface, ip, downKbps, upKbps)
        sessionMap[ip]?.voucherCode?.let { code ->
            repository.updateVoucherSpeeds(code, downKbps, upKbps)
        }
    }

    private suspend fun adminKickClient(ip: String) {
        val session = sessionMap.remove(ip)
        if (session != null) {
            session.voucherCode?.let { repository.pauseVoucher(it) }
            tcManager.removeBandwidthLimit(config.hotspotInterface, ip)
            if (session.macAddress.isNotBlank()) macToIp.remove(session.macAddress)
            _activeSessions.value = HashMap(sessionMap)
            onRulesDirty?.invoke()
        }
    }

    private suspend fun adminKickByVoucherCode(code: String) {
        sessionMap.filterValues { it.voucherCode == code }.keys.toList().forEach { adminKickClient(it) }
    }

    private fun isCaptiveProbe(path: String): Boolean {
        val p = path.lowercase(Locale.ROOT)
        return p.contains("generate_204") || p.contains("gen_204") || p.contains("hotspot-detect") ||
            p.contains("library/test/success") || p.contains("canonical.html") || p.contains("ncsi.txt") ||
            p.contains("connecttest.txt") || p.contains("success.txt") || p.contains("detectportal") ||
            p.contains("captive.apple.com")
    }

    private fun sendCaptiveSuccess(output: OutputStream, path: String, method: String) {
        val lower = path.lowercase(Locale.ROOT)
        if (lower.contains("generate_204") || lower.contains("gen_204")) {
            output.write("HTTP/1.1 204 No Content\r\nCache-Control: no-store\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.UTF_8))
        } else {
            val body = if (lower.contains("hotspot-detect") || lower.contains("success.html"))
                "<HTML><HEAD><TITLE>Success</TITLE></HEAD><BODY>Success</BODY></HTML>" else "Success"
            val bytes = body.toByteArray(StandardCharsets.UTF_8)
            output.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=UTF-8\r\nCache-Control: no-store\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray(StandardCharsets.UTF_8))
            if (method != "HEAD") output.write(bytes)
        }
        output.flush()
    }

    private suspend fun handleLoginGet(clientIp: String, output: OutputStream) {
        if (sessionMap[clientIp]?.isAuthenticated == true) { sendRedirect(output, "/status"); return }
        sendHtmlResponse(output, 200, "OK", PortalTemplateEngine.renderLoginPage(config, clientIp, customization))
    }

    private suspend fun handleLoginPost(clientIp: String, request: HttpRequest, output: OutputStream) {
        val code = request.params["code"]?.trim() ?: extractJsonCode(request.body)
        if (code.isNullOrBlank()) { sendLoginError(output, clientIp, "يرجى إدخال رمز القسيمة بشكل صحيح."); return }

        val other = sessionMap.values.firstOrNull {
            it.voucherCode.equals(code, ignoreCase = true) && it.ipAddress != clientIp && it.isAuthenticated
        }
        if (other != null) { sendLoginError(output, clientIp, "هذه القسيمة مستخدمة حالياً على جهاز آخر (${other.ipAddress})."); return }

        val mac = tetheringController.resolveMacForIp(clientIp)
        val auth = repository.validateAndActivateVoucher(code, clientIp, mac)
        when (auth) {
            is VoucherAuthResult.Success -> {
                val v = auth.voucher
                val effectiveMac = mac ?: v.boundMac ?: "AUTO-BOUND"
                if (config.enableTcThrottling && (v.downloadSpeedKbps > 0 || v.uploadSpeedKbps > 0)) {
                    tcManager.applyBandwidthLimit(config.hotspotInterface, clientIp, v.downloadSpeedKbps, v.uploadSpeedKbps)
                }
                ensureClientSession(clientIp, effectiveMac)
                val session = ClientSession(
                    ipAddress = clientIp, macAddress = effectiveMac,
                    hostname = identityResolver.hostnameFor(mac).orEmpty(),
                    vendor = identityResolver.vendorFor(mac),
                    voucherCode = v.code, profileName = v.profileName,
                    isAuthenticated = true, sessionStartTime = System.currentTimeMillis(),
                    lastSeenTime = System.currentTimeMillis(),
                    speedLimitDownKbps = v.downloadSpeedKbps, speedLimitUpKbps = v.uploadSpeedKbps,
                    isThrottled = v.downloadSpeedKbps > 0
                )
                sessionMap[clientIp] = session
                if (effectiveMac.contains(":")) macToIp[effectiveMac] = clientIp
                _activeSessions.value = HashMap(sessionMap)
                onRulesDirty?.invoke()
                sendRedirect(output, "/status")
            }
            is VoucherAuthResult.NotFound -> sendLoginError(output, clientIp, "رمز القسيمة '$code' غير صحيح. تأكد من الرمز.")
            is VoucherAuthResult.ExpiredOrRevoked -> sendLoginError(output, clientIp, "انتهت صلاحية القسيمة '$code' أو تم إلغاؤها.")
            is VoucherAuthResult.DeviceMismatch -> sendLoginError(output, clientIp, "هذه القسيمة مرتبطة بجهاز آخر (${auth.boundDevice}).")
        }
    }

    private suspend fun sendLoginError(output: OutputStream, clientIp: String, message: String) {
        sendHtmlResponse(output, 200, "OK", PortalTemplateEngine.renderLoginPage(config, clientIp, customization, message))
    }

    private suspend fun handleStatusGet(clientIp: String, output: OutputStream) {
        val session = sessionMap[clientIp]
        val voucher = session?.voucherCode?.let { repository.getVoucherByCode(it) }
            ?: repository.getActiveVoucherByIpOrMac(clientIp, null)
        if (session == null || !session.isAuthenticated || voucher == null) { sendRedirect(output, "/login"); return }
        sendHtmlResponse(output, 200, "OK", PortalTemplateEngine.renderStatusPage(config, session, voucher, customization))
    }

    private suspend fun disconnectClient(clientIp: String) {
        val session = sessionMap.remove(clientIp) ?: return
        session.voucherCode?.let { repository.pauseVoucher(it) }
        tcManager.removeBandwidthLimit(config.hotspotInterface, clientIp)
        if (session.macAddress.isNotBlank()) macToIp.remove(session.macAddress)
        _activeSessions.value = HashMap(sessionMap)
        onRulesDirty?.invoke()
    }

    private suspend fun handleApiLogin(clientIp: String, request: HttpRequest, output: OutputStream) {
        val code = request.params["code"]?.trim() ?: extractJsonCode(request.body)
        if (code.isNullOrBlank()) { sendJsonResponse(output, 400, """{"success":false,"message":"Code required"}"""); return }
        val other = sessionMap.values.firstOrNull {
            it.voucherCode.equals(code, ignoreCase = true) && it.ipAddress != clientIp && it.isAuthenticated
        }
        if (other != null) { sendJsonResponse(output, 409, """{"success":false,"message":"Voucher already in use"}"""); return }

        val mac = tetheringController.resolveMacForIp(clientIp)
        when (val auth = repository.validateAndActivateVoucher(code, clientIp, mac)) {
            is VoucherAuthResult.Success -> {
                val v = auth.voucher
                val effectiveMac = mac ?: v.boundMac ?: "AUTO"
                if (config.enableTcThrottling && (v.downloadSpeedKbps > 0 || v.uploadSpeedKbps > 0)) {
                    tcManager.applyBandwidthLimit(config.hotspotInterface, clientIp, v.downloadSpeedKbps, v.uploadSpeedKbps)
                }
                ensureClientSession(clientIp, effectiveMac)
                sessionMap[clientIp] = ClientSession(
                    ipAddress = clientIp, macAddress = effectiveMac, voucherCode = v.code,
                    profileName = v.profileName, isAuthenticated = true,
                    speedLimitDownKbps = v.downloadSpeedKbps, speedLimitUpKbps = v.uploadSpeedKbps
                )
                _activeSessions.value = HashMap(sessionMap)
                onRulesDirty?.invoke()
                sendJsonResponse(output, 200, """{"success":true,"message":"Authenticated"}""")
            }
            is VoucherAuthResult.NotFound -> sendJsonResponse(output, 404, """{"success":false,"message":"Invalid voucher"}""")
            is VoucherAuthResult.ExpiredOrRevoked -> sendJsonResponse(output, 401, """{"success":false,"message":"Expired or revoked"}""")
            is VoucherAuthResult.DeviceMismatch -> sendJsonResponse(output, 403, """{"success":false,"message":"Device mismatch"}""")
        }
    }

    private fun handleApiStatus(clientIp: String, output: OutputStream) {
        val s = sessionMap[clientIp]
        if (s == null || !s.isAuthenticated) sendJsonResponse(output, 200, """{"authenticated":false,"ip":"$clientIp"}""")
        else sendJsonResponse(output, 200, """{"authenticated":true,"status":"${clientStatus(clientIp)}","ip":"$clientIp","voucher":"${s.voucherCode}"}""")
    }

    private fun handleApiClients(output: OutputStream) {
        val items = sessionMap.values.joinToString(",") { s ->
            """{"ip":"${s.ipAddress}","mac":"${s.macAddress}","name":"${escJson(s.displayName)}","status":"${clientStatus(s.ipAddress)}","downKbps":${s.currentRateDownKbps},"upKbps":${s.currentRateUpKbps},"limitDown":${s.speedLimitDownKbps},"limitUp":${s.speedLimitUpKbps}}"""
        }
        sendJsonResponse(output, 200, "[$items]")
    }

    private fun escJson(v: String) = v.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun handleSpeedTest(output: OutputStream) {
        val junk = ByteArray(1024 * 512)
        output.write("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nContent-Length: ${junk.size}\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.UTF_8))
        output.write(junk)
        output.flush()
    }

    fun manuallyAuthorizeClient(ip: String, mac: String, voucherCode: String, profile: VoucherProfile) {
        sessionMap[ip] = ClientSession(
            ipAddress = ip, macAddress = mac, hostname = identityResolver.hostnameFor(mac).orEmpty(),
            vendor = identityResolver.vendorFor(mac), voucherCode = voucherCode, profileName = profile.name,
            isAuthenticated = true, sessionStartTime = System.currentTimeMillis(), lastSeenTime = System.currentTimeMillis(),
            speedLimitDownKbps = profile.downloadSpeedKbps, speedLimitUpKbps = profile.uploadSpeedKbps,
            isThrottled = profile.downloadSpeedKbps > 0
        )
        if (mac.contains(":")) macToIp[mac] = ip
        _activeSessions.value = HashMap(sessionMap)
    }

    fun manuallyDisconnectClient(ip: String) {
        val s = sessionMap.remove(ip) ?: return
        if (s.macAddress.isNotBlank()) macToIp.remove(s.macAddress)
        _activeSessions.value = HashMap(sessionMap)
    }

    fun clearSessions() {
        sessionMap.clear()
        macToIp.clear()
        _activeSessions.value = emptyMap()
    }

    private fun sendHtmlResponse(output: OutputStream, code: Int, status: String, html: String) {
        val bytes = html.toByteArray(StandardCharsets.UTF_8)
        output.write(("HTTP/1.1 $code $status\r\nContent-Type: text/html; charset=UTF-8\r\nContent-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store, no-cache, must-revalidate\r\nPragma: no-cache\r\nConnection: close\r\n\r\n").toByteArray(StandardCharsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    private fun sendJsonResponse(output: OutputStream, code: Int, json: String) {
        val bytes = json.toByteArray(StandardCharsets.UTF_8)
        output.write(("HTTP/1.1 $code OK\r\nContent-Type: application/json; charset=UTF-8\r\nContent-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\nConnection: close\r\n\r\n").toByteArray(StandardCharsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    private fun absoluteLocation(location: String): String {
        if (location.startsWith("http://") || location.startsWith("https://")) return location
        return "http://${config.gatewayIp}:${config.serverPort}${if (location.startsWith("/")) location else "/$location"}"
    }

    private fun sendRedirect(output: OutputStream, location: String) {
        output.write(("HTTP/1.1 302 Found\r\nLocation: ${absoluteLocation(location)}\r\nCache-Control: no-store\r\n" +
            "Content-Length: 0\r\nConnection: close\r\n\r\n").toByteArray(StandardCharsets.UTF_8))
        output.flush()
    }

    private fun sendRedirectWithCookie(output: OutputStream, location: String, cookie: String) {
        output.write(("HTTP/1.1 302 Found\r\nLocation: ${absoluteLocation(location)}\r\nSet-Cookie: $cookie\r\n" +
            "Cache-Control: no-store\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").toByteArray(StandardCharsets.UTF_8))
        output.flush()
    }

    private fun parseRequest(input: InputStream): HttpRequest? {
        val headerOut = ByteArrayOutputStream()
        val one = ByteArray(1)
        var total = 0
        while (total < 65536) {
            if (input.read(one) == -1) break
            headerOut.write(one[0].toInt())
            total++
            val buf = headerOut.toByteArray()
            if (total >= 4 && buf[total - 4] == '\r'.code.toByte() && buf[total - 3] == '\n'.code.toByte() &&
                buf[total - 2] == '\r'.code.toByte() && buf[total - 1] == '\n'.code.toByte()
            ) break
        }
        if (total == 0) return null
        val lines = headerOut.toString("ISO-8859-1").split("\r\n")
        val parts = (lines.firstOrNull() ?: return null).split(" ")
        if (parts.size < 2) return null
        val method = parts[0].uppercase(Locale.ROOT)
        val fullUri = parts[1]
        val params = mutableMapOf<String, String>()
        val qIndex = fullUri.indexOf('?')
        val path = if (qIndex >= 0) {
            parseQueryString(fullUri.substring(qIndex + 1), params)
            fullUri.substring(0, qIndex)
        } else fullUri

        var contentLength = 0
        var chunked = false
        val headers = mutableMapOf<String, String>()
        for (i in 1 until lines.size) {
            val line = lines[i]
            if (line.isBlank()) break
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim().lowercase(Locale.ROOT)
                val value = line.substring(idx + 1).trim()
                headers[key] = value
                when (key) {
                    "content-length" -> contentLength = value.toIntOrNull()?.coerceIn(0, 2 * 1024 * 1024) ?: 0
                    "transfer-encoding" -> chunked = value.lowercase(Locale.ROOT).contains("chunked")
                }
            }
        }
        var body = ""
        if (chunked) {
            body = readChunkedBody(input)
            parseQueryString(body, params)
        } else if (contentLength > 0) {
            val buf = ByteArray(contentLength)
            var read = 0
            while (read < contentLength) {
                val r = input.read(buf, read, contentLength - read)
                if (r == -1) break
                read += r
            }
            body = String(buf, 0, read, StandardCharsets.UTF_8)
            parseQueryString(body, params)
        }
        val cookies = mutableMapOf<String, String>()
        headers["cookie"]?.split(";")?.forEach { pair ->
            val kv = pair.trim().split("=", limit = 2)
            if (kv.size == 2) cookies[kv[0].trim()] = kv[1].trim()
        }
        return HttpRequest(method, path, params, body, headers, cookies)
    }

    private fun readChunkedBody(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val lineBuf = ByteArrayOutputStream()
        for (iteration in 0..1024) {
            lineBuf.reset()
            var c = input.read()
            while (c != -1 && c != '\n'.code) { lineBuf.write(c); c = input.read() }
            if (c == -1) break
            val size = lineBuf.toString("ISO-8859-1").trim().substringBefore(';').trim().toIntOrNull(16) ?: break
            if (size == 0 || size > 2 * 1024 * 1024) break
            val chunk = ByteArray(size)
            var read = 0
            while (read < size) {
                val r = input.read(chunk, read, size - read)
                if (r == -1) return out.toString("UTF-8")
                read += r
            }
            out.write(chunk)
            input.read(); input.read()
        }
        return out.toString("UTF-8")
    }

    private fun parseQueryString(qs: String, map: MutableMap<String, String>) {
        if (qs.isBlank()) return
        val charset = StandardCharsets.UTF_8.name()
        for (pair in qs.split("&")) {
            if (pair.isBlank()) continue
            if (pair.contains("=")) {
                val kv = pair.split("=", limit = 2)
                map[URLDecoder.decode(kv[0], charset)] = URLDecoder.decode(kv[1], charset)
            } else map[URLDecoder.decode(pair, charset)] = "on"
        }
    }

    private fun extractJsonCode(body: String): String? {
        if (!body.contains("{") || !body.contains("code")) return null
        return try {
            val idx = body.indexOf("\"code\"")
            if (idx < 0) return null
            val sub = body.substring(idx)
            val colon = sub.indexOf(":")
            val q1 = sub.indexOf("\"", colon + 1)
            val q2 = sub.indexOf("\"", q1 + 1)
            if (q1 != -1 && q2 != -1) sub.substring(q1 + 1, q2) else null
        } catch (e: Exception) { null }
    }

    private data class HttpRequest(
        val method: String,
        val path: String,
        val params: Map<String, String>,
        val body: String,
        val headers: Map<String, String> = emptyMap(),
        val cookies: Map<String, String> = emptyMap()
    )
}

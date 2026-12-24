package com.agon.app.server

import android.content.Context
import com.agon.app.data.ConfigRepository
import com.agon.app.db.VoucherAuthResult
import com.agon.app.db.VoucherRepository
import com.agon.app.model.AdminCredentials
import com.agon.app.model.ClientSession
import com.agon.app.model.PortalConfig
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherProfile
import com.agon.app.model.VoucherStatus
import com.agon.app.root.IptablesController
import com.agon.app.root.TetheringController
import com.agon.app.root.TrafficControlManager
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

class MikrotikHttpServer(
    private val appContext: Context,
    private val repository: VoucherRepository,
    private val iptablesController: IptablesController,
    private val tcManager: TrafficControlManager,
    private val tetheringController: TetheringController,
    private val configRepository: ConfigRepository,
    private val adminSessionManager: AdminSessionManager
) {

    companion object {
        const val HTTPS_PORT = 8443
        private const val KEYSTORE_PASSWORD = "android"
        private const val KEYSTORE_ASSET = "mt_tls_keystore.jks"
    }

    private var serverSocket: ServerSocket? = null
    private var secureServerSocket: SSLServerSocket? = null
    private var serverJob: Job? = null
    private var secureJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isHttpsEnabled = MutableStateFlow(false)
    val isHttpsEnabled: StateFlow<Boolean> = _isHttpsEnabled.asStateFlow()

    private val _activeSessions = MutableStateFlow<Map<String, ClientSession>>(emptyMap())
    val activeSessions: StateFlow<Map<String, ClientSession>> = _activeSessions.asStateFlow()

    private val sessionMap = ConcurrentHashMap<String, ClientSession>() // Key: IP

    private val config: PortalConfig
        get() = configRepository.configFlow.value

    /** Port that port 443 should be NAT-redirected to (TLS captive server or plain HTTP fallback). */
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

                // Plain HTTP acceptor
                launch {
                    while (isActive && serverSocket?.isClosed == false) {
                        val client = serverSocket?.accept() ?: break
                        launch { handleClient(client) }
                    }
                }
                // HTTPS acceptor for captive-portal TLS probes (Apple / Windows / Chrome)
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
                if (!_isRunning.value) {
                    _isHttpsEnabled.value = false
                }
            }
        }
    }

    private fun buildSslServerSocket(port: Int): SSLServerSocket? {
        return try {
            val keyStore = KeyStore.getInstance("PKCS12")
            appContext.assets.open(KEYSTORE_ASSET).use { stream ->
                keyStore.load(stream, KEYSTORE_PASSWORD.toCharArray())
            }
            val keyManagerFactory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            keyManagerFactory.init(keyStore, KEYSTORE_PASSWORD.toCharArray())
            val sslContext = SSLContext.getInstance("TLS")
            sslContext.init(keyManagerFactory.keyManagers, null, null)
            val socket = sslContext.serverSocketFactory.createServerSocket(
                port, 50, InetAddress.getByName("0.0.0.0")
            ) as SSLServerSocket
            // Keep only protocols supported by this Android API level
            socket.enabledProtocols = socket.enabledProtocols
                .filter { it == "TLSv1.2" || it == "TLSv1.3" }
                .toTypedArray()
            socket.needClientAuth = false
            socket
        } catch (e: Exception) {
            // TLS fallback: port 443 will be redirected to the plain HTTP server instead.
            null
        }
    }

    fun stop() {
        try { serverSocket?.close() } catch (e: Exception) {}
        try { secureServerSocket?.close() } catch (e: Exception) {}
        serverJob?.cancel()
        secureJob?.cancel()
        serverSocket = null
        secureServerSocket = null
        _isRunning.value = false
        _isHttpsEnabled.value = false
    }

    /** Rebind after gateway / serverPort changes made from either Settings UI or Admin Panel. */
    fun restart() {
        stop()
        start()
    }

    /** Called by the service's ARP discovery loop so UNAUTH clients are visible & manageable. */
    fun ensureClientSession(ip: String, mac: String?): ClientSession {
        val now = System.currentTimeMillis()
        val existing = sessionMap[ip]
        if (existing == null) {
            val created = ClientSession(
                ipAddress = ip,
                macAddress = mac.orEmpty(),
                hostname = "Device-$ip",
                isAuthenticated = false,
                lastSeenTime = now
            )
            sessionMap[ip] = created
            _activeSessions.value = HashMap(sessionMap)
            return created
        }
        if (!mac.isNullOrBlank() && mac.contains(":") && mac != existing.macAddress) {
            val updated = existing.copy(macAddress = mac, lastSeenTime = now)
            sessionMap[ip] = updated
            _activeSessions.value = HashMap(sessionMap)
            return updated
        }
        return existing
    }

    /** Drop UNAUTH sessions that disappeared from the ARP table; never drop manual/auth sessions. */
    fun removeStaleClientSessions(activeIps: Set<String>) {
        var changed = false
        for ((ip, session) in sessionMap) {
            if (!session.isAuthenticated && ip !in activeIps) {
                sessionMap.remove(ip)
                changed = true
            }
        }
        if (changed) _activeSessions.value = HashMap(sessionMap)
    }

    /** Authoritative authenticated-client map for rebuilding iptables rules. */
    fun getAuthenticatedClients(): Map<String, String?> =
        sessionMap.filterValues { it.isAuthenticated }
            .mapValues { (_, s) -> s.macAddress.takeIf { it.contains(":") } }

    private suspend fun handleClient(socket: Socket) = withContext(Dispatchers.IO) {
        val clientIp = socket.inetAddress.hostAddress ?: "127.0.0.1"
        try {
            socket.soTimeout = 20000
            val input = socket.getInputStream()
            val output = socket.getOutputStream()

            val request = parseRequest(input) ?: run {
                socket.close()
                return@withContext
            }

            val path = request.path.trimEnd('/').ifEmpty { "/" }
            val method = request.method.uppercase(Locale.ROOT)
            val secure = socket is SSLSocket

            // Admin Panel routes - fully separate, login-protected management area
            if (path == "/admin" || path.startsWith("/admin/")) {
                handleAdminRequest(request.copy(path = path), output)
                socket.close()
                return@withContext
            }

            // Hard-blocked clients get an explicit block notice instead of the login portal
            if (configRepository.blockedClientsFlow.value.contains(clientIp)) {
                sendHtmlResponse(
                    output, 403, "Forbidden",
                    PortalTemplateEngine.renderBlockedPage(config, clientIp)
                )
                socket.close()
                return@withContext
            }

            // Ensure every visitor (including probes) is tracked as a connected client
            val mac = tetheringController.resolveMacForIp(clientIp)
            ensureClientSession(clientIp, mac)

            // Handle Captive Portal Probes (HTTP and HTTPS)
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
                    if (method == "POST") {
                        handleLoginPost(clientIp, request, output)
                    } else {
                        handleLoginGet(clientIp, output)
                    }
                }

                path == "/status" || path == "/rstatus" -> {
                    handleStatusGet(clientIp, output)
                }

                path == "/logout" -> {
                    disconnectClient(clientIp)
                    sendRedirect(output, "/login")
                }

                path == "/api/login" && method == "POST" -> {
                    handleApiLogin(clientIp, request, output)
                }

                path == "/api/status" -> {
                    handleApiStatus(clientIp, output)
                }

                path == "/api/logout" -> {
                    disconnectClient(clientIp)
                    sendJsonResponse(output, 200, """{"success":true,"message":"Logged out"}""")
                }

                path == "/api/speedtest" -> {
                    handleSpeedTest(output)
                }

                else -> {
                    val currentSession = sessionMap[clientIp]
                    if (currentSession == null || !currentSession.isAuthenticated) {
                        sendRedirect(output, "/login")
                    } else {
                        sendRedirect(output, "/status")
                    }
                }
            }
        } catch (e: Exception) {
            // Client disconnect, SSL handshake failure or socket timeout
        } finally {
            try { socket.close() } catch (e: Exception) {}
        }
    }

    // =========================================================================================
    // ADMIN PANEL — browser-based management console (Dashboard, Vouchers, Profiles,
    // Clients, Settings), protected by username/password login and HttpOnly session cookie.
    // =========================================================================================

    private suspend fun handleAdminRequest(request: HttpRequest, output: OutputStream) {
        val path = request.path
        val method = request.method.uppercase(Locale.ROOT)
        val cookieToken = request.cookies[AdminSessionManager.COOKIE_NAME]

        if (path == "/admin/login") {
            if (method == "POST") {
                val username = request.params["username"]?.trim().orEmpty()
                val password = request.params["password"].orEmpty() // never trim passwords
                val creds = configRepository.credentialsFlow.value
                if (username == creds.username && password == creds.password) {
                    val token = adminSessionManager.createSession()
                    sendRedirectWithCookie(
                        output, "/admin/dashboard",
                        "${AdminSessionManager.COOKIE_NAME}=$token; Path=/; HttpOnly; SameSite=Lax"
                    )
                } else {
                    val html = AdminTemplateEngine.renderLoginPage(config.companyName, "Invalid username or password.")
                    sendHtmlResponse(output, 200, "OK", html)
                }
            } else {
                if (adminSessionManager.isValid(cookieToken)) {
                    sendRedirect(output, "/admin/dashboard")
                } else {
                    sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderLoginPage(config.companyName))
                }
            }
            return
        }

        if (path == "/admin/logout") {
            adminSessionManager.invalidate(cookieToken)
            sendRedirectWithCookie(
                output, "/admin/login",
                "${AdminSessionManager.COOKIE_NAME}=deleted; Path=/; Max-Age=0; HttpOnly; SameSite=Lax"
            )
            return
        }

        if (!adminSessionManager.isValid(cookieToken)) {
            sendRedirect(output, "/admin/login")
            return
        }

        when {
            path == "/admin" || path == "/admin/dashboard" -> {
                val vouchers = repository.getAllVouchersSync()
                val profiles = repository.getAllProfilesSync()
                val sessions = sessionMap.values.toList()
                val html = AdminTemplateEngine.renderDashboard(config, vouchers, profiles, sessions, _isRunning.value)
                sendHtmlResponse(output, 200, "OK", html)
            }

            path == "/admin/vouchers" && method == "GET" -> {
                val vouchers = repository.getAllVouchersSync()
                val profiles = repository.getAllProfilesSync()
                val msg = request.params["msg"]
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderVouchers(config, vouchers, profiles, msg))
            }

            path == "/admin/vouchers/edit" && method == "GET" -> {
                val code = request.params["code"].orEmpty()
                val voucher = repository.getVoucherByCode(code)
                if (voucher == null) {
                    sendRedirect(output, "/admin/vouchers")
                } else {
                    val profiles = repository.getAllProfilesSync()
                    sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderVoucherEdit(config, voucher, profiles))
                }
            }

            path == "/admin/vouchers/create" && method == "POST" -> {
                val code = request.params["code"]?.trim().orEmpty()
                if (code.isNotBlank()) {
                    val profileId = request.params["profileId"]
                    val profile = profileId?.let { repository.getProfileById(it) }
                    val voucher = Voucher(
                        code = code.uppercase(Locale.ROOT),
                        profileName = profile?.name ?: "Custom",
                        timeLimitMinutes = request.params["timeLimitMinutes"]?.toIntOrNull() ?: (profile?.timeLimitMinutes ?: 60),
                        dataLimitMb = request.params["dataLimitMb"]?.toLongOrNull() ?: (profile?.dataLimitMb ?: 1024L),
                        downloadSpeedKbps = request.params["downloadSpeedKbps"]?.toIntOrNull() ?: (profile?.downloadSpeedKbps ?: 2048),
                        uploadSpeedKbps = request.params["uploadSpeedKbps"]?.toIntOrNull() ?: (profile?.uploadSpeedKbps ?: 1024),
                        status = VoucherStatus.UNUSED,
                        customerNotes = request.params["customerNotes"] ?: ""
                    )
                    repository.insertVoucher(voucher)
                }
                sendRedirect(output, "/admin/vouchers?msg=Voucher+created")
            }

            path == "/admin/vouchers/batch" && method == "POST" -> {
                val profileId = request.params["profileId"]
                val profile = profileId?.let { repository.getProfileById(it) } ?: VoucherProfile.DEFAULT_PROFILES.first()
                val count = request.params["count"]?.toIntOrNull()?.coerceIn(1, 500) ?: 10
                val prefix = request.params["prefix"]?.ifBlank { "MT-" } ?: "MT-"
                val notes = request.params["notes"] ?: ""
                repository.generateBatchVouchers(count, profile, prefix, 6, notes)
                sendRedirect(output, "/admin/vouchers?msg=$count+vouchers+generated")
            }

            path == "/admin/vouchers/edit" && method == "POST" -> {
                val code = request.params["code"].orEmpty()
                if (code.isNotBlank()) {
                    val status = try {
                        VoucherStatus.valueOf(request.params["status"] ?: "UNUSED")
                    } catch (e: Exception) {
                        VoucherStatus.UNUSED
                    }
                    repository.editVoucher(
                        code = code,
                        profileName = request.params["profileName"] ?: "Default Plan",
                        timeLimitMinutes = request.params["timeLimitMinutes"]?.toIntOrNull() ?: 0,
                        dataLimitMb = request.params["dataLimitMb"]?.toLongOrNull() ?: 0L,
                        downloadSpeedKbps = request.params["downloadSpeedKbps"]?.toIntOrNull() ?: 0,
                        uploadSpeedKbps = request.params["uploadSpeedKbps"]?.toIntOrNull() ?: 0,
                        simultaneousDevices = request.params["simultaneousDevices"]?.toIntOrNull() ?: 1,
                        status = status,
                        customerNotes = request.params["customerNotes"] ?: ""
                    )
                    if (status == VoucherStatus.REVOKED || status == VoucherStatus.EXPIRED) {
                        adminKickByVoucherCode(code)
                    }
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
                if (code.isNotBlank()) {
                    repository.revokeVoucher(code)
                    adminKickByVoucherCode(code)
                }
                sendRedirect(output, "/admin/vouchers?msg=Voucher+revoked")
            }

            path == "/admin/vouchers/delete" && method == "POST" -> {
                val id = request.params["id"]?.toLongOrNull()
                if (id != null) repository.deleteVoucher(id)
                sendRedirect(output, "/admin/vouchers?msg=Voucher+deleted")
            }

            path == "/admin/vouchers/deleteall" && method == "POST" -> {
                repository.deleteAllVouchers()
                sendRedirect(output, "/admin/vouchers?msg=All+vouchers+cleared")
            }

            path == "/admin/profiles" && method == "GET" -> {
                val profiles = repository.getAllProfilesSync()
                val editId = request.params["edit"]
                val editing = editId?.let { id -> profiles.firstOrNull { it.id == id } }
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderProfiles(config, profiles, editing))
            }

            path == "/admin/profiles/save" && method == "POST" -> {
                val name = request.params["name"]?.trim().orEmpty()
                if (name.isNotBlank()) {
                    val id = request.params["id"]?.ifBlank { null } ?: "prof_${UUID.randomUUID().toString().take(8)}"
                    val profile = VoucherProfile(
                        id = id,
                        name = name,
                        timeLimitMinutes = request.params["timeLimitMinutes"]?.toIntOrNull() ?: 60,
                        dataLimitMb = request.params["dataLimitMb"]?.toLongOrNull() ?: 1024L,
                        downloadSpeedKbps = request.params["downloadSpeedKbps"]?.toIntOrNull() ?: 2048,
                        uploadSpeedKbps = request.params["uploadSpeedKbps"]?.toIntOrNull() ?: 1024,
                        priceDisplay = request.params["priceDisplay"] ?: "Free",
                        description = request.params["description"] ?: ""
                    )
                    repository.saveProfile(profile)
                }
                sendRedirect(output, "/admin/profiles")
            }

            path == "/admin/profiles/delete" && method == "POST" -> {
                val profileId = request.params["profileId"]
                if (!profileId.isNullOrBlank()) repository.deleteProfile(profileId)
                sendRedirect(output, "/admin/profiles")
            }

            path == "/admin/clients" && method == "GET" -> {
                val sessions = sessionMap.values.toList()
                val blocked = configRepository.blockedClientsFlow.value
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderClients(config, sessions, blocked))
            }

            path == "/admin/clients/kick" && method == "POST" -> {
                val ip = request.params["ip"].orEmpty()
                if (ip.isNotBlank()) adminKickClient(ip)
                sendRedirect(output, "/admin/clients")
            }

            path == "/admin/clients/block" && method == "POST" -> {
                val ip = request.params["ip"].orEmpty()
                if (ip.isNotBlank()) {
                    configRepository.blockClient(ip)
                    iptablesController.blockClient(ip)
                    adminKickClient(ip)
                }
                sendRedirect(output, "/admin/clients")
            }

            path == "/admin/clients/unblock" && method == "POST" -> {
                val ip = request.params["ip"].orEmpty()
                if (ip.isNotBlank()) {
                    configRepository.unblockClient(ip)
                    iptablesController.unblockClient(ip)
                }
                sendRedirect(output, "/admin/clients")
            }

            path == "/admin/clients/authorize" && method == "POST" -> {
                val ip = request.params["ip"].orEmpty()
                val mac = request.params["mac"].orEmpty()
                val profileId = request.params["profileId"]
                val profile = profileId?.let { repository.getProfileById(it) }
                    ?: repository.getAllProfilesSync().firstOrNull()
                    ?: VoucherProfile.DEFAULT_PROFILES.first()
                if (ip.isNotBlank()) {
                    val code = "MANUAL-${randomFourDigits()}"
                    val voucher = Voucher(
                        code = code,
                        profileName = profile.name,
                        timeLimitMinutes = profile.timeLimitMinutes,
                        dataLimitMb = profile.dataLimitMb,
                        downloadSpeedKbps = profile.downloadSpeedKbps,
                        uploadSpeedKbps = profile.uploadSpeedKbps,
                        status = VoucherStatus.ACTIVE,
                        boundIp = ip,
                        boundMac = mac.ifBlank { null },
                        customerNotes = "Admin Manual Bypass"
                    )
                    repository.insertVoucher(voucher)
                    iptablesController.grantAccess(ip, mac.ifBlank { null })
                    if (config.enableTcThrottling) {
                        tcManager.applyBandwidthLimit(config.hotspotInterface, ip, profile.downloadSpeedKbps, profile.uploadSpeedKbps)
                    }
                    ensureClientSession(ip, mac.ifBlank { null })
                    manuallyAuthorizeClient(ip, mac, code, profile)
                }
                sendRedirect(output, "/admin/clients")
            }

            path == "/admin/settings" && method == "GET" -> {
                val creds = configRepository.credentialsFlow.value
                val msg = request.params["msg"]
                sendHtmlResponse(output, 200, "OK", AdminTemplateEngine.renderSettings(config, creds, msg))
            }

            path == "/admin/settings/save" && method == "POST" -> {
                val requestedPort = request.params["serverPort"]?.toIntOrNull() ?: config.serverPort
                val safePort = if (requestedPort == HTTPS_PORT) config.serverPort else requestedPort.coerceIn(1, 65535)
                val updated = config.copy(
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
                )
                configRepository.updateConfig(updated)
                sendRedirect(output, "/admin/settings?msg=Settings+saved")
            }

            path == "/admin/settings/credentials" && method == "POST" -> {
                val username = request.params["username"]?.trim().orEmpty()
                val password = request.params["password"].orEmpty()
                if (username.isNotBlank() && password.isNotBlank()) {
                    configRepository.updateCredentials(AdminCredentials(username, password))
                }
                sendRedirect(output, "/admin/settings?msg=Credentials+updated")
            }

            else -> sendRedirect(output, "/admin/dashboard")
        }
    }

    private fun randomFourDigits(): Int = (1000..9999).random()

    /** Disconnects a client by IP: revokes iptables/tc rules and drops the session. */
    private suspend fun adminKickClient(ip: String) {
        val session = sessionMap.remove(ip)
        if (config.enableAutoDropUnauth) {
            iptablesController.revokeAccess(ip, session?.macAddress)
        }
        tcManager.removeBandwidthLimit(config.hotspotInterface, ip)
        _activeSessions.value = HashMap(sessionMap)
    }

    /** Disconnects whichever client(s) currently hold the given voucher code. */
    private suspend fun adminKickByVoucherCode(code: String) {
        val matches = sessionMap.filterValues { it.voucherCode == code }.keys.toList()
        for (ip in matches) {
            adminKickClient(ip)
        }
    }

    private fun isCaptiveProbe(path: String): Boolean {
        val p = path.lowercase(Locale.ROOT)
        return p.contains("generate_204") ||
                p.contains("gen_204") ||
                p.contains("hotspot-detect") ||
                p.contains("library/test/success") ||
                p.contains("canonical.html") ||
                p.contains("ncsi.txt") ||
                p.contains("connecttest.txt") ||
                p.contains("success.txt") ||
                p.contains("detectportal") ||
                p.contains("captive.apple.com")
    }

    /**
     * Correct probe responses:
     * - Android /generate_204 expects 204 No Content when online (302 when behind portal).
     * - Apple hotspot-detect.html expects HTTP 200 containing "Success".
     * - Windows /connecttest.txt and Firefox continue to work with 200 "Success".
     */
    private fun sendCaptiveSuccess(output: OutputStream, path: String, method: String) {
        val lower = path.lowercase(Locale.ROOT)
        if (lower.contains("generate_204") || lower.contains("gen_204")) {
            val header = "HTTP/1.1 204 No Content\r\nCache-Control: no-store\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
            output.write(header.toByteArray(StandardCharsets.UTF_8))
        } else {
            val body = if (lower.contains("hotspot-detect") || lower.contains("success.html")) {
                "<HTML><HEAD><TITLE>Success</TITLE></HEAD><BODY>Success</BODY></HTML>"
            } else "Success"
            val bytes = body.toByteArray(StandardCharsets.UTF_8)
            val header = "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: text/html; charset=UTF-8\r\n" +
                    "Cache-Control: no-store\r\n" +
                    "Content-Length: ${bytes.size}\r\n" +
                    "Connection: close\r\n\r\n"
            output.write(header.toByteArray(StandardCharsets.UTF_8))
            if (method != "HEAD") output.write(bytes)
        }
        output.flush()
    }

    private suspend fun handleLoginGet(clientIp: String, output: OutputStream) {
        val existingSession = sessionMap[clientIp]
        if (existingSession != null && existingSession.isAuthenticated) {
            sendRedirect(output, "/status")
            return
        }

        val profiles = repository.getAllProfilesSync()
        val sampleVouchers = repository.getAllVouchersSync()
        val html = PortalTemplateEngine.renderLoginPage(
            config = config,
            clientIp = clientIp,
            profiles = profiles,
            sampleVouchers = sampleVouchers
        )
        sendHtmlResponse(output, 200, "OK", html)
    }

    private fun resolveClientMac(ip: String): String? = tetheringController.resolveMacForIp(ip)

    private suspend fun handleLoginPost(clientIp: String, request: HttpRequest, output: OutputStream) {
        val code = request.params["code"]?.trim() ?: extractJsonCode(request.body)
        if (code.isNullOrBlank()) {
            sendLoginError(output, clientIp, "Please enter a valid voucher code.")
            return
        }

        val existingSessionOnOtherDevice = sessionMap.values.firstOrNull {
            it.voucherCode.equals(code, ignoreCase = true) && it.ipAddress != clientIp && it.isAuthenticated
        }
        if (existingSessionOnOtherDevice != null) {
            sendLoginError(
                output, clientIp,
                "Login Rejected: This user voucher is currently active on another device (${existingSessionOnOtherDevice.ipAddress}). Multi-device login is not permitted."
            )
            return
        }

        val resolvedMac = resolveClientMac(clientIp)
        val authResult = repository.validateAndActivateVoucher(code, clientIp, resolvedMac)

        when (authResult) {
            is VoucherAuthResult.Success -> {
                val updatedVoucher = authResult.voucher
                val effectiveMac = resolvedMac ?: updatedVoucher.boundMac ?: "AUTO-BOUND"

                if (config.enableAutoDropUnauth) {
                    iptablesController.grantAccess(clientIp, effectiveMac)
                }
                if (config.enableTcThrottling && (updatedVoucher.downloadSpeedKbps > 0 || updatedVoucher.uploadSpeedKbps > 0)) {
                    tcManager.applyBandwidthLimit(
                        config.hotspotInterface,
                        clientIp,
                        updatedVoucher.downloadSpeedKbps,
                        updatedVoucher.uploadSpeedKbps
                    )
                }

                val session = ClientSession(
                    ipAddress = clientIp,
                    macAddress = effectiveMac,
                    hostname = "Device-$clientIp",
                    voucherCode = updatedVoucher.code,
                    profileName = updatedVoucher.profileName,
                    isAuthenticated = true,
                    sessionStartTime = System.currentTimeMillis(),
                    lastSeenTime = System.currentTimeMillis(),
                    speedLimitDownKbps = updatedVoucher.downloadSpeedKbps,
                    speedLimitUpKbps = updatedVoucher.uploadSpeedKbps,
                    isThrottled = updatedVoucher.downloadSpeedKbps > 0
                )
                sessionMap[clientIp] = session
                _activeSessions.value = HashMap(sessionMap)

                sendRedirect(output, "/status")
            }
            is VoucherAuthResult.NotFound -> {
                sendLoginError(output, clientIp, "Invalid Voucher Code '$code'. Please check your ticket.")
            }
            is VoucherAuthResult.ExpiredOrRevoked -> {
                sendLoginError(output, clientIp, "Voucher '$code' has expired or been revoked.")
            }
            is VoucherAuthResult.DeviceMismatch -> {
                sendLoginError(
                    output, clientIp,
                    "Login Rejected: This user account is locked to device (${authResult.boundDevice}). Access from a different device is not permitted."
                )
            }
        }
    }

    private suspend fun sendLoginError(output: OutputStream, clientIp: String, message: String) {
        val html = PortalTemplateEngine.renderLoginPage(
            config = config,
            clientIp = clientIp,
            profiles = repository.getAllProfilesSync(),
            sampleVouchers = repository.getAllVouchersSync(),
            errorMessage = message
        )
        sendHtmlResponse(output, 200, "OK", html)
    }

    private suspend fun handleStatusGet(clientIp: String, output: OutputStream) {
        val session = sessionMap[clientIp]
        val activeVoucher = if (session?.voucherCode != null) {
            repository.getVoucherByCode(session.voucherCode)
        } else {
            repository.getActiveVoucherByIpOrMac(clientIp, null)
        }

        if (session == null || !session.isAuthenticated || activeVoucher == null) {
            sendRedirect(output, "/login")
            return
        }

        val html = PortalTemplateEngine.renderStatusPage(config, session, activeVoucher)
        sendHtmlResponse(output, 200, "OK", html)
    }

    /** Shared disconnect path used by HTML logout, JSON logout and admin actions. */
    private suspend fun disconnectClient(clientIp: String) {
        val session = sessionMap.remove(clientIp)
        if (session != null) {
            if (config.enableAutoDropUnauth) {
                iptablesController.revokeAccess(clientIp, session.macAddress)
            }
            tcManager.removeBandwidthLimit(config.hotspotInterface, clientIp)
            _activeSessions.value = HashMap(sessionMap)
        }
    }

    private suspend fun handleApiLogin(clientIp: String, request: HttpRequest, output: OutputStream) {
        val code = request.params["code"]?.trim() ?: extractJsonCode(request.body)
        if (code.isNullOrBlank()) {
            sendJsonResponse(output, 400, """{"success":false,"message":"Code required"}""")
            return
        }

        val existingSessionOnOtherDevice = sessionMap.values.firstOrNull {
            it.voucherCode.equals(code, ignoreCase = true) && it.ipAddress != clientIp && it.isAuthenticated
        }
        if (existingSessionOnOtherDevice != null) {
            sendJsonResponse(output, 409, """{"success":false,"message":"Voucher already in use on another device (${existingSessionOnOtherDevice.ipAddress})"}""")
            return
        }

        val resolvedMac = resolveClientMac(clientIp)
        when (val authResult = repository.validateAndActivateVoucher(code, clientIp, resolvedMac)) {
            is VoucherAuthResult.Success -> {
                val voucher = authResult.voucher
                val effectiveMac = resolvedMac ?: voucher.boundMac ?: "AUTO"
                if (config.enableAutoDropUnauth) {
                    iptablesController.grantAccess(clientIp, effectiveMac)
                }
                if (config.enableTcThrottling && (voucher.downloadSpeedKbps > 0 || voucher.uploadSpeedKbps > 0)) {
                    tcManager.applyBandwidthLimit(config.hotspotInterface, clientIp, voucher.downloadSpeedKbps, voucher.uploadSpeedKbps)
                }

                val session = ClientSession(
                    ipAddress = clientIp,
                    macAddress = effectiveMac,
                    voucherCode = voucher.code,
                    profileName = voucher.profileName,
                    isAuthenticated = true,
                    speedLimitDownKbps = voucher.downloadSpeedKbps,
                    speedLimitUpKbps = voucher.uploadSpeedKbps
                )
                sessionMap[clientIp] = session
                _activeSessions.value = HashMap(sessionMap)

                sendJsonResponse(output, 200, """{"success":true,"message":"Authenticated","code":"$code"}""")
            }
            is VoucherAuthResult.NotFound -> {
                sendJsonResponse(output, 404, """{"success":false,"message":"Invalid or unrecognised voucher code"}""")
            }
            is VoucherAuthResult.ExpiredOrRevoked -> {
                sendJsonResponse(output, 401, """{"success":false,"message":"Voucher has expired or been revoked"}""")
            }
            is VoucherAuthResult.DeviceMismatch -> {
                sendJsonResponse(output, 403, """{"success":false,"message":"Login rejected: voucher is locked to device (${authResult.boundDevice})"}""")
            }
        }
    }

    private fun handleApiStatus(clientIp: String, output: OutputStream) {
        val session = sessionMap[clientIp]
        if (session == null || !session.isAuthenticated) {
            sendJsonResponse(output, 200, """{"authenticated":false,"ip":"$clientIp"}""")
        } else {
            sendJsonResponse(output, 200, """{"authenticated":true,"ip":"$clientIp","voucher":"${session.voucherCode}","profile":"${session.profileName}"}""")
        }
    }

    private fun handleSpeedTest(output: OutputStream) {
        val junkData = ByteArray(1024 * 512)
        val header = "HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nContent-Length: ${junkData.size}\r\nConnection: close\r\n\r\n"
        output.write(header.toByteArray(StandardCharsets.UTF_8))
        output.write(junkData)
        output.flush()
    }

    fun manuallyAuthorizeClient(ip: String, mac: String, voucherCode: String, profile: VoucherProfile) {
        val session = ClientSession(
            ipAddress = ip,
            macAddress = mac,
            hostname = "Manual-$ip",
            voucherCode = voucherCode,
            profileName = profile.name,
            isAuthenticated = true,
            sessionStartTime = System.currentTimeMillis(),
            lastSeenTime = System.currentTimeMillis(),
            speedLimitDownKbps = profile.downloadSpeedKbps,
            speedLimitUpKbps = profile.uploadSpeedKbps,
            isThrottled = profile.downloadSpeedKbps > 0
        )
        sessionMap[ip] = session
        _activeSessions.value = HashMap(sessionMap)
    }

    fun clearSessions() {
        sessionMap.clear()
        _activeSessions.value = emptyMap()
    }

    fun manuallyDisconnectClient(ip: String) {
        sessionMap.remove(ip)
        _activeSessions.value = HashMap(sessionMap)
    }

    fun updateClientTrafficStats(ip: String, bytesDown: Long, bytesUp: Long, rateDownKbps: Double, rateUpKbps: Double) {
        val current = sessionMap[ip] ?: return
        val updated = current.copy(
            bytesDown = current.bytesDown + bytesDown,
            bytesUp = current.bytesUp + bytesUp,
            currentRateDownKbps = rateDownKbps,
            currentRateUpKbps = rateUpKbps,
            lastSeenTime = System.currentTimeMillis()
        )
        sessionMap[ip] = updated
        _activeSessions.value = HashMap(sessionMap)
    }

    private fun sendHtmlResponse(output: OutputStream, code: Int, status: String, html: String) {
        val bytes = html.toByteArray(StandardCharsets.UTF_8)
        val header = "HTTP/1.1 $code $status\r\n" +
                "Content-Type: text/html; charset=UTF-8\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Cache-Control: no-store, no-cache, must-revalidate\r\n" +
                "Pragma: no-cache\r\n" +
                "Connection: close\r\n\r\n"
        output.write(header.toByteArray(StandardCharsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    private fun sendJsonResponse(output: OutputStream, code: Int, json: String) {
        val bytes = json.toByteArray(StandardCharsets.UTF_8)
        val header = "HTTP/1.1 $code OK\r\n" +
                "Content-Type: application/json; charset=UTF-8\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Cache-Control: no-store\r\n" +
                "Connection: close\r\n\r\n"
        output.write(header.toByteArray(StandardCharsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    /** Always emit absolute Location so captive browsers land on http://gateway:port/login
     *  regardless of the original Host header (e.g. connectivitycheck.gstatic.com). */
    private fun absoluteLocation(location: String): String {
        if (location.startsWith("http://") || location.startsWith("https://")) return location
        return "http://${config.gatewayIp}:${config.serverPort}${if (location.startsWith("/")) location else "/$location"}"
    }

    private fun sendRedirect(output: OutputStream, location: String) {
        val header = "HTTP/1.1 302 Found\r\n" +
                "Location: ${absoluteLocation(location)}\r\n" +
                "Cache-Control: no-store\r\n" +
                "Content-Length: 0\r\n" +
                "Connection: close\r\n\r\n"
        output.write(header.toByteArray(StandardCharsets.UTF_8))
        output.flush()
    }

    private fun sendRedirectWithCookie(output: OutputStream, location: String, cookie: String) {
        val header = "HTTP/1.1 302 Found\r\n" +
                "Location: ${absoluteLocation(location)}\r\n" +
                "Set-Cookie: $cookie\r\n" +
                "Cache-Control: no-store\r\n" +
                "Content-Length: 0\r\n" +
                "Connection: close\r\n\r\n"
        output.write(header.toByteArray(StandardCharsets.UTF_8))
        output.flush()
    }

    private fun sendSuccessResponse(output: OutputStream, body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val header = "HTTP/1.1 200 OK\r\n" +
                "Content-Type: text/plain\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n\r\n"
        output.write(header.toByteArray(StandardCharsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    /**
     * Byte-accurate HTTP/1.1 request parser.
     * The previous implementation mixed BufferedReader.readLine() with reader.read(char[]),
     * which corrupted UTF-8 form bodies (Arabic text) and could hang on missing Content-Length.
     */
    private fun parseRequest(input: InputStream): HttpRequest? {
        val headerOut = ByteArrayOutputStream()
        val one = ByteArray(1)
        val maxHeaderBytes = 64 * 1024
        var total = 0
        while (total < maxHeaderBytes) {
            val read = input.read(one)
            if (read == -1) break
            headerOut.write(one[0].toInt())
            total++
            val buf = headerOut.toByteArray()
            if (total >= 4 &&
                buf[total - 4] == '\r'.code.toByte() && buf[total - 3] == '\n'.code.toByte() &&
                buf[total - 2] == '\r'.code.toByte() && buf[total - 1] == '\n'.code.toByte()
            ) break
        }
        if (total == 0) return null

        val lines = headerOut.toString("ISO-8859-1").split("\r\n")
        val requestLine = lines.firstOrNull() ?: return null
        val parts = requestLine.split(" ")
        if (parts.size < 2) return null

        val method = parts[0].uppercase(Locale.ROOT)
        val fullUri = parts[1]
        val path: String
        val params = mutableMapOf<String, String>()

        val qIndex = fullUri.indexOf('?')
        if (qIndex >= 0) {
            path = fullUri.substring(0, qIndex)
            parseQueryString(fullUri.substring(qIndex + 1), params)
        } else {
            path = fullUri
        }

        var contentLength = 0
        var chunked = false
        val headers = mutableMapOf<String, String>()
        for (i in 1 until lines.size) {
            val currentLine = lines[i]
            if (currentLine.isBlank()) break
            val idx = currentLine.indexOf(':')
            if (idx > 0) {
                val key = currentLine.substring(0, idx).trim().lowercase(Locale.ROOT)
                val value = currentLine.substring(idx + 1).trim()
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
            while (c != -1 && c != '\n'.code) {
                lineBuf.write(c)
                c = input.read()
            }
            if (c == -1) break
            val sizeLine = lineBuf.toString("ISO-8859-1").trim()
            val chunkSize = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
            if (chunkSize == 0) break
            if (chunkSize > 2 * 1024 * 1024) break
            val chunk = ByteArray(chunkSize)
            var read = 0
            while (read < chunkSize) {
                val r = input.read(chunk, read, chunkSize - read)
                if (r == -1) return out.toString("UTF-8")
                read += r
            }
            out.write(chunk)
            input.read() // \r
            input.read() // \n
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
                val k = URLDecoder.decode(kv[0], charset)
                // '+' -> space is correct for application/x-www-form-urlencoded bodies
                val v = URLDecoder.decode(kv[1], charset)
                map[k] = v
            } else {
                map[URLDecoder.decode(pair, charset)] = "on"
            }
        }
    }

    private fun extractJsonCode(body: String): String? {
        if (!body.contains("{") || !body.contains("code")) return null
        return try {
            val idx = body.indexOf("\"code\"")
            if (idx != -1) {
                val sub = body.substring(idx)
                val colon = sub.indexOf(":")
                val quote1 = sub.indexOf("\"", colon + 1)
                val quote2 = sub.indexOf("\"", quote1 + 1)
                if (quote1 != -1 && quote2 != -1) sub.substring(quote1 + 1, quote2) else null
            } else null
        } catch (e: Exception) {
            null
        }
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

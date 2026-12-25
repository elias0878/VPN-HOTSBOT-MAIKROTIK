package com.agon.app.viewmodel

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.agon.app.MikroTikPortalApp
import com.agon.app.model.AdminCredentials
import com.agon.app.model.BlockedClientRecord
import com.agon.app.model.ClientRestriction
import com.agon.app.model.LoginCustomization
import com.agon.app.model.RestrictionType
import com.agon.app.model.ClientSession
import com.agon.app.model.NetworkInterfaceInfo
import com.agon.app.model.PortalConfig
import com.agon.app.model.ShellLogEntry
import com.agon.app.model.SystemStats
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherProfile
import com.agon.app.model.VoucherStatus
import com.agon.app.receiver.HotspotStateReceiver
import com.agon.app.service.CaptivePortalService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.security.SecureRandom

class MainViewModel : ViewModel() {

    private val app = MikroTikPortalApp.instance
    private val repository = app.repository
    private val configRepository = app.configRepository
    private val shellManager = app.shellManager
    private val iptables = app.iptablesController
    private val tc = app.tcManager
    private val tethering = app.tetheringController
    private val server = app.httpServer
    private val random = SecureRandom()

    val vouchers: StateFlow<List<Voucher>> = repository.vouchersFlow
    val profiles: StateFlow<List<VoucherProfile>> = repository.profilesFlow
    val activeSessions: StateFlow<Map<String, ClientSession>> = server.activeSessions
    val isPortalRunning: StateFlow<Boolean> = server.isRunning
    val isRootAvailable: StateFlow<Boolean> = shellManager.isRootAvailable
    val shellLogs: StateFlow<List<ShellLogEntry>> = shellManager.logsFlow

    private val _isHotspotActive = MutableStateFlow(false)
    val isHotspotActive: StateFlow<Boolean> = _isHotspotActive.asStateFlow()

    // Shared with the web Admin Panel through ConfigRepository - editing settings from either
    // the app's Settings screen or the browser Admin Panel updates this exact same state,
    // so both sides are automatically kept in sync in real time.
    val portalConfig: StateFlow<PortalConfig> = configRepository.configFlow
    val adminCredentials: StateFlow<AdminCredentials> = configRepository.credentialsFlow
    val blockedClients: StateFlow<Set<String>> = configRepository.blockedClientsFlow
    val blockedRecords: StateFlow<List<BlockedClientRecord>> = configRepository.blockedRecordsFlow
    val restrictions: StateFlow<List<ClientRestriction>> = configRepository.restrictionsFlow
    val powerSave: StateFlow<Boolean> = configRepository.powerSaveFlow
    val loginCustomization: StateFlow<LoginCustomization> = configRepository.loginCustomizationFlow

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusFilter = MutableStateFlow<VoucherStatus?>(null)
    val statusFilter: StateFlow<VoucherStatus?> = _statusFilter.asStateFlow()

    private val _detectedInterfaces = MutableStateFlow<List<NetworkInterfaceInfo>>(emptyList())
    val detectedInterfaces: StateFlow<List<NetworkInterfaceInfo>> = _detectedInterfaces.asStateFlow()

    private val _activeTab = MutableStateFlow(0)
    val activeTab: StateFlow<Int> = _activeTab.asStateFlow()

    private val _customTerminalCommand = MutableStateFlow("")
    val customTerminalCommand: StateFlow<String> = _customTerminalCommand.asStateFlow()

    // Filtered Vouchers
    val filteredVouchers: StateFlow<List<Voucher>> = combine(
        vouchers,
        _searchQuery,
        _statusFilter
    ) { list, query, filter ->
        list.filter { v ->
            val matchesQuery = query.isBlank() ||
                    v.code.contains(query, ignoreCase = true) ||
                    v.profileName.contains(query, ignoreCase = true) ||
                    v.customerNotes.contains(query, ignoreCase = true) ||
                    (v.boundIp?.contains(query, ignoreCase = true) == true)

            val matchesFilter = (filter == null) || (v.status == filter)

            matchesQuery && matchesFilter
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // System Stats
    val systemStats: StateFlow<SystemStats> = combine(
        vouchers,
        activeSessions,
        isPortalRunning,
        isRootAvailable,
        portalConfig
    ) { vList, sessions, running, root, config ->
        val activeVouchers = vList.count { it.status == VoucherStatus.ACTIVE }
        val expiredVouchers = vList.count { it.status == VoucherStatus.EXPIRED }
        val totalBytes = vList.sumOf { it.totalUsedBytes }
        val activeClients = sessions.values.count { it.isAuthenticated }
        val unauthClients = sessions.values.count { !it.isAuthenticated }

        SystemStats(
            activeClientsCount = activeClients,
            unauthClientsCount = unauthClients,
            totalVouchersCount = vList.size,
            activeVouchersCount = activeVouchers,
            expiredVouchersCount = expiredVouchers,
            currentThroughputDownKbps = 0.0,
            currentThroughputUpKbps = 0.0,
            totalBytesServed = totalBytes,
            isPortalRunning = running,
            isRootAvailable = root,
            serverUrl = "http://${config.gatewayIp}:${config.serverPort}"
        )
    }.stateIn(viewModelScope, SharingStarted.Lazily, SystemStats())

    init {
        refreshInterfaces()
        HotspotStateReceiver.onHotspotStateChanged = { enabled ->
            _isHotspotActive.value = enabled
            refreshInterfaces()
        }
    }

    fun setTab(index: Int) {
        _activeTab.value = index
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setStatusFilter(filter: VoucherStatus?) {
        _statusFilter.value = filter
    }

    fun setTerminalCommand(cmd: String) {
        _customTerminalCommand.value = cmd
    }

    fun refreshInterfaces() {
        viewModelScope.launch(Dispatchers.IO) {
            val list = tethering.detectInterfaces()
            _detectedInterfaces.value = list
            val gwInfo = tethering.detectGatewayInfo()
            val current = configRepository.configFlow.value
            configRepository.updateConfig(
                current.copy(
                    gatewayIp = gwInfo?.gatewayIp ?: current.gatewayIp,
                    hotspotInterface = gwInfo?.interfaceName ?: current.hotspotInterface
                )
            )
            _isHotspotActive.value = tethering.isHotspotEnabled(app)
        }
    }

    fun refreshClients() {
        viewModelScope.launch(Dispatchers.IO) {
            val gateway = portalConfig.value.gatewayIp
            val entries = tethering.scanArpTable()
                .filter { tethering.isInHotspotSubnet(it.first, gateway) }
            for ((ip, mac) in entries) server.ensureClientSession(ip, mac)
            server.removeStaleClientSessions(entries.map { it.first }.toSet())
        }
    }

    fun openHotspotSettings(context: Context) {
        tethering.openHotspotSettings(context)
    }

    fun togglePortal(context: Context) {
        val currentRunning = isPortalRunning.value
        val intent = Intent(context, CaptivePortalService::class.java).apply {
            action = if (currentRunning) CaptivePortalService.ACTION_STOP else CaptivePortalService.ACTION_START
        }
        if (!currentRunning) {
            ContextCompat.startForegroundService(context, intent)
        } else {
            context.startService(intent)
        }
    }

    fun checkRoot() {
        viewModelScope.launch(Dispatchers.IO) {
            shellManager.checkRoot()
        }
    }

    fun createCustomVoucher(voucher: Voucher) {
        viewModelScope.launch {
            repository.insertVoucher(voucher)
        }
    }

    fun generateBatchVouchers(
        count: Int,
        profile: VoucherProfile,
        prefix: String = "MT-",
        codeLength: Int = 6,
        notes: String = ""
    ) {
        viewModelScope.launch {
            repository.generateBatchVouchers(count, profile, prefix, codeLength, notes)
        }
    }

    fun revokeVoucher(code: String) {
        viewModelScope.launch {
            repository.revokeVoucher(code)
            // Immediately kick and disconnect any active session with this code
            val sessions = activeSessions.value
            for ((ip, session) in sessions) {
                if (session.voucherCode == code) {
                    server.manuallyDisconnectClient(ip)
                    iptables.revokeAccess(ip, session.macAddress)
                    tc.removeBandwidthLimit(portalConfig.value.hotspotInterface, ip)
                }
            }
        }
    }

    fun deleteVoucher(id: Long) {
        viewModelScope.launch {
            repository.deleteVoucher(id)
        }
    }

    fun deleteAllVouchers() {
        viewModelScope.launch {
            repository.deleteAllVouchers()
        }
    }

    fun extendVoucher(code: String, minutes: Int) {
        viewModelScope.launch {
            repository.extendVoucherTime(code, minutes)
        }
    }

    fun saveProfile(profile: VoucherProfile) {
        viewModelScope.launch {
            repository.saveProfile(profile)
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            repository.deleteProfile(profileId)
        }
    }

    /** Disconnect a client and PAUSE its voucher (remaining time/data can be reused later). */
    fun kickClient(ip: String) {
        viewModelScope.launch {
            val session = activeSessions.value[ip]
            if (session != null) {
                if (session.voucherCode != null) {
                    repository.pauseVoucher(session.voucherCode)
                }
                if (portalConfig.value.enableAutoDropUnauth) {
                    iptables.revokeAccess(ip, session.macAddress)
                }
                tc.removeBandwidthLimit(portalConfig.value.hotspotInterface, ip)
                server.manuallyDisconnectClient(ip)
            }
        }
    }

    /** Hard-block a client by IP: even established connections are dropped immediately. */
    fun blockClient(ip: String) {
        viewModelScope.launch {
            val session = activeSessions.value[ip]
            if (session?.voucherCode != null) repository.pauseVoucher(session.voucherCode)
            configRepository.blockClient(ip)
            iptables.blockClient(ip)
            tc.removeBandwidthLimit(portalConfig.value.hotspotInterface, ip)
            server.manuallyDisconnectClient(ip)
        }
    }

    fun unblockClient(ip: String) {
        viewModelScope.launch {
            configRepository.unblockClient(ip)
            iptables.unblockClient(ip)
        }
    }

    fun manuallyAuthorizeClient(ip: String, mac: String, profile: VoucherProfile) {
        viewModelScope.launch {
            configRepository.unblockClient(ip)
            iptables.unblockClient(ip)
            val code = "MANUAL-${random.nextInt(9000) + 1000}"
            val voucher = Voucher(
                code = code,
                profileName = profile.name,
                timeLimitMinutes = profile.timeLimitMinutes,
                dataLimitMb = profile.dataLimitMb,
                downloadSpeedKbps = profile.downloadSpeedKbps,
                uploadSpeedKbps = profile.uploadSpeedKbps,
                status = VoucherStatus.ACTIVE,
                boundIp = ip,
                boundMac = mac,
                customerNotes = "Admin Manual Bypass"
            )
            repository.insertVoucher(voucher)
            iptables.grantAccess(ip, mac)
            tc.applyBandwidthLimit(portalConfig.value.hotspotInterface, ip, profile.downloadSpeedKbps, profile.uploadSpeedKbps)
            server.manuallyAuthorizeClient(ip, mac, code, profile)
        }
    }

    fun simulateNewConnectedClient() {
        viewModelScope.launch {
            val lastOctet = random.nextInt(150) + 50
            val ip = "192.168.43.$lastOctet"
            val mac = String.format(
                "%02X:%02X:%02X:%02X:%02X:%02X",
                0xDC, 0xA6, 0x32, random.nextInt(256), random.nextInt(256), random.nextInt(256)
            )
            val availableProfiles = profiles.value
            val profile = availableProfiles.randomOrNull() ?: VoucherProfile.DEFAULT_PROFILES.first()

            val unusedVouchers = vouchers.value.filter { it.status == VoucherStatus.UNUSED }
            val voucher = if (unusedVouchers.isNotEmpty()) {
                unusedVouchers.random()
            } else {
                val newCode = "SIM-${random.nextInt(9000) + 1000}"
                val v = Voucher(
                    code = newCode,
                    profileName = profile.name,
                    timeLimitMinutes = profile.timeLimitMinutes,
                    dataLimitMb = profile.dataLimitMb,
                    downloadSpeedKbps = profile.downloadSpeedKbps,
                    uploadSpeedKbps = profile.uploadSpeedKbps
                )
                val id = repository.insertVoucher(v)
                v.copy(id = id)
            }

            repository.activateVoucher(voucher.code, ip, mac)
            iptables.grantAccess(ip, mac)
            tc.applyBandwidthLimit(portalConfig.value.hotspotInterface, ip, voucher.downloadSpeedKbps, voucher.uploadSpeedKbps)
            server.manuallyAuthorizeClient(ip, mac, voucher.code, profile)
        }
    }

    fun executeCustomTerminalCommand(cmd: String) {
        if (cmd.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            shellManager.execute(cmd.trim(), requireRoot = true)
        }
    }

    fun clearTerminalLogs() {
        shellManager.clearLogs()
    }

    fun updatePortalConfig(config: PortalConfig) {
        viewModelScope.launch {
            val safePort = if (config.serverPort == com.agon.app.server.MikrotikHttpServer.HTTPS_PORT) {
                PortalConfig().serverPort
            } else config.serverPort.coerceIn(1, 65535)
            val safe = config.copy(
                serverPort = safePort,
                sessionCheckIntervalSeconds = config.sessionCheckIntervalSeconds.coerceIn(3, 300)
            )
            configRepository.updateConfig(safe)
            // When the foreground service is running it applies config changes in its monitor loop;
            // otherwise restart the app-launched server directly so the new port takes effect.
            val serviceRunning = CaptivePortalService.instance?.serviceRunning?.value == true
            if (!serviceRunning) server.restart()
        }
    }

    fun setPowerSave(enabled: Boolean) {
        viewModelScope.launch { configRepository.updatePowerSave(enabled) }
    }

    /** Live per-client speed cap applied via tc and persisted on the voucher. */
    fun updateClientSpeed(ip: String, downKbps: Int, upKbps: Int) {
        viewModelScope.launch {
            val down = downKbps.coerceIn(0, 1_000_000)
            val up = upKbps.coerceIn(0, 1_000_000)
            server.updateClientSpeedLimit(ip, down, up)
            tc.applyBandwidthLimit(portalConfig.value.hotspotInterface, ip, down, up)
            activeSessions.value[ip]?.voucherCode?.let { code ->
                repository.updateVoucherSpeeds(code, down, up)
            }
        }
    }

    fun addRestriction(clientKey: String, type: RestrictionType, target: String, note: String = "") {
        viewModelScope.launch {
            configRepository.addRestriction(clientKey, type, target, note)
            server.onRulesDirty?.invoke()
            app.dnsFilterServer.start()
        }
    }

    fun removeRestriction(id: String) {
        viewModelScope.launch {
            configRepository.removeRestriction(id)
            server.onRulesDirty?.invoke()
        }
    }

    fun toggleRestriction(id: String) {
        viewModelScope.launch {
            configRepository.toggleRestriction(id)
            server.onRulesDirty?.invoke()
        }
    }

    fun updateAdminCredentials(credentials: AdminCredentials) {
        viewModelScope.launch {
            configRepository.updateCredentials(credentials)
        }
    }

    fun editVoucher(
        code: String,
        profileName: String,
        timeLimitMinutes: Int,
        dataLimitMb: Long,
        downloadSpeedKbps: Int,
        uploadSpeedKbps: Int,
        simultaneousDevices: Int,
        status: VoucherStatus,
        customerNotes: String
    ) {
        viewModelScope.launch {
            repository.editVoucher(
                code = code,
                profileName = profileName,
                timeLimitMinutes = timeLimitMinutes,
                dataLimitMb = dataLimitMb,
                downloadSpeedKbps = downloadSpeedKbps,
                uploadSpeedKbps = uploadSpeedKbps,
                simultaneousDevices = simultaneousDevices,
                status = status,
                customerNotes = customerNotes
            )
            // If the edit revoked/expired an actively connected voucher, kick it immediately
            if (status == VoucherStatus.REVOKED || status == VoucherStatus.EXPIRED) {
                val sessions = activeSessions.value
                for ((ip, session) in sessions) {
                    if (session.voucherCode == code) {
                        server.manuallyDisconnectClient(ip)
                        iptables.revokeAccess(ip, session.macAddress)
                        tc.removeBandwidthLimit(portalConfig.value.hotspotInterface, ip)
                    }
                }
            }
        }
    }

    fun extendVoucherData(code: String, additionalMb: Long) {
        viewModelScope.launch {
            repository.extendVoucherData(code, additionalMb)
        }
    }
}

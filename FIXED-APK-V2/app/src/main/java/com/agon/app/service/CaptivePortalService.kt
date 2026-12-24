package com.agon.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.agon.app.MainActivity
import com.agon.app.MikroTikPortalApp
import com.agon.app.data.ConfigRepository
import com.agon.app.db.VoucherRepository
import com.agon.app.model.ClientSession
import com.agon.app.model.PortalConfig
import com.agon.app.model.VoucherStatus
import com.agon.app.root.DnsmasqController
import com.agon.app.root.IptablesController
import com.agon.app.root.RootShellManager
import com.agon.app.root.TetheringController
import com.agon.app.root.TrafficControlManager
import com.agon.app.server.MikrotikHttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.DecimalFormat

class CaptivePortalService : Service() {

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var monitorJob: Job? = null

    lateinit var repository: VoucherRepository
    lateinit var configRepository: ConfigRepository
    lateinit var shellManager: RootShellManager
    lateinit var iptablesController: IptablesController
    lateinit var tcManager: TrafficControlManager
    lateinit var dnsmasqController: DnsmasqController
    lateinit var tetheringController: TetheringController
    lateinit var httpServer: MikrotikHttpServer

    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    private val _totalThroughputDownKbps = MutableStateFlow(0.0)
    val totalThroughputDownKbps: StateFlow<Double> = _totalThroughputDownKbps.asStateFlow()

    private val _totalThroughputUpKbps = MutableStateFlow(0.0)
    val totalThroughputUpKbps: StateFlow<Double> = _totalThroughputUpKbps.asStateFlow()

    private val _totalBytesServed = MutableStateFlow(0L)
    val totalBytesServed: StateFlow<Long> = _totalBytesServed.asStateFlow()

    private var portalConfig = PortalConfig()
    private var lastAppliedConfig: PortalConfig? = null
    private var lastRuleSignature = ""
    private val previousCounters = mutableMapOf<String, Pair<Long, Long>>() // IP -> (bytesDown, bytesUp)

    companion object {
        const val CHANNEL_ID = "mikrotik_captive_portal_channel"
        const val NOTIFICATION_ID = 9901
        const val ACTION_START = "com.agon.app.action.START"
        const val ACTION_STOP = "com.agon.app.action.STOP"

        var instance: CaptivePortalService? = null
    }

    inner class LocalBinder : Binder() {
        fun getService(): CaptivePortalService = this@CaptivePortalService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        instance = this

        val app = application as MikroTikPortalApp
        repository = app.repository
        configRepository = app.configRepository
        shellManager = app.shellManager
        iptablesController = app.iptablesController
        tcManager = app.tcManager
        dnsmasqController = app.dnsmasqController
        tetheringController = app.tetheringController
        httpServer = app.httpServer

        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action ?: ACTION_START) {
            ACTION_START -> {
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification("MikroTik Hotspot Portal Active", "Listening on port ${portalConfig.serverPort}")
                )
                startPortalEngine()
            }
            ACTION_STOP -> {
                stopPortalEngine()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_STICKY
    }

    fun startPortalEngine(config: PortalConfig? = null) {
        if (_serviceRunning.value) return
        val baseConfig = config ?: configRepository.configFlow.value
        this.portalConfig = baseConfig
        _serviceRunning.value = true

        serviceScope.launch {
            // 1. Turn on WiFi Hotspot if root available
            tetheringController.enableHotspot(this@CaptivePortalService, shellManager)

            // 2. Detect real hotspot interface & gateway (fixes wrong-IP redirects)
            val gatewayInfo = tetheringController.detectGatewayInfo()
            val effectiveConfig = baseConfig.copy(
                gatewayIp = gatewayInfo?.gatewayIp ?: baseConfig.gatewayIp,
                hotspotInterface = gatewayInfo?.interfaceName ?: baseConfig.hotspotInterface
            )
            portalConfig = effectiveConfig
            lastAppliedConfig = effectiveConfig
            configRepository.updateConfig(effectiveConfig)

            // 3. Start HTTP + HTTPS captive server (idempotent)
            httpServer.start()

            // 4. Initialize root networking rules if root is available
            if (shellManager.checkRoot()) {
                applyFirewall(effectiveConfig)
                tcManager.setupQdisc(effectiveConfig.hotspotInterface)
                if (effectiveConfig.enableDnsmasqSpoofing) {
                    dnsmasqController.configureDnsmasqInterception(effectiveConfig.gatewayIp)
                }
            }

            // 5. Start periodic monitor, ARP client discovery & rule sync loop
            startMonitoringLoop()
        }
    }

    private suspend fun applyFirewall(config: PortalConfig) {
        val allowed = httpServer.getAuthenticatedClients()
        val blocked = configRepository.blockedClientsFlow.value
        val signature = buildRuleSignature(config, allowed, blocked)
        if (signature == lastRuleSignature) return
        iptablesController.initializeCaptivePortal(
            config = config,
            allowedClients = allowed,
            blockedIps = blocked,
            httpsRedirectPort = httpServer.getHttpsRedirectPort()
        )
        lastRuleSignature = signature
    }

    private fun buildRuleSignature(
        config: PortalConfig,
        allowed: Map<String, String?>,
        blocked: Set<String>
    ): String = listOf(
        config.gatewayIp,
        config.hotspotInterface,
        config.serverPort,
        config.enableAutoDropUnauth.toString(),
        httpServer.getHttpsRedirectPort().toString(),
        allowed.entries.sortedBy { it.key }.joinToString(";") { "${it.key}=${it.value}" },
        blocked.sorted().joinToString(";")
    ).joinToString("|")

    fun stopPortalEngine() {
        _serviceRunning.value = false
        monitorJob?.cancel()
        previousCounters.clear()
        lastRuleSignature = ""

        serviceScope.launch {
            httpServer.stop()
            httpServer.clearSessions()

            if (shellManager.isRootAvailable.value) {
                iptablesController.flushRules()
                tcManager.clearTc(portalConfig.hotspotInterface)
                dnsmasqController.cleanupDnsmasq()
                tetheringController.disableHotspot(this@CaptivePortalService, shellManager)
            }
        }
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            var lastTick = System.currentTimeMillis()
            while (isActive && _serviceRunning.value) {
                try {
                    val now = System.currentTimeMillis()
                    val elapsedSeconds = ((now - lastTick) / 1000L).coerceIn(1, 60).toInt()
                    lastTick = now

                    // React immediately when settings change from either the app or web admin panel
                    val liveConfig = configRepository.configFlow.value
                    if (liveConfig != lastAppliedConfig || !httpServer.isRunning.value) {
                        lastAppliedConfig = liveConfig
                        portalConfig = liveConfig
                        httpServer.restart()
                        if (shellManager.isRootAvailable.value) {
                            lastRuleSignature = ""
                            applyFirewall(liveConfig)
                            tcManager.setupQdisc(liveConfig.hotspotInterface)
                            if (liveConfig.enableDnsmasqSpoofing) {
                                dnsmasqController.configureDnsmasqInterception(liveConfig.gatewayIp)
                            }
                        }
                    }

                    // Discover all connected clients from ARP so UNAUTH devices can be seen/controlled
                    discoverClients()

                    // Keep iptables rules in sync with sessions + blocklist
                    if (shellManager.isRootAvailable.value) {
                        applyFirewall(portalConfig)
                    }

                    checkAndEnforceSessions(elapsedSeconds)
                } catch (e: Exception) {
                    // Ignore transient monitor errors; next tick will recover
                }
                delay(portalConfig.sessionCheckIntervalSeconds.coerceIn(3, 300) * 1000L)
            }
        }
    }

    private fun discoverClients() {
        val gateway = portalConfig.gatewayIp
        val arpEntries = tetheringController.scanArpTable()
            .filter { tetheringController.isInHotspotSubnet(it.first, gateway) }
        val ipSet = arpEntries.map { it.first }.toSet()
        for ((ip, mac) in arpEntries) {
            httpServer.ensureClientSession(ip, mac)
        }
        httpServer.removeStaleClientSessions(ipSet)
    }

    private suspend fun checkAndEnforceSessions(elapsedSeconds: Int) {
        val activeSessions = httpServer.activeSessions.value
        val iptablesCounters = if (shellManager.isRootAvailable.value) {
            iptablesController.fetchTrafficCounters()
        } else emptyMap()

        var totalDownThisTick = 0L
        var totalUpThisTick = 0L

        val currentActiveIps = activeSessions.filterValues { it.isAuthenticated }.keys
        previousCounters.keys.retainAll(currentActiveIps)

        for ((ip, session) in activeSessions) {
            if (!session.isAuthenticated) continue

            val code = session.voucherCode ?: continue
            val voucher = repository.getVoucherByCode(code)

            if (voucher == null || voucher.isExpired || voucher.status == VoucherStatus.REVOKED) {
                revokeAndKick(ip, session)
                continue
            }

            val hwCounters = iptablesCounters[ip]
            val deltaDown: Long
            val deltaUp: Long

            if (hwCounters != null) {
                val prev = previousCounters[ip]
                if (prev == null) {
                    deltaDown = hwCounters.first
                    deltaUp = hwCounters.second
                    previousCounters[ip] = hwCounters
                } else {
                    deltaDown = if (hwCounters.first >= prev.first) (hwCounters.first - prev.first) else hwCounters.first
                    deltaUp = if (hwCounters.second >= prev.second) (hwCounters.second - prev.second) else hwCounters.second
                    previousCounters[ip] = hwCounters
                }
            } else if (portalConfig.simulateTrafficInDemo) {
                deltaDown = ((15 + (ip.hashCode() % 50).coerceAtLeast(10)) * 1024L)
                deltaUp = ((5 + (ip.hashCode() % 15).coerceAtLeast(3)) * 1024L)
            } else {
                deltaDown = 0L
                deltaUp = 0L
            }

            totalDownThisTick += deltaDown
            totalUpThisTick += deltaUp

            val updatedVoucher = repository.updateVoucherUsage(
                code = code,
                deltaBytesDown = deltaDown,
                deltaBytesUp = deltaUp,
                deltaSeconds = elapsedSeconds.toLong()
            )

            val safeElapsed = elapsedSeconds.coerceAtLeast(1)
            val rateDownKbps = (deltaDown * 8.0) / (safeElapsed * 1000.0)
            val rateUpKbps = (deltaUp * 8.0) / (safeElapsed * 1000.0)

            httpServer.updateClientTrafficStats(ip, deltaDown, deltaUp, rateDownKbps, rateUpKbps)

            if (updatedVoucher != null && updatedVoucher.status == VoucherStatus.EXPIRED) {
                revokeAndKick(ip, session)
            }
        }

        val safeSec = elapsedSeconds.coerceAtLeast(1)
        val totalDownRate = (totalDownThisTick * 8.0) / (safeSec * 1000.0)
        val totalUpRate = (totalUpThisTick * 8.0) / (safeSec * 1000.0)
        _totalThroughputDownKbps.value = totalDownRate
        _totalThroughputUpKbps.value = totalUpRate
        _totalBytesServed.value = _totalBytesServed.value + (totalDownThisTick + totalUpThisTick)

        val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val df = DecimalFormat("#.##")
        val activeCount = activeSessions.values.count { it.isAuthenticated }
        val text = "Active Clients: $activeCount | ⬇ ${df.format(totalDownRate)} Kbps | ⬆ ${df.format(totalUpRate)} Kbps"
        notifManager.notify(NOTIFICATION_ID, buildNotification("MikroTik Hotspot Portal Active", text))
    }

    private suspend fun revokeAndKick(ip: String, session: ClientSession) {
        if (portalConfig.enableAutoDropUnauth) {
            iptablesController.revokeAccess(ip, session.macAddress)
        }
        tcManager.removeBandwidthLimit(portalConfig.hotspotInterface, ip)
        httpServer.manuallyDisconnectClient(ip)
        previousCounters.remove(ip)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "MikroTik Captive Portal",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "MikroTik Hotspot Gateway Foreground Monitor"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, content: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        stopPortalEngine()
        instance = null
        super.onDestroy()
    }
}

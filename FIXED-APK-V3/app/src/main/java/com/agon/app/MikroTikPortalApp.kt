package com.agon.app

import android.app.Application
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.agon.app.data.ConfigRepository
import com.agon.app.data.SettingsStore
import com.agon.app.db.VoucherRepository
import com.agon.app.receiver.HotspotStateReceiver
import com.agon.app.root.ClientIdentityResolver
import com.agon.app.root.DnsmasqController
import com.agon.app.root.IptablesController
import com.agon.app.root.RootShellManager
import com.agon.app.root.TetheringController
import com.agon.app.root.TrafficControlManager
import com.agon.app.server.AdminSessionManager
import com.agon.app.server.DnsFilterServer
import com.agon.app.server.MikrotikHttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MikroTikPortalApp : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var settingsStore: SettingsStore
        private set
    lateinit var configRepository: ConfigRepository
        private set
    lateinit var repository: VoucherRepository
        private set
    lateinit var shellManager: RootShellManager
        private set
    lateinit var iptablesController: IptablesController
        private set
    lateinit var tcManager: TrafficControlManager
        private set
    lateinit var dnsmasqController: DnsmasqController
        private set
    lateinit var identityResolver: ClientIdentityResolver
        private set
    lateinit var dnsFilterServer: DnsFilterServer
        private set
    lateinit var tetheringController: TetheringController
        private set
    lateinit var adminSessionManager: AdminSessionManager
        private set
    lateinit var httpServer: MikrotikHttpServer
        private set

    private var hotspotReceiverRegistered = false

    override fun onCreate() {
        super.onCreate()
        instance = this

        settingsStore = SettingsStore(this)
        configRepository = ConfigRepository(settingsStore, applicationScope)

        repository = VoucherRepository(this)
        shellManager = RootShellManager()
        iptablesController = IptablesController(shellManager)
        tcManager = TrafficControlManager(shellManager)
        dnsmasqController = DnsmasqController(shellManager)
        tetheringController = TetheringController()
        identityResolver = ClientIdentityResolver(this)
        dnsFilterServer = DnsFilterServer(configRepository)
        adminSessionManager = AdminSessionManager()
        httpServer = MikrotikHttpServer(
            appContext = this,
            repository = repository,
            iptablesController = iptablesController,
            tcManager = tcManager,
            tetheringController = tetheringController,
            identityResolver = identityResolver,
            dnsFilterServer = dnsFilterServer,
            configRepository = configRepository,
            adminSessionManager = adminSessionManager
        )

        // Start the captive portal HTTP/HTTPS server as soon as the app launches so that
        // /login and /admin are reachable immediately (not only after pressing the power button).
        httpServer.start()

        // Android 8+ no longer delivers WIFI_AP_STATE_CHANGED to manifest receivers reliably;
        // a dynamic non-exported receiver restores auto-start/stop on supported ROMs.
        registerHotspotReceiver()
    }

    private fun registerHotspotReceiver() {
        if (hotspotReceiverRegistered) return
        try {
            ContextCompat.registerReceiver(
                this,
                HotspotStateReceiver(),
                IntentFilter(HotspotStateReceiver.WIFI_AP_STATE_CHANGED_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            hotspotReceiverRegistered = true
        } catch (e: Exception) {
            // ROM does not allow dynamic receiver registration; manifest receiver remains.
        }
    }

    companion object {
        lateinit var instance: MikroTikPortalApp
            private set
    }
}

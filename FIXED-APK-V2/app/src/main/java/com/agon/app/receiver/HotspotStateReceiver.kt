package com.agon.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.agon.app.service.CaptivePortalService

class HotspotStateReceiver : BroadcastReceiver() {

    companion object {
        const val WIFI_AP_STATE_CHANGED_ACTION = "android.net.wifi.WIFI_AP_STATE_CHANGED"
        const val EXTRA_WIFI_AP_STATE = "wifi_state"

        const val WIFI_AP_STATE_DISABLING = 10
        const val WIFI_AP_STATE_DISABLED = 11
        const val WIFI_AP_STATE_ENABLING = 12
        const val WIFI_AP_STATE_ENABLED = 13
        const val WIFI_AP_STATE_FAILED = 14

        var onHotspotStateChanged: ((Boolean) -> Unit)? = null
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == WIFI_AP_STATE_CHANGED_ACTION || action == "android.net.wifi.WIFI_AP_STATE_CHANGED") {
            val state = intent.getIntExtra(EXTRA_WIFI_AP_STATE, -1)
            when (state) {
                WIFI_AP_STATE_ENABLED -> {
                    onHotspotStateChanged?.invoke(true)
                    // Auto-start Captive Portal service if not running
                    val startIntent = Intent(context, CaptivePortalService::class.java).apply {
                        this.action = CaptivePortalService.ACTION_START
                    }
                    try {
                        ContextCompat.startForegroundService(context, startIntent)
                    } catch (e: Exception) {
                        // Ignore if background restrictions apply
                    }
                }
                WIFI_AP_STATE_DISABLED, WIFI_AP_STATE_DISABLING -> {
                    onHotspotStateChanged?.invoke(false)
                    // Auto-stop Captive Portal service when hotspot turned off in device settings
                    val stopIntent = Intent(context, CaptivePortalService::class.java).apply {
                        this.action = CaptivePortalService.ACTION_STOP
                    }
                    try {
                        context.startService(stopIntent)
                    } catch (e: Exception) {
                        // Ignore
                    }
                }
            }
        }
    }
}

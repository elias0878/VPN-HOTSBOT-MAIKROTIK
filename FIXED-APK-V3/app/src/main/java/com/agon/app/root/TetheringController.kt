package com.agon.app.root

import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.provider.Settings
import com.agon.app.model.NetworkInterfaceInfo
import java.lang.reflect.Method
import java.net.InetAddress
import java.net.NetworkInterface

data class GatewayInfo(val gatewayIp: String, val interfaceName: String)

class TetheringController {

    /**
     * Checks if WiFi Hotspot / AP is active
     */
    fun isHotspotEnabled(context: Context): Boolean {
        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val method: Method = wifiManager.javaClass.getDeclaredMethod("isWifiApEnabled")
            method.isAccessible = true
            method.invoke(wifiManager) as? Boolean ?: false
        } catch (e: Exception) {
            // Fallback: check if an AP interface has an IP
            val ifaces = detectInterfaces()
            ifaces.any { it.isHotspotCandidate && it.isUp }
        }
    }

    /**
     * Attempts to turn on WiFi Hotspot via root shell commands
     */
    suspend fun enableHotspot(context: Context, shellManager: RootShellManager): Boolean {
        if (shellManager.isRootAvailable.value) {
            val cmds = listOf(
                "cmd connectivity start-tethering 0",
                "cmd tethering start-tethering wifi",
                "cmd tethering start-tethering 0",
                "service call connectivity 24 i32 0"
            )
            for (cmd in cmds) {
                val res = shellManager.execute(cmd, requireRoot = true)
                if (res.exitCode == 0) return true
            }
        }
        return false
    }

    /**
     * Attempts to turn off WiFi Hotspot via root shell commands
     */
    suspend fun disableHotspot(context: Context, shellManager: RootShellManager): Boolean {
        if (shellManager.isRootAvailable.value) {
            val cmds = listOf(
                "cmd connectivity stop-tethering 0",
                "cmd tethering stop-tethering 0",
                "cmd connectivity stop-tethering wifi",
                "cmd tethering stop-tethering wifi"
            )
            for (cmd in cmds) {
                val res = shellManager.execute(cmd, requireRoot = true)
                if (res.exitCode == 0) return true
            }
        }
        return false
    }

    /**
     * Opens Android Native Tethering / Hotspot Settings
     */
    fun openHotspotSettings(context: Context) {
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                setClassName("com.android.settings", "com.android.settings.TetherSettings")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                val intent = Intent("android.settings.TETHER_SETTINGS").apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            } catch (e2: Exception) {
                val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            }
        }
    }

    /**
     * Finds active tethering interface or default wlan interface
     */
    fun detectInterfaces(): List<NetworkInterfaceInfo> {
        val list = mutableListOf<NetworkInterfaceInfo>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return list
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isLoopback) continue

                val addresses = iface.inetAddresses
                var ipStr = ""
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (!addr.isLoopbackAddress && addr is InetAddress && addr.hostAddress != null) {
                        val host = addr.hostAddress ?: ""
                        if (!host.contains(":")) { // IPv4
                            ipStr = host
                            break
                        }
                    }
                }

                if (ipStr.isNotEmpty()) {
                    val name = iface.name
                    val isCandidate = isApInterfaceName(name) || name.startsWith("wlan")
                    list.add(
                        NetworkInterfaceInfo(
                            name = name,
                            displayName = iface.displayName ?: name,
                            ipAddress = ipStr,
                            isUp = iface.isUp,
                            isHotspotCandidate = isCandidate
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // Fallback
        }
        return list
    }

    /**
     * Robustly resolves both the hotspot gateway IP and its real Linux interface name.
     * The original implementation only checked four hard-coded IP prefixes and could
     * pick the STA wlan0 address as the "gateway", causing every captive-portal redirect
     * to point at an unreachable host so the login page never appeared.
     */
    fun detectGatewayInfo(): GatewayInfo? {
        val ifaces = detectInterfaces().filter { it.isUp }
        val byScore = compareByDescending<NetworkInterfaceInfo> { isLikelyGatewayIp(it.ipAddress) }
            .thenByDescending { it.isHotspotCandidate }

        // 1. Prefer dedicated Android AP interfaces (ap0, softap0, swlan0, rndis0, ...)
        val ap = ifaces.filter { isApInterfaceName(it.name) }.sortedWith(byScore).firstOrNull()
        if (ap != null) return GatewayInfo(ap.ipAddress, ap.name)

        // 2. Otherwise any interface carrying a typical gateway address (*.1)
        val gatewayLike = ifaces.filter { isLikelyGatewayIp(it.ipAddress) }.sortedWith(byScore).firstOrNull()
        if (gatewayLike != null) return GatewayInfo(gatewayLike.ipAddress, gatewayLike.name)

        // 3. Last resort: any hotspot candidate
        val candidate = ifaces.firstOrNull { it.isHotspotCandidate }
        return candidate?.let { GatewayInfo(it.ipAddress, it.name) }
    }

    fun getPreferredGatewayIp(): String = detectGatewayInfo()?.gatewayIp ?: "192.168.43.1"

    fun getPreferredHotspotInterface(): String = detectGatewayInfo()?.interfaceName ?: "wlan0"

    fun isApInterfaceName(name: String): Boolean =
        name.startsWith("ap") || name.startsWith("softap") || name.startsWith("swlan") ||
            name.startsWith("rndis") || name.startsWith("tether")

    fun isLikelyGatewayIp(ip: String): Boolean {
        val parts = ip.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4 || parts[3] != 1) return false
        return parts[0] == 192 || parts[0] == 10 || (parts[0] == 172 && parts[1] in 16..31)
    }

    /** True when [ip] belongs to the same /24 hotspot subnet as [gatewayIp]. */
    fun isInHotspotSubnet(ip: String, gatewayIp: String): Boolean {
        val a = ip.split(".").mapNotNull { it.toIntOrNull() }
        val b = gatewayIp.split(".").mapNotNull { it.toIntOrNull() }
        if (a.size != 4 || b.size != 4) return false
        return a[0] == b[0] && a[1] == b[1] && a[2] == b[2] && a[3] != b[3]
    }

    /**
     * Reads /proc/net/arp to discover connected clients
     */
    fun scanArpTable(): List<Pair<String, String>> {
        val clients = mutableListOf<Pair<String, String>>()
        try {
            val file = java.io.File("/proc/net/arp")
            if (file.exists()) {
                file.forEachLine { line ->
                    val tokens = line.trim().split("\\s+".toRegex())
                    if (tokens.size >= 4 && tokens[0] != "IP") {
                        val ip = tokens[0]
                        val mac = tokens[3]
                        if (mac != "00:00:00:00:00:00" && mac.contains(":")) {
                            clients.add(Pair(ip, mac.uppercase()))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Arp read fallback
        }
        return clients
    }

    /**
     * Resolves the hardware MAC address for a specific client IP from ARP table
     */
    fun resolveMacForIp(ip: String): String? {
        return scanArpTable().firstOrNull { it.first == ip }?.second?.uppercase()
            ?.takeIf { it.isNotBlank() && it != "00:00:00:00:00:00" }
    }
}

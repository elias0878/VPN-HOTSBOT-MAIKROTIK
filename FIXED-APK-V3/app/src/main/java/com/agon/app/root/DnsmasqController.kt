package com.agon.app.root

import com.agon.app.model.ShellLogEntry

class DnsmasqController(private val shellManager: RootShellManager) {

    companion object {
        val CAPTIVE_DOMAINS = listOf(
            "captive.apple.com",
            "connectivitycheck.gstatic.com",
            "connectivitycheck.android.com",
            "www.msftconnecttest.com",
            "msftconnecttest.com",
            "detectportal.firefox.com",
            "hotspot.mikrotik.com",
            "router.lan",
            "login.wifi",
            "hotspot.local"
        )
    }

    suspend fun configureDnsmasqInterception(gatewayIp: String): List<ShellLogEntry> {
        val hostsEntries = CAPTIVE_DOMAINS.joinToString("\n") { "$gatewayIp $it" }
        val cmds = listOf(
            // Append captive detection domains to hosts / dnsmasq hosts
            "mkdir -p /data/local/tmp/mikrotik",
            "echo \"$hostsEntries\" > /data/local/tmp/mikrotik/captive_hosts.conf",
            // Attempt to tell dnsmasq to re-read or inject dnsmasq config if present
            "killall -HUP dnsmasq 2>/dev/null || true"
        )
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    suspend fun cleanupDnsmasq(): List<ShellLogEntry> {
        val cmds = listOf(
            "rm -f /data/local/tmp/mikrotik/captive_hosts.conf 2>/dev/null"
        )
        return shellManager.executeBatch(cmds, requireRoot = true)
    }
}

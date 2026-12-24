package com.agon.app.root

import com.agon.app.model.PortalConfig
import com.agon.app.model.ShellLogEntry

class IptablesController(private val shellManager: RootShellManager) {

    companion object {
        const val CHAIN_NAT = "MT_CAPTIVE_NAT"
        const val CHAIN_FWD = "MT_CAPTIVE_FWD"
        const val HTTPS_PORT = 8443
    }

    /**
     * Rebuilds the NAT and FORWARD chains from authoritative state in one deterministic pass.
     * This is what makes "Disconnect / Block / Reconnect" reliable: there are no stale DROP or
     * ACCEPT rules left over from earlier sessions, and blocked-client DROPs are always evaluated
     * before the RELATED,ESTABLISHED bypass.
     *
     * @param allowedClients authenticated client IP -> MAC (may be null when ARP is unavailable)
     * @param blockedIps     clients hard-blocked by the administrator
     */
    suspend fun syncClientRules(
        config: PortalConfig,
        allowedClients: Map<String, String?>,
        blockedIps: Set<String>,
        httpsRedirectPort: Int = HTTPS_PORT
    ): List<ShellLogEntry> {
        val cmds = mutableListOf<String>()
        val iface = config.hotspotInterface.ifBlank { "wlan0" }
        val port = config.serverPort.coerceIn(1, 65535)

        cmds.addAll(baseSetupCommands(config, iface, port))

        // NAT chain: authenticated clients bypass redirection FIRST
        for (ip in allowedClients.keys) {
            cmds.add("iptables -t nat -A $CHAIN_NAT -s $ip -j ACCEPT")
        }

        // NAT chain: portal itself, DNS/DHCP, then interface-scoped HTTP/HTTPS interception
        cmds.addAll(baseNatCommands(config, iface, port, httpsRedirectPort))

        // FORWARD chain: hard blocks FIRST (before ESTABLISHED bypass)
        for (ip in blockedIps) {
            cmds.add("iptables -A $CHAIN_FWD -s $ip -j DROP")
            cmds.add("iptables -A $CHAIN_FWD -d $ip -j DROP")
        }

        cmds.addAll(baseForwardCommands(iface))

        // FORWARD chain: authenticated clients
        for ((ip, mac) in allowedClients) {
            if (!mac.isNullOrBlank() && mac.contains(":")) {
                cmds.add("iptables -A $CHAIN_FWD -s $ip -m mac --mac-source $mac -j ACCEPT")
            } else {
                cmds.add("iptables -A $CHAIN_FWD -s $ip -j ACCEPT")
            }
            cmds.add("iptables -A $CHAIN_FWD -d $ip -j ACCEPT")
        }

        // FORWARD chain: final drop for all remaining unauthenticated hotspot traffic
        cmds.add("iptables -A $CHAIN_FWD -i $iface -j DROP")
        if (iface != "ap0") cmds.add("iptables -A $CHAIN_FWD -i ap0 -j DROP")
        if (iface != "rndis0") cmds.add("iptables -A $CHAIN_FWD -i rndis0 -j DROP")

        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    /** Initialises chains and base rules (optionally including current client state). */
    suspend fun initializeCaptivePortal(
        config: PortalConfig,
        allowedClients: Map<String, String?> = emptyMap(),
        blockedIps: Set<String> = emptySet(),
        httpsRedirectPort: Int = HTTPS_PORT
    ): List<ShellLogEntry> = syncClientRules(config, allowedClients, blockedIps, httpsRedirectPort)

    private fun baseSetupCommands(config: PortalConfig, iface: String, port: Int): List<String> = listOf(
        "echo 1 > /proc/sys/net/ipv4/ip_forward",
        "iptables -t nat -N $CHAIN_NAT 2>/dev/null || true",
        "iptables -t nat -F $CHAIN_NAT",
        "iptables -t nat -C PREROUTING -j $CHAIN_NAT 2>/dev/null || iptables -t nat -I PREROUTING 1 -j $CHAIN_NAT",
        "iptables -N $CHAIN_FWD 2>/dev/null || true",
        "iptables -F $CHAIN_FWD",
        "iptables -C FORWARD -j $CHAIN_FWD 2>/dev/null || iptables -I FORWARD 1 -j $CHAIN_FWD"
    )

    private fun baseNatCommands(config: PortalConfig, iface: String, port: Int, httpsRedirectPort: Int): List<String> = listOf(
        "iptables -t nat -A $CHAIN_NAT -d ${config.gatewayIp} -j ACCEPT",
        "iptables -t nat -A $CHAIN_NAT -p udp --dport 53 -j ACCEPT",
        "iptables -t nat -A $CHAIN_NAT -p udp --dport 67:68 -j ACCEPT",
        // Interface-scoped so the phone's own upstream Wi-Fi / cellular traffic is NOT hijacked.
        "iptables -t nat -A $CHAIN_NAT -i $iface -p tcp --dport 80 -j REDIRECT --to-ports $port",
        // HTTPS goes to the local TLS captive server on 8443 (never to a closed port).
        "iptables -t nat -A $CHAIN_NAT -i $iface -p tcp --dport 443 -j REDIRECT --to-ports $httpsRedirectPort"
    )

    private fun baseForwardCommands(iface: String): List<String> = listOf(
        "iptables -A $CHAIN_FWD -m state --state RELATED,ESTABLISHED -j ACCEPT",
        "iptables -A $CHAIN_FWD -p udp --dport 53 -j ACCEPT",
        "iptables -A $CHAIN_FWD -p udp --sport 53 -j ACCEPT",
        "iptables -A $CHAIN_FWD -p tcp --dport 53 -j ACCEPT"
    )

    suspend fun grantAccess(clientIp: String, clientMac: String? = null): List<ShellLogEntry> {
        val cmds = mutableListOf<String>()
        // Remove EVERY stale hard DROP for this IP (original code removed only one -> repeated
        // revoke/grant cycles could leave a lingering DROP that blocked the client forever).
        cmds.add("while iptables -D $CHAIN_FWD -s $clientIp -j DROP 2>/dev/null; do :; done")
        cmds.add("while iptables -D $CHAIN_FWD -d $clientIp -j DROP 2>/dev/null; do :; done")
        cmds.add("iptables -t nat -I $CHAIN_NAT 1 -s $clientIp -j ACCEPT")
        if (!clientMac.isNullOrBlank() && clientMac.contains(":")) {
            cmds.add("iptables -I $CHAIN_FWD 1 -s $clientIp -m mac --mac-source $clientMac -j ACCEPT")
        } else {
            cmds.add("iptables -I $CHAIN_FWD 1 -s $clientIp -j ACCEPT")
        }
        cmds.add("iptables -I $CHAIN_FWD 1 -d $clientIp -j ACCEPT")
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    suspend fun revokeAccess(clientIp: String, clientMac: String? = null): List<ShellLogEntry> {
        val cmds = mutableListOf<String>()
        // Hard DROP at position 1 beats the RELATED,ESTABLISHED bypass (immediate cutoff).
        cmds.add("iptables -I $CHAIN_FWD 1 -d $clientIp -j DROP")
        cmds.add("iptables -I $CHAIN_FWD 1 -s $clientIp -j DROP")
        cmds.add("while iptables -t nat -D $CHAIN_NAT -s $clientIp -j ACCEPT 2>/dev/null; do :; done")
        if (!clientMac.isNullOrBlank() && clientMac.contains(":")) {
            cmds.add("while iptables -D $CHAIN_FWD -s $clientIp -m mac --mac-source $clientMac -j ACCEPT 2>/dev/null; do :; done")
        }
        cmds.add("while iptables -D $CHAIN_FWD -s $clientIp -j ACCEPT 2>/dev/null; do :; done")
        cmds.add("while iptables -D $CHAIN_FWD -d $clientIp -j ACCEPT 2>/dev/null; do :; done")
        cmds.add("conntrack -D -s $clientIp 2>/dev/null || busybox conntrack -D -s $clientIp 2>/dev/null || true")
        cmds.add("conntrack -D -d $clientIp 2>/dev/null || busybox conntrack -D -d $clientIp 2>/dev/null || true")
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    suspend fun blockClient(clientIp: String): List<ShellLogEntry> {
        val cmds = listOf(
            "iptables -C $CHAIN_FWD -s $clientIp -j DROP 2>/dev/null || iptables -I $CHAIN_FWD 1 -s $clientIp -j DROP",
            "iptables -C $CHAIN_FWD -d $clientIp -j DROP 2>/dev/null || iptables -I $CHAIN_FWD 1 -d $clientIp -j DROP"
        ) + killConntrackCommands(clientIp)
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    suspend fun unblockClient(clientIp: String): List<ShellLogEntry> {
        val cmds = listOf(
            "while iptables -D $CHAIN_FWD -s $clientIp -j DROP 2>/dev/null; do :; done",
            "while iptables -D $CHAIN_FWD -d $clientIp -j DROP 2>/dev/null; do :; done"
        )
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    private fun killConntrackCommands(clientIp: String) = listOf(
        "conntrack -D -s $clientIp 2>/dev/null || busybox conntrack -D -s $clientIp 2>/dev/null || true",
        "conntrack -D -d $clientIp 2>/dev/null || busybox conntrack -D -d $clientIp 2>/dev/null || true"
    )

    suspend fun flushRules(): List<ShellLogEntry> {
        val cmds = listOf(
            "while iptables -t nat -D PREROUTING -j $CHAIN_NAT 2>/dev/null; do :; done",
            "while iptables -D FORWARD -j $CHAIN_FWD 2>/dev/null; do :; done",
            "iptables -t nat -F $CHAIN_NAT 2>/dev/null || true",
            "iptables -F $CHAIN_FWD 2>/dev/null || true",
            "iptables -t nat -X $CHAIN_NAT 2>/dev/null || true",
            "iptables -X $CHAIN_FWD 2>/dev/null || true"
        )
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    /** Parse iptables byte counters for active clients: IP -> (bytesDown, bytesUp). */
    suspend fun fetchTrafficCounters(): Map<String, Pair<Long, Long>> {
        val counters = mutableMapOf<String, Pair<Long, Long>>()
        try {
            val res = shellManager.execute("iptables -nvx -L $CHAIN_FWD", requireRoot = true)
            if (res.exitCode == 0 && res.stdout.isNotEmpty()) {
                for (line in res.stdout.split("\n")) {
                    val tokens = line.trim().split("\\s+".toRegex())
                    // pkts bytes target prot opt in out source destination
                    if (tokens.size < 9) continue
                    if (tokens[2] != "ACCEPT") continue
                    val bytes = tokens[1].toLongOrNull() ?: continue
                    val src = tokens[7]
                    val dst = tokens[8]
                    if (src != "0.0.0.0/0" && !src.startsWith("0.")) {
                        val ip = src.split("/")[0]
                        val existing = counters[ip] ?: Pair(0L, 0L)
                        counters[ip] = Pair(existing.first, existing.second + bytes)
                    }
                    if (dst != "0.0.0.0/0" && !dst.startsWith("0.")) {
                        val ip = dst.split("/")[0]
                        val existing = counters[ip] ?: Pair(0L, 0L)
                        counters[ip] = Pair(existing.first + bytes, existing.second)
                    }
                }
            }
        } catch (e: Exception) {
            // Ignore transient shell errors
        }
        return counters
    }
}

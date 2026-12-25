package com.agon.app.root

import com.agon.app.model.ClientRestriction
import com.agon.app.model.PortalConfig
import com.agon.app.model.RestrictionType
import com.agon.app.model.ShellLogEntry

class IptablesController(private val shellManager: RootShellManager) {

    companion object {
        const val CHAIN_NAT = "MT_CAPTIVE_NAT"
        const val CHAIN_FWD = "MT_CAPTIVE_FWD"
        const val HTTPS_PORT = 8443
        const val DNS_FILTER_PORT = 5353
    }

    /** Deterministic rebuild of NAT + FORWARD chains from authoritative state in ONE shell process. */
    suspend fun syncClientRules(
        config: PortalConfig,
        allowedClients: Map<String, String?>,
        blockedIps: Set<String>,
        restrictions: List<ClientRestriction> = emptyList(),
        httpsRedirectPort: Int = HTTPS_PORT
    ): List<ShellLogEntry> {
        val cmds = mutableListOf<String>()
        val iface = config.hotspotInterface.ifBlank { "wlan0" }
        val port = config.serverPort.coerceIn(1, 65535)
        val active = restrictions.filter { it.enabled }

        cmds.addAll(baseSetupCommands())

        // NAT 1: per-client DNS sinkhole redirect (domain/keyword restrictions only)
        val dnsClients = active.filter { it.type == RestrictionType.DOMAIN || it.type == RestrictionType.KEYWORD }
            .map { it.clientKey }.distinct()
        for (ip in dnsClients) {
            if (!isIpv4(ip)) continue
            cmds.add("iptables -t nat -A $CHAIN_NAT -s $ip -p udp --dport 53 -j REDIRECT --to-ports $DNS_FILTER_PORT")
        }

        // NAT 2: authenticated clients bypass HTTP redirection
        for (ip in allowedClients.keys) {
            cmds.add("iptables -t nat -A $CHAIN_NAT -s $ip -j ACCEPT")
        }
        cmds.addAll(baseNatCommands(config, iface, port, httpsRedirectPort))

        // FORWARD 1: hard-blocked clients FIRST (before ESTABLISHED bypass)
        for (ip in blockedIps) {
            cmds.add("iptables -A $CHAIN_FWD -s $ip -j DROP")
            cmds.add("iptables -A $CHAIN_FWD -d $ip -j DROP")
        }

        // FORWARD 2: per-client IP / CIDR / PORT restrictions
        for (r in active) {
            val target = r.target.trim()
            if (target.isEmpty()) continue
            when (r.type) {
                RestrictionType.IP, RestrictionType.CIDR -> {
                    if (!isIpv4OrCidr(target)) continue
                    val src = if (isIpv4(r.clientKey)) "-s ${r.clientKey}" else ""
                    cmds.add("iptables -A $CHAIN_FWD $src -d $target -j DROP".replace("  ", " "))
                }
                RestrictionType.PORT -> {
                    val p = target.toIntOrNull() ?: continue
                    val src = if (isIpv4(r.clientKey)) "-s ${r.clientKey}" else ""
                    if (p in 1..65535) {
                        cmds.add("iptables -A $CHAIN_FWD $src -p tcp --dport $p -j DROP".replace("  ", " "))
                        cmds.add("iptables -A $CHAIN_FWD $src -p udp --dport $p -j DROP".replace("  ", " "))
                    }
                }
                else -> { /* DOMAIN / KEYWORD enforced by DnsFilterServer */ }
            }
        }

        cmds.addAll(baseForwardCommands(iface))

        // FORWARD 3: authenticated clients
        for ((ip, mac) in allowedClients) {
            if (!mac.isNullOrBlank() && mac.contains(":")) {
                cmds.add("iptables -A $CHAIN_FWD -s $ip -m mac --mac-source $mac -j ACCEPT")
            } else {
                cmds.add("iptables -A $CHAIN_FWD -s $ip -j ACCEPT")
            }
            cmds.add("iptables -A $CHAIN_FWD -d $ip -j ACCEPT")
        }

        cmds.add("iptables -A $CHAIN_FWD -i $iface -j DROP")
        if (iface != "ap0") cmds.add("iptables -A $CHAIN_FWD -i ap0 -j DROP")
        if (iface != "rndis0") cmds.add("iptables -A $CHAIN_FWD -i rndis0 -j DROP")

        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    suspend fun initializeCaptivePortal(
        config: PortalConfig,
        allowedClients: Map<String, String?> = emptyMap(),
        blockedIps: Set<String> = emptySet(),
        httpsRedirectPort: Int = HTTPS_PORT,
        restrictions: List<ClientRestriction> = emptyList()
    ): List<ShellLogEntry> = syncClientRules(config, allowedClients, blockedIps, restrictions, httpsRedirectPort)

    private fun baseSetupCommands(): List<String> = listOf(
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
        "iptables -t nat -A $CHAIN_NAT -i $iface -p tcp --dport 80 -j REDIRECT --to-ports $port",
        "iptables -t nat -A $CHAIN_NAT -i $iface -p tcp --dport 443 -j REDIRECT --to-ports $httpsRedirectPort"
    )

    private fun baseForwardCommands(iface: String): List<String> = listOf(
        "iptables -A $CHAIN_FWD -m state --state RELATED,ESTABLISHED -j ACCEPT",
        "iptables -A $CHAIN_FWD -p udp --dport 53 -j ACCEPT",
        "iptables -A $CHAIN_FWD -p udp --sport 53 -j ACCEPT",
        "iptables -A $CHAIN_FWD -p tcp --dport 53 -j ACCEPT"
    )

    private fun isIpv4(value: String): Boolean {
        val parts = value.split(".")
        return parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }
    }

    private fun isIpv4OrCidr(value: String): Boolean {
        if ("/" in value) {
            val parts = value.split("/")
            if (parts.size != 2) return false
            val mask = parts[1].toIntOrNull() ?: return false
            return isIpv4(parts[0]) && mask in 0..32
        }
        return isIpv4(value)
    }

    suspend fun grantAccess(clientIp: String, clientMac: String? = null): List<ShellLogEntry> {
        val cmds = mutableListOf<String>()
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
        cmds.add("iptables -I $CHAIN_FWD 1 -d $clientIp -j DROP")
        cmds.add("iptables -I $CHAIN_FWD 1 -s $clientIp -j DROP")
        cmds.add("while iptables -t nat -D $CHAIN_NAT -s $clientIp -j ACCEPT 2>/dev/null; do :; done")
        if (!clientMac.isNullOrBlank() && clientMac.contains(":")) {
            cmds.add("while iptables -D $CHAIN_FWD -s $clientIp -m mac --mac-source $clientMac -j ACCEPT 2>/dev/null; do :; done")
        }
        cmds.add("while iptables -D $CHAIN_FWD -s $clientIp -j ACCEPT 2>/dev/null; do :; done")
        cmds.add("while iptables -D $CHAIN_FWD -d $clientIp -j ACCEPT 2>/dev/null; do :; done")
        cmds.addAll(killConntrackCommands(clientIp))
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    suspend fun blockClient(clientIp: String): List<ShellLogEntry> {
        val cmds = listOf(
            "iptables -C $CHAIN_FWD -s $clientIp -j DROP 2>/dev/null || iptables -I $CHAIN_FWD 1 -s $clientIp -j DROP",
            "iptables -C $CHAIN_FWD -d $clientIp -j DROP 2>/dev/null || iptables -I $CHAIN_FWD 1 -d $clientIp -j DROP"
        ) + killConntrackCommands(clientIp)
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    suspend fun unblockClient(clientIp: String): List<ShellLogEntry> = shellManager.executeBatch(
        listOf(
            "while iptables -D $CHAIN_FWD -s $clientIp -j DROP 2>/dev/null; do :; done",
            "while iptables -D $CHAIN_FWD -d $clientIp -j DROP 2>/dev/null; do :; done"
        ), requireRoot = true
    )

    private fun killConntrackCommands(clientIp: String) = listOf(
        "conntrack -D -s $clientIp 2>/dev/null || busybox conntrack -D -s $clientIp 2>/dev/null || true",
        "conntrack -D -d $clientIp 2>/dev/null || busybox conntrack -D -d $clientIp 2>/dev/null || true"
    )

    suspend fun flushRules(): List<ShellLogEntry> = shellManager.executeBatch(
        listOf(
            "while iptables -t nat -D PREROUTING -j $CHAIN_NAT 2>/dev/null; do :; done",
            "while iptables -D FORWARD -j $CHAIN_FWD 2>/dev/null; do :; done",
            "iptables -t nat -F $CHAIN_NAT 2>/dev/null || true",
            "iptables -F $CHAIN_FWD 2>/dev/null || true",
            "iptables -t nat -X $CHAIN_NAT 2>/dev/null || true",
            "iptables -X $CHAIN_FWD 2>/dev/null || true"
        ), requireRoot = true
    )

    suspend fun fetchTrafficCounters(): Map<String, Pair<Long, Long>> {
        val counters = mutableMapOf<String, Pair<Long, Long>>()
        try {
            val res = shellManager.execute("iptables -nvx -L $CHAIN_FWD", requireRoot = true)
            if (res.exitCode == 0 && res.stdout.isNotEmpty()) {
                for (line in res.stdout.split("\n")) {
                    val tokens = line.trim().split("\\s+".toRegex())
                    if (tokens.size < 9 || tokens[2] != "ACCEPT") continue
                    val bytes = tokens[1].toLongOrNull() ?: continue
                    val src = tokens[7]
                    val dst = tokens[8]
                    if (src != "0.0.0.0/0" && !src.startsWith("0.")) {
                        val ip = src.split("/")[0]
                        val e = counters[ip] ?: Pair(0L, 0L)
                        counters[ip] = Pair(e.first, e.second + bytes)
                    }
                    if (dst != "0.0.0.0/0" && !dst.startsWith("0.")) {
                        val ip = dst.split("/")[0]
                        val e = counters[ip] ?: Pair(0L, 0L)
                        counters[ip] = Pair(e.first + bytes, e.second)
                    }
                }
            }
        } catch (e: Exception) {}
        return counters
    }
}

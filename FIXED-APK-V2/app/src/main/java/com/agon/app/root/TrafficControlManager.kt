package com.agon.app.root

import com.agon.app.model.ShellLogEntry

class TrafficControlManager(private val shellManager: RootShellManager) {

    companion object {
        private const val DEFAULT_RATE = "100mbit"
    }

    suspend fun setupQdisc(iface: String): List<ShellLogEntry> {
        val cmds = listOf(
            "tc qdisc del dev $iface root 2>/dev/null || true",
            "tc qdisc add dev $iface root handle 1: htb default 30",
            "tc class add dev $iface parent 1: classid 1:30 htb rate $DEFAULT_RATE ceil $DEFAULT_RATE"
        )
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    /** Deterministic class id from the last IPv4 octet so restarts never collide. */
    private fun classIdForIp(clientIp: String): Int {
        val last = clientIp.split(".").lastOrNull()?.toIntOrNull() ?: 0
        return 100 + (last and 0xFF)
    }

    private fun filterSpec(clientIp: String) =
        "tc filter del dev %s protocol ip parent 1: prio 1 u32 match ip dst $clientIp/32"

    suspend fun applyBandwidthLimit(
        iface: String,
        clientIp: String,
        downloadKbps: Int,
        uploadKbps: Int
    ): List<ShellLogEntry> {
        if (downloadKbps <= 0 && uploadKbps <= 0) return emptyList()

        val classId = classIdForIp(clientIp)
        val downRate = if (downloadKbps > 0) "${downloadKbps}kbit" else DEFAULT_RATE
        val cmds = mutableListOf<String>()
        // Delete only THIS client's filter/class (the old code deleted all prio-1 filters,
        // cutting bandwidth shaping for every other connected client).
        cmds.add(filterSpec(clientIp).format(iface) + " 2>/dev/null || true")
        cmds.add("tc qdisc del dev $iface parent 1:$classId handle $classId: 2>/dev/null || true")
        cmds.add("tc class del dev $iface parent 1: classid 1:$classId 2>/dev/null || true")
        cmds.add("tc class add dev $iface parent 1: classid 1:$classId htb rate $downRate ceil $downRate burst 15k")
        cmds.add("tc qdisc add dev $iface parent 1:$classId handle $classId: sfq perturb 10")
        cmds.add("tc filter add dev $iface protocol ip parent 1: prio 1 u32 match ip dst $clientIp/32 flowid 1:$classId")

        // Upload shaping requires an ingress qdisc + IFB device; attempt best-effort if tc supports it.
        if (uploadKbps > 0) {
            val upRate = "${uploadKbps}kbit"
            cmds.add("ip link add ifb0 type ifb 2>/dev/null || true")
            cmds.add("ip link set ifb0 up 2>/dev/null || true")
            cmds.add("tc qdisc del dev $iface ingress 2>/dev/null || true")
            cmds.add("tc qdisc add dev $iface ingress")
            cmds.add("tc filter add dev $iface parent ffff: protocol ip prio 1 u32 match ip src $clientIp/32 flowid 1:1 action mirred egress redirect dev ifb0 2>/dev/null || true")
            cmds.add("tc qdisc del dev ifb0 root 2>/dev/null || true")
            cmds.add("tc qdisc add dev ifb0 root handle 2: htb default 30")
            cmds.add("tc class add dev ifb0 parent 2: classid 2:$classId htb rate $upRate ceil $upRate burst 15k")
            cmds.add("tc filter add dev ifb0 protocol ip parent 2: prio 1 u32 match ip src $clientIp/32 flowid 2:$classId 2>/dev/null || true")
        }
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    suspend fun removeBandwidthLimit(iface: String, clientIp: String): List<ShellLogEntry> {
        val classId = classIdForIp(clientIp)
        val cmds = listOf(
            filterSpec(clientIp).format(iface) + " 2>/dev/null || true",
            "tc qdisc del dev $iface parent 1:$classId handle $classId: 2>/dev/null || true",
            "tc class del dev $iface parent 1: classid 1:$classId 2>/dev/null || true",
            "tc filter del dev ifb0 protocol ip parent 2: prio 1 u32 match ip src $clientIp/32 2>/dev/null || true",
            "tc class del dev ifb0 parent 2: classid 2:$classId 2>/dev/null || true",
            "tc filter del dev $iface parent ffff: protocol ip prio 1 u32 match ip src $clientIp/32 2>/dev/null || true"
        )
        return shellManager.executeBatch(cmds, requireRoot = true)
    }

    suspend fun clearTc(iface: String): List<ShellLogEntry> {
        val cmds = listOf(
            "tc qdisc del dev $iface root 2>/dev/null || true",
            "tc qdisc del dev $iface ingress 2>/dev/null || true",
            "tc qdisc del dev ifb0 root 2>/dev/null || true",
            "ip link del ifb0 2>/dev/null || true"
        )
        return shellManager.executeBatch(cmds, requireRoot = true)
    }
}

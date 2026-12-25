package com.agon.app.root

import android.content.Context
import com.agon.app.model.ClientSession
import com.agon.app.model.ClientStatus
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherStatus

/**
 * Resolves friendly device names (DHCP leases + MAC vendor OUI) and derives a single
 * authoritative status per client. All lookups are local & cached (no network, no wakelocks).
 */
class ClientIdentityResolver(private val context: Context) {

    private val leaseCache = mutableMapOf<String, Pair<String, Long>>() // mac -> (hostname, timestamp)
    private val leaseFiles = listOf(
        "/data/misc/dhcp/dnsmasq.leases",
        "/data/vendor/dhcp/dnsmasq.leases",
        "/data/local/tmp/dnsmasq.leases",
        "/data/misc/dhcp/dhcpcd.leases",
        "/var/lib/misc/dnsmasq.leases"
    )

    fun refreshLeases(): Map<String, String> {
        val now = System.currentTimeMillis()
        if (leaseCache.values.any { now - it.second < 45_000 } && leaseCache.isNotEmpty()) {
            return leaseCache.mapValues { it.value.first }
        }
        leaseCache.clear()
        for (path in leaseFiles) {
            try {
                val file = java.io.File(path)
                if (file.canRead()) {
                    file.forEachLine { line ->
                        val t = line.trim().split("\\s+".toRegex())
                        // expiry mac ip hostname clientid
                        if (t.size >= 4 && t[1].contains(":") && t[3] != "*" && t[3].isNotBlank()) {
                            leaseCache[t[1].uppercase()] = t[3] to now
                        }
                    }
                }
            } catch (e: Exception) { /* unreadable on non-root devices */ }
        }
        // Fallback: DHCP lease files under /data/misc/dhcp/*
        try {
            java.io.File("/data/misc/dhcp").listFiles()?.forEach { f ->
                if (f.canRead() && f.isFile) {
                    f.forEachLine { line ->
                        val t = line.trim().split("\\s+".toRegex())
                        if (t.size >= 4 && t[1].contains(":") && t[3] != "*" && t[3].isNotBlank()) {
                            leaseCache.putIfAbsent(t[1].uppercase(), t[3] to now)
                        }
                    }
                }
            }
        } catch (e: Exception) {}
        return leaseCache.mapValues { it.value.first }
    }

    fun hostnameFor(mac: String?): String? {
        if (mac.isNullOrBlank()) return null
        return refreshLeases()[mac.uppercase()]
    }

    fun vendorFor(mac: String?): String {
        val prefix = mac.orEmpty().uppercase().replace("-", ":").take(8)
        return OUI[prefix] ?: OUI[prefix.take(5)] ?: ""
    }

    fun enrich(session: ClientSession): ClientSession {
        val mac = session.macAddress.takeIf { it.contains(":") }
        val host = session.hostname.takeIf { it.isNotBlank() && it != "Device-${session.ipAddress}" }
            ?: hostnameFor(mac)
        val vendor = session.vendor.ifBlank { vendorFor(mac) }
        return session.copy(hostname = host.orEmpty(), vendor = vendor)
    }

    companion object {
        private val OUI = mapOf(
            "00:03:93" to "Apple", "00:1B:63" to "Apple", "00:26:BB" to "Apple",
            "3C:22:FB" to "Apple", "A4:83:E7" to "Apple", "F0:18:98" to "Apple",
            "D8:BB:2C" to "Apple", "BC:52:B7" to "Apple", "70:EE:50" to "Apple",
            "00:07:32" to "Samsung", "00:15:99" to "Samsung", "00:1C:43" to "Samsung",
            "44:80:EB" to "Samsung", "E4:40:F4" to "Samsung", "F8:DB:7F" to "Samsung",
            "00:E0:4C" to "Realtek", "52:54:00" to "QEMU/Virtual", "00:1A:11" to "Google",
            "3C:5A:B4" to "Google", "F4:F5:D8" to "Google", "D4:38:CC" to "Google",
            "00:1E:10" to "Huawei", "00:E0:FC" to "Huawei", "48:46:FB" to "Huawei",
            "78:11:DC" to "Xiaomi", "34:CE:00" to "Xiaomi", "64:09:80" to "Xiaomi",
            "A0:1D:48" to "Xiaomi", "50:EC:79" to "Xiaomi", "C8:3A:35" to "Xiaomi",
            "00:1B:44" to "Cisco", "00:1D:7E" to "Cisco", "00:25:9E" to "Cisco",
            "00:14:BF" to "TP-Link", "50:C7:BF" to "TP-Link", "98:DA:C4" to "TP-Link",
            "00:1A:2B" to "ASUS", "10:C3:7B" to "ASUS", "54:A0:50" to "ASUS",
            "00:1D:E0" to "Intel", "00:13:02" to "Intel", "3C:F8:62" to "Intel",
            "00:1A:3F" to "Motorola", "00:04:BD" to "Motorola", "34:FC:91" to "Motorola",
            "00:18:82" to "LG", "10:6E:4F" to "LG", "80:58:F0" to "LG",
            "00:26:5E" to "Sony", "AC:CF:5C" to "Sony", "D0:37:45" to "Sony",
            "00:1C:C4" to "OnePlus", "A0:86:C6" to "OnePlus", "38:2C:4A" to "OnePlus",
            "00:1B:21" to "Oppo", "A4:15:66" to "Oppo", "50:95:CD" to "Oppo",
            "00:08:22" to "Vivo", "CC:55:AD" to "Vivo", "8C:1F:64" to "Vivo",
            "00:1E:C0" to "Dell", "00:24:E8" to "Dell", "B8:CA:3A" to "Dell",
            "00:1D:72" to "HP", "3C:D9:2B" to "HP", "70:8B:CD" to "HP",
            "00:16:3E" to "Xen/Virtual", "DC:A6:32" to "Raspberry Pi", "B8:27:EB" to "Raspberry Pi",
            "24:0A:C4" to "Espressif", "30:AE:A4" to "Espressif", "A4:CF:12" to "Amazon",
            "00:1C:B3" to "Amazon", "50:DC:E7" to "Amazon", "00:1A:8D" to "Lenovo",
            "00:23:54" to "HTC", "AC:22:0B" to "Arris", "00:1D:AA" to "Netgear"
        )
    }
}

fun computeClientStatus(
    session: ClientSession,
    voucher: Voucher?,
    blocked: Boolean,
    now: Long = System.currentTimeMillis(),
    offlineAfterMs: Long = 90_000L
): ClientStatus = when {
    blocked -> ClientStatus.BLOCKED
    session.isAuthenticated && (voucher == null || voucher.status == VoucherStatus.REVOKED || voucher.isExpired) -> ClientStatus.EXPIRED
    session.isAuthenticated && voucher?.status == VoucherStatus.PAUSED -> ClientStatus.PAUSED
    session.isAuthenticated -> ClientStatus.ONLINE
    now - session.lastSeenTime > offlineAfterMs -> ClientStatus.OFFLINE
    else -> ClientStatus.UNAUTHORIZED
}

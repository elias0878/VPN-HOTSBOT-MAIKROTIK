package com.agon.app.model

data class ClientSession(
    val ipAddress: String,
    val macAddress: String = "",
    val hostname: String = "",
    val vendor: String = "",
    val voucherCode: String? = null,
    val profileName: String? = null,
    val isAuthenticated: Boolean = false,
    val sessionStartTime: Long = 0L,
    val lastSeenTime: Long = System.currentTimeMillis(),
    val bytesDown: Long = 0L,
    val bytesUp: Long = 0L,
    val currentRateDownKbps: Double = 0.0,
    val currentRateUpKbps: Double = 0.0,
    val speedLimitDownKbps: Int = 0,
    val speedLimitUpKbps: Int = 0,
    val isThrottled: Boolean = false
) {
    val totalBytes: Long get() = bytesDown + bytesUp

    /** Human-friendly device name: DHCP hostname > vendor + MAC suffix > IP. */
    val displayName: String
        get() = when {
            hostname.isNotBlank() && hostname != "Device-$ipAddress" -> hostname
            vendor.isNotBlank() && macAddress.length >= 8 -> "$vendor · ${macAddress.takeLast(5)}"
            macAddress.isNotBlank() -> "جهاز · ${macAddress.takeLast(8)}"
            else -> "جهاز $ipAddress"
        }
}

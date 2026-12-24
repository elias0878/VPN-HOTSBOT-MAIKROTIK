package com.agon.app.model

import kotlinx.serialization.Serializable

@Serializable
data class ClientSession(
    val ipAddress: String,
    val macAddress: String,
    val hostname: String = "Unknown Device",
    val voucherCode: String? = null,
    val profileName: String? = null,
    val isAuthenticated: Boolean = false,
    val sessionStartTime: Long = System.currentTimeMillis(),
    val lastSeenTime: Long = System.currentTimeMillis(),
    val bytesDown: Long = 0L,
    val bytesUp: Long = 0L,
    val currentRateDownKbps: Double = 0.0,
    val currentRateUpKbps: Double = 0.0,
    val speedLimitDownKbps: Int = 0,
    val speedLimitUpKbps: Int = 0,
    val isThrottled: Boolean = false,
    val isBypassed: Boolean = false // MAC whitelisted
) {
    val totalBytes: Long
        get() = bytesDown + bytesUp
}

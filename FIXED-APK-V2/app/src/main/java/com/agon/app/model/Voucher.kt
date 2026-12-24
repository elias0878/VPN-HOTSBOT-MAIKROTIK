package com.agon.app.model

import kotlinx.serialization.Serializable

enum class VoucherStatus {
    UNUSED,     // Generated, not yet used
    ACTIVE,     // Currently authenticated and online
    EXPIRED,    // Time or data quota exhausted
    REVOKED,    // Manually disconnected or blocked
    PAUSED      // Temporarily logged off with time remaining
}

@Serializable
data class Voucher(
    val id: Long = 0,
    val code: String,
    val profileName: String = "Default Plan",
    val timeLimitMinutes: Int = 60,         // 0 = unlimited
    val dataLimitMb: Long = 1024,           // 0 = unlimited (in Megabytes)
    val downloadSpeedKbps: Int = 2048,      // 0 = unlimited (e.g. 2048 = 2 Mbps)
    val uploadSpeedKbps: Int = 1024,        // 0 = unlimited (e.g. 1024 = 1 Mbps)
    val simultaneousDevices: Int = 1,
    val status: VoucherStatus = VoucherStatus.UNUSED,
    val createdTimestamp: Long = System.currentTimeMillis(),
    val activatedTimestamp: Long? = null,
    val expiryTimestamp: Long? = null,
    val usedBytesDown: Long = 0L,
    val usedBytesUp: Long = 0L,
    val usedTimeSeconds: Long = 0L,
    val boundIp: String? = null,
    val boundMac: String? = null,
    val customerNotes: String = ""
) {
    val totalUsedBytes: Long
        get() = usedBytesDown + usedBytesUp

    val remainingTimeSeconds: Long?
        get() {
            if (timeLimitMinutes <= 0) return null
            val totalSeconds = timeLimitMinutes * 60L
            val rem = totalSeconds - usedTimeSeconds
            return if (rem > 0) rem else 0L
        }

    val remainingDataMb: Long?
        get() {
            if (dataLimitMb <= 0) return null
            val usedMb = totalUsedBytes / (1024 * 1024)
            val rem = dataLimitMb - usedMb
            return if (rem > 0) rem else 0L
        }

    val isExpired: Boolean
        get() {
            if (status == VoucherStatus.EXPIRED || status == VoucherStatus.REVOKED) return true
            if (timeLimitMinutes > 0 && usedTimeSeconds >= timeLimitMinutes * 60L) return true
            if (dataLimitMb > 0 && (totalUsedBytes / (1024 * 1024)) >= dataLimitMb) return true
            if (expiryTimestamp != null && System.currentTimeMillis() >= expiryTimestamp) return true
            return false
        }
}

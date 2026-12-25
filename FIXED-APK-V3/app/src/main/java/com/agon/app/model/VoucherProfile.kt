package com.agon.app.model

import kotlinx.serialization.Serializable

@Serializable
data class VoucherProfile(
    val id: String,
    val name: String,
    val timeLimitMinutes: Int,       // 0 for unlimited
    val dataLimitMb: Long,           // 0 for unlimited
    val downloadSpeedKbps: Int,      // Rate limit
    val uploadSpeedKbps: Int,
    val priceDisplay: String = "Free",
    val description: String = "",
    val badgeColorHex: String = "#00A3E0"
) {
    companion object {
        val DEFAULT_PROFILES = listOf(
            VoucherProfile(
                id = "prof_1hr",
                name = "1 Hour Fast",
                timeLimitMinutes = 60,
                dataLimitMb = 500,
                downloadSpeedKbps = 2048,
                uploadSpeedKbps = 1024,
                priceDisplay = "$1.00",
                description = "Standard browsing for 1 hour with 2 Mbps speed",
                badgeColorHex = "#38BDF8"
            ),
            VoucherProfile(
                id = "prof_3hr",
                name = "3 Hours Stream",
                timeLimitMinutes = 180,
                dataLimitMb = 1500,
                downloadSpeedKbps = 5120,
                uploadSpeedKbps = 2048,
                priceDisplay = "$2.50",
                description = "High speed streaming for 3 hours up to 5 Mbps",
                badgeColorHex = "#10B981"
            ),
            VoucherProfile(
                id = "prof_1day",
                name = "24H Unlimited",
                timeLimitMinutes = 1440,
                dataLimitMb = 5120,
                downloadSpeedKbps = 10240,
                uploadSpeedKbps = 5120,
                priceDisplay = "$5.00",
                description = "Full day access with 5 GB allowance and 10 Mbps speed",
                badgeColorHex = "#F59E0B"
            ),
            VoucherProfile(
                id = "prof_vip",
                name = "VIP Uncapped",
                timeLimitMinutes = 0,
                dataLimitMb = 0,
                downloadSpeedKbps = 25600,
                uploadSpeedKbps = 10240,
                priceDisplay = "$15.00",
                description = "Unlimited time and data with 25 Mbps bandwidth",
                badgeColorHex = "#8B5CF6"
            ),
            VoucherProfile(
                id = "prof_trial",
                name = "15 Min Free Trial",
                timeLimitMinutes = 15,
                dataLimitMb = 100,
                downloadSpeedKbps = 1024,
                uploadSpeedKbps = 512,
                priceDisplay = "Free",
                description = "Quick 15 minute test connection",
                badgeColorHex = "#64748B"
            )
        )
    }
}

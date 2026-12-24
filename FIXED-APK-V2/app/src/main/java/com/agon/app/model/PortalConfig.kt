package com.agon.app.model

import kotlinx.serialization.Serializable

@Serializable
data class NetworkInterfaceInfo(
    val name: String,
    val displayName: String,
    val ipAddress: String,
    val subnetMask: String = "255.255.255.0",
    val isUp: Boolean = true,
    val isHotspotCandidate: Boolean = false
)

@Serializable
data class PortalConfig(
    val portalTitle: String = "MikroTik HotSpot Gateway",
    val companyName: String = "MikroTik RouterOS",
    val welcomeMessage: String = "Welcome to our High-Speed Wireless Network. Please enter your voucher code to activate internet access.",
    val supportContact: String = "Support Desk: +1 (800) 555-WIFI",
    val serverPort: Int = 8080,
    val gatewayIp: String = "192.168.43.1",
    val hotspotInterface: String = "wlan0",
    val upstreamInterface: String = "rmnet_data0",
    val enableDnsmasqSpoofing: Boolean = true,
    val enableTcThrottling: Boolean = true,
    val enableAutoDropUnauth: Boolean = true,
    val sessionCheckIntervalSeconds: Int = 5,
    val simulateTrafficInDemo: Boolean = false
)

@Serializable
data class AdminCredentials(
    val username: String = "admin",
    val password: String = "admin123"
)

@Serializable
data class ShellLogEntry(
    val id: Long = System.nanoTime(),
    val timestamp: Long = System.currentTimeMillis(),
    val command: String,
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val isRoot: Boolean = true
)

@Serializable
data class SystemStats(
    val activeClientsCount: Int = 0,
    val unauthClientsCount: Int = 0,
    val totalVouchersCount: Int = 0,
    val activeVouchersCount: Int = 0,
    val expiredVouchersCount: Int = 0,
    val currentThroughputDownKbps: Double = 0.0,
    val currentThroughputUpKbps: Double = 0.0,
    val totalBytesServed: Long = 0L,
    val isPortalRunning: Boolean = false,
    val isRootAvailable: Boolean = false,
    val serverUrl: String = "http://192.168.43.1:8080"
)

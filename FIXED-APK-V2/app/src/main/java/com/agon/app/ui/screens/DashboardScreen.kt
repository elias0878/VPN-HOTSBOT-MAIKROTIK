package com.agon.app.ui.screens
import com.agon.app.ui.icons.AppIcons

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agon.app.model.VoucherProfile
import com.agon.app.model.VoucherStatus
import com.agon.app.ui.components.BatchGeneratorDialog
import com.agon.app.ui.components.CustomVoucherCreatorDialog
import com.agon.app.ui.components.SpeedometerGauge
import com.agon.app.ui.theme.MikroTikAmber
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.MikroTikGreen
import com.agon.app.ui.theme.MikroTikRed
import com.agon.app.ui.theme.RouterOsNavyCard
import com.agon.app.ui.theme.RouterOsNavyDark
import com.agon.app.ui.theme.RouterOsNavySurface
import com.agon.app.viewmodel.MainViewModel

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onNavigateToTab: (Int) -> Unit
) {
    val context = LocalContext.current
    val stats by viewModel.systemStats.collectAsState()
    val isRunning by viewModel.isPortalRunning.collectAsState()
    val isRoot by viewModel.isRootAvailable.collectAsState()
    val isHotspotActive by viewModel.isHotspotActive.collectAsState()
    val activeSessions by viewModel.activeSessions.collectAsState()
    val config by viewModel.portalConfig.collectAsState()
    val profiles by viewModel.profiles.collectAsState()

    var showBatchDialog by remember { mutableStateOf(false) }
    var showCustomVoucherDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp)
    ) {
        if (!isRoot) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MikroTikAmber.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AppIcons.Warning, null, tint = MikroTikAmber, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Root not detected: login page is served, but iptables traffic control, blocking and speed limits require root (su).",
                            fontSize = 12.sp,
                            color = Color(0xFFFDE68A)
                        )
                    }
                }
            }
        }

        // Hotspot & Portal Master Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isRunning) Color(0xFF064E3B) else RouterOsNavyCard
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isRunning) MikroTikGreen else Color(0xFF334155)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.WifiTethering,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isRunning) "GATEWAY RUNNING" else "GATEWAY STOPPED",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    letterSpacing = 0.5.sp,
                                    color = if (isRunning) Color(0xFFA7F3D0) else Color.White
                                )
                                Text(
                                    text = "${config.gatewayIp}:${config.serverPort}",
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.togglePortal(context) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRunning) MikroTikRed else MikroTikGreen
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.PowerSettingsNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isRunning) "STOP" else "START")
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // System Hotspot & Root Status Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F172A).copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isHotspotActive) AppIcons.WifiTethering else AppIcons.Wifi,
                                contentDescription = null,
                                tint = if (isHotspotActive) MikroTikGreen else MikroTikAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHotspotActive) "Hotspot: Active (${config.hotspotInterface})" else "Hotspot: Off / Standby",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isHotspotActive) Color(0xFFD1FAE5) else Color(0xFFFEF3C7)
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.openHotspotSettings(context) },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(AppIcons.Settings, null, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Device AP Settings", fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        // Realtime Throughput Gauge
        item {
            SpeedometerGauge(
                downloadKbps = stats.currentThroughputDownKbps,
                uploadKbps = stats.currentThroughputUpKbps
            )
        }

        // Quick Stats Metrics Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "ONLINE CLIENTS",
                    value = "${stats.activeClientsCount}",
                    icon = AppIcons.Devices,
                    accentColor = MikroTikGreen,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateToTab(2) }
                )
                StatCard(
                    title = "TOTAL VOUCHERS",
                    value = "${stats.totalVouchersCount}",
                    icon = AppIcons.ConfirmationNumber,
                    accentColor = MikroTikCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateToTab(1) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "ACTIVE VOUCHERS",
                    value = "${stats.activeVouchersCount}",
                    icon = AppIcons.VpnKey,
                    accentColor = MikroTikAmber,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateToTab(1) }
                )
                val mbServed = stats.totalBytesServed / (1024 * 1024)
                StatCard(
                    title = "DATA SERVED",
                    value = if (mbServed > 1024) "${mbServed / 1024} GB" else "$mbServed MB",
                    icon = AppIcons.Speed,
                    accentColor = Color(0xFF8B5CF6),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateToTab(0) }
                )
            }
        }

        // Quick Action Controls
        item {
            Text(
                text = "PORTAL QUICK CONTROLS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Button(
                        onClick = { showCustomVoucherDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MikroTikCyan),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(AppIcons.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Create Custom Voucher")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { showBatchDialog = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(AppIcons.ConfirmationNumber, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Batch Generate")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { viewModel.simulateNewConnectedClient() },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(AppIcons.Wifi, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Simulate Client")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { onNavigateToTab(4) }, // Portal Preview
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(AppIcons.OpenInBrowser, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Portal Web Preview")
                    }
                }
            }
        }

        // Live Connected Clients Quick List
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE ACTIVE CLIENTS (${activeSessions.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Bold
                )
                if (activeSessions.isNotEmpty()) {
                    Text(
                        text = "View All",
                        fontSize = 12.sp,
                        color = MikroTikCyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(4.dp)
                    )
                }
            }
        }

        if (activeSessions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = RouterOsNavyCard)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = AppIcons.WifiTethering,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No Connected Clients",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Connect a client or tap 'Simulate Client' to test instant authorization & auto-kick",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(activeSessions.values.toList()) { session ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = RouterOsNavyCard)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (session.isAuthenticated) MikroTikGreen else MikroTikAmber)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = session.ipAddress,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color.White
                                )
                                Text(
                                    text = "Voucher: ${session.voucherCode ?: "Unauth"} | ${session.macAddress}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.kickClient(session.ipAddress) },
                            colors = ButtonDefaults.buttonColors(containerColor = MikroTikRed.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Kick & Lock", color = MikroTikRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showCustomVoucherDialog) {
        CustomVoucherCreatorDialog(
            onDismiss = { showCustomVoucherDialog = false },
            onCreate = { voucher ->
                viewModel.createCustomVoucher(voucher)
            }
        )
    }

    if (showBatchDialog) {
        BatchGeneratorDialog(
            profiles = profiles,
            onDismiss = { showBatchDialog = false },
            onGenerate = { count, profile, prefix, length, notes ->
                viewModel.generateBatchVouchers(count, profile, prefix, length, notes)
            }
        )
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = RouterOsNavyCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
        }
    }
}

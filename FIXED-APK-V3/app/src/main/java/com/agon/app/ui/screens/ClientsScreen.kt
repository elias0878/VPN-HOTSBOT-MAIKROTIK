package com.agon.app.ui.screens
import com.agon.app.ui.icons.AppIcons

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agon.app.model.ClientSession
import com.agon.app.model.ClientStatus
import com.agon.app.root.computeClientStatus
import com.agon.app.ui.components.ManualAuthorizeDialog
import com.agon.app.ui.theme.MikroTikAmber
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.MikroTikGreen
import com.agon.app.ui.theme.MikroTikRed
import com.agon.app.ui.theme.RouterOsNavyCard
import com.agon.app.ui.theme.RouterOsNavyDark
import com.agon.app.viewmodel.MainViewModel
import java.text.DecimalFormat

@Composable
fun ClientsScreen(viewModel: MainViewModel) {
    val activeSessions by viewModel.activeSessions.collectAsState()
    val profiles by viewModel.profiles.collectAsState()
    val blockedClients by viewModel.blockedClients.collectAsState()
    val blockedRecords by viewModel.blockedRecords.collectAsState()
    val vouchers by viewModel.vouchers.collectAsState()
    var showManualDialog by remember { mutableStateOf(false) }

    val df = DecimalFormat("#.##")

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.refreshClients() },
                containerColor = MikroTikGreen,
                contentColor = Color.White
            ) {
                Icon(AppIcons.Refresh, contentDescription = "Refresh Connected Clients")
            }
        },
        containerColor = RouterOsNavyDark
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Top Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CONNECTED CLIENTS",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                        color = Color.White
                    )
                    Text(
                        text = "${activeSessions.size} Active Hotspot Sessions",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = { showManualDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MikroTikCyan),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(AppIcons.Security, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Whitelist / Bypass", fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (activeSessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = AppIcons.Devices,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Connected Clients Detected",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap the green button to scan ARP for connected devices",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 90.dp)
                ) {
                    items(activeSessions.values.toList(), key = { it.ipAddress }) { session ->
                        val status = computeClientStatus(
                            session = session,
                            voucher = session.voucherCode?.let { code -> vouchers.firstOrNull { it.code == code } },
                            blocked = blockedClients.contains(session.ipAddress) || blockedRecords.any { it.ip == session.ipAddress }
                        )
                        ClientSessionCard(
                            session = session,
                            status = status,
                            blockedReason = blockedRecords.firstOrNull { it.ip == session.ipAddress }?.reason.orEmpty(),
                            isBlocked = blockedClients.contains(session.ipAddress),
                            onKick = { viewModel.kickClient(session.ipAddress) },
                            onBlock = { viewModel.blockClient(session.ipAddress) },
                            onUnblock = { viewModel.unblockClient(session.ipAddress) },
                            onExtend = {
                                if (session.voucherCode != null) {
                                    viewModel.extendVoucher(session.voucherCode, 30)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        ManualAuthorizeDialog(
            profiles = profiles,
            onDismiss = { showManualDialog = false },
            onAuthorize = { ip, mac, profile ->
                viewModel.manuallyAuthorizeClient(ip, mac, profile)
            }
        )
    }
}

@Composable
fun ClientSessionCard(
    session: ClientSession,
    status: ClientStatus = ClientStatus.UNAUTHORIZED,
    blockedReason: String = "",
    isBlocked: Boolean = false,
    onKick: () -> Unit,
    onBlock: () -> Unit = {},
    onUnblock: () -> Unit = {},
    onExtend: () -> Unit
) {
    val df = DecimalFormat("#.#")
    val totalMb = session.totalBytes / (1024 * 1024)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = RouterOsNavyCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Title Row
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = session.displayName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White
                    )
                }

                Box(
                    modifier = Modifier
                        .background(
                            if (session.isAuthenticated) MikroTikGreen.copy(alpha = 0.15f) else MikroTikAmber.copy(alpha = 0.15f),
                            RoundedCornerShape(6.dp)
                        )
                        .border(
                            1.dp,
                            if (session.isAuthenticated) MikroTikGreen.copy(alpha = 0.5f) else MikroTikAmber.copy(alpha = 0.5f),
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = status.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (status) {
                            ClientStatus.ONLINE -> MikroTikGreen
                            ClientStatus.BLOCKED, ClientStatus.EXPIRED -> MikroTikRed
                            else -> MikroTikAmber
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Sub details: MAC & Voucher Code
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${session.ipAddress} · ${session.vendor.ifBlank { "Unknown" }}",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Voucher: ${session.voucherCode ?: "None"}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MikroTikCyan
                )
            }

            if (blockedReason.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = "Blocked: $blockedReason", fontSize = 11.sp, color = MikroTikRed)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Realtime speeds & limits
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A), RoundedCornerShape(8.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.ArrowDownward, null, tint = MikroTikCyan, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${df.format(session.currentRateDownKbps)} Kbps",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = if (session.speedLimitDownKbps > 0) "Limit: ${session.speedLimitDownKbps / 1024}M" else "Uncapped",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.ArrowUpward, null, tint = MikroTikGreen, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${df.format(session.currentRateUpKbps)} Kbps",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = if (session.speedLimitUpKbps > 0) "Limit: ${session.speedLimitUpKbps / 1024}M" else "Uncapped",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$totalMb MB",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Total Usage",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (session.voucherCode != null) {
                    OutlinedButton(
                        onClick = onExtend,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("+30m", fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                if (isBlocked) {
                    OutlinedButton(onClick = onUnblock, shape = RoundedCornerShape(8.dp)) {
                        Text("Unblock", fontSize = 12.sp)
                    }
                } else {
                    OutlinedButton(onClick = onBlock, shape = RoundedCornerShape(8.dp)) {
                        Text("Block", color = MikroTikRed, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onKick,
                        colors = ButtonDefaults.buttonColors(containerColor = MikroTikRed.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Disconnect", color = MikroTikRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

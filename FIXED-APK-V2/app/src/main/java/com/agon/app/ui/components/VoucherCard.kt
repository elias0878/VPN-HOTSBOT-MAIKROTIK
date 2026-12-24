package com.agon.app.ui.components
import com.agon.app.ui.icons.AppIcons

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherStatus
import com.agon.app.ui.theme.MikroTikAmber
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.MikroTikGreen
import com.agon.app.ui.theme.MikroTikRed
import com.agon.app.ui.theme.RouterOsNavyCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VoucherCard(
    voucher: Voucher,
    onRevoke: () -> Unit,
    onDelete: () -> Unit,
    onExtend: (Int) -> Unit,
    onExtendData: (Long) -> Unit = {},
    onEdit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showMenu by remember { mutableStateOf(false) }

    val statusColor = when (voucher.status) {
        VoucherStatus.UNUSED -> MikroTikCyan
        VoucherStatus.ACTIVE -> MikroTikGreen
        VoucherStatus.EXPIRED -> Color(0xFF64748B)
        VoucherStatus.REVOKED -> MikroTikRed
        VoucherStatus.PAUSED -> MikroTikAmber
    }

    val usedMb = voucher.totalUsedBytes / (1024 * 1024)
    val progressFraction = if (voucher.dataLimitMb > 0) {
        (usedMb.toFloat() / voucher.dataLimitMb.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val dateFormat = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = RouterOsNavyCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Top Row: Profile Badge + Status + Menu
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
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = voucher.profileName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = voucher.status.name,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = statusColor
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.MoreVert,
                            contentDescription = "Options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Copy Voucher Code") },
                            leadingIcon = { Icon(AppIcons.ContentCopy, null) },
                            onClick = {
                                clipboardManager.setText(AnnotatedString(voucher.code))
                                Toast.makeText(context, "Copied ${voucher.code}", Toast.LENGTH_SHORT).show()
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Edit Voucher Settings") },
                            leadingIcon = { Icon(AppIcons.Edit, null, tint = MikroTikCyan) },
                            onClick = {
                                onEdit()
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Extend +30 Mins") },
                            leadingIcon = { Icon(AppIcons.AccessTime, null) },
                            onClick = {
                                onExtend(30)
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Extend +1 Hour") },
                            leadingIcon = { Icon(AppIcons.AccessTime, null) },
                            onClick = {
                                onExtend(60)
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Add +500 MB Data") },
                            leadingIcon = { Icon(AppIcons.DataUsage, null) },
                            onClick = {
                                onExtendData(500L)
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Add +1 GB Data") },
                            leadingIcon = { Icon(AppIcons.DataUsage, null) },
                            onClick = {
                                onExtendData(1024L)
                                showMenu = false
                            }
                        )
                        if (voucher.status == VoucherStatus.ACTIVE) {
                            DropdownMenuItem(
                                text = { Text("Revoke Access", color = MikroTikRed) },
                                leadingIcon = { Icon(AppIcons.Wifi, null, tint = MikroTikRed) },
                                onClick = {
                                    onRevoke()
                                    showMenu = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Delete Voucher", color = MikroTikRed) },
                            leadingIcon = { Icon(AppIcons.Delete, null, tint = MikroTikRed) },
                            onClick = {
                                onDelete()
                                showMenu = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Code Display Box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.QrCode2,
                        contentDescription = "Code",
                        tint = MikroTikCyan,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = voucher.code,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.5.sp,
                        color = Color.White
                    )
                }

                IconButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(voucher.code))
                        Toast.makeText(context, "Copied ${voucher.code}", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.ContentCopy,
                        contentDescription = "Copy",
                        tint = MikroTikCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Specs grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Time limit
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.AccessTime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (voucher.timeLimitMinutes > 0) "${voucher.timeLimitMinutes}m" else "Unlimited",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Data limit
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.DataUsage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (voucher.dataLimitMb > 0) "${voucher.dataLimitMb}MB" else "Unlimited",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Speed limit
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (voucher.downloadSpeedKbps > 0) "${voucher.downloadSpeedKbps / 1024}Mbps" else "Max",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Quota progress if active or used
            if (voucher.dataLimitMb > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = if (progressFraction > 0.85f) MikroTikRed else MikroTikCyan,
                    trackColor = Color(0xFF0F172A),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Used: $usedMb MB",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Limit: ${voucher.dataLimitMb} MB",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Bound IP or Mac if active
            if (!voucher.boundIp.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Bound: ${voucher.boundIp} (${voucher.boundMac ?: "MAC N/A"})",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MikroTikGreen
                )
            }
        }
    }
}

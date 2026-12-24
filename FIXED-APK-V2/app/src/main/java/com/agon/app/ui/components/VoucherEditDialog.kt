package com.agon.app.ui.components
import com.agon.app.ui.icons.AppIcons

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherProfile
import com.agon.app.model.VoucherStatus
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.MikroTikGreen
import com.agon.app.ui.theme.RouterOsNavyCard
import com.agon.app.ui.theme.RouterOsNavySurface

/**
 * Full settings edit dialog for an existing voucher - lets the admin change any parameter
 * (profile, time limit, data limit, speeds, simultaneous devices, status, notes) as well as
 * quickly add extra time or extra data to an already active/used voucher. Mirrors exactly
 * what the web Admin Panel's voucher edit page offers, since both write through the same
 * [com.agon.app.db.VoucherRepository] methods.
 */
@Composable
fun VoucherEditDialog(
    voucher: Voucher,
    profiles: List<VoucherProfile>,
    onDismiss: () -> Unit,
    onSave: (
        profileName: String,
        timeLimitMinutes: Int,
        dataLimitMb: Long,
        downloadSpeedKbps: Int,
        uploadSpeedKbps: Int,
        simultaneousDevices: Int,
        status: VoucherStatus,
        customerNotes: String
    ) -> Unit,
    onExtendTime: (Int) -> Unit,
    onExtendData: (Long) -> Unit
) {
    var profileName by remember { mutableStateOf(voucher.profileName) }
    var timeLimitMins by remember { mutableStateOf(voucher.timeLimitMinutes.toString()) }
    var dataLimitMb by remember { mutableStateOf(voucher.dataLimitMb.toString()) }
    var downSpeed by remember { mutableStateOf(voucher.downloadSpeedKbps.toString()) }
    var upSpeed by remember { mutableStateOf(voucher.uploadSpeedKbps.toString()) }
    var simultaneousDevices by remember { mutableStateOf(voucher.simultaneousDevices.toString()) }
    var status by remember { mutableStateOf(voucher.status) }
    var notes by remember { mutableStateOf(voucher.customerNotes) }

    var extraMinutes by remember { mutableStateOf("60") }
    var extraMb by remember { mutableStateOf("1024") }

    var profileMenuExpanded by remember { mutableStateOf(false) }
    var statusMenuExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = RouterOsNavySurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.Edit, contentDescription = null, tint = MikroTikCyan, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Edit Voucher", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(voucher.code, fontSize = 12.sp, color = MikroTikCyan, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(AppIcons.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Profile selector (tap to pick from configured profiles)
                Text("PROFILE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Box {
                    OutlinedButton(
                        onClick = { profileMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(profileName.ifBlank { "Select Profile" }, modifier = Modifier.weight(1f), color = Color.White)
                        Icon(AppIcons.ArrowDropDown, contentDescription = null, tint = MikroTikCyan)
                    }
                    DropdownMenu(
                        expanded = profileMenuExpanded,
                        onDismissRequest = { profileMenuExpanded = false }
                    ) {
                        profiles.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.name) },
                                onClick = {
                                    profileName = p.name
                                    timeLimitMins = p.timeLimitMinutes.toString()
                                    dataLimitMb = p.dataLimitMb.toString()
                                    downSpeed = p.downloadSpeedKbps.toString()
                                    upSpeed = p.uploadSpeedKbps.toString()
                                    profileMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = timeLimitMins,
                        onValueChange = { timeLimitMins = it.filter { c -> c.isDigit() } },
                        label = { Text("Time Limit (Mins)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dataLimitMb,
                        onValueChange = { dataLimitMb = it.filter { c -> c.isDigit() } },
                        label = { Text("Data Limit (MB)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = downSpeed,
                        onValueChange = { downSpeed = it.filter { c -> c.isDigit() } },
                        label = { Text("Down Speed (Kbps)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = upSpeed,
                        onValueChange = { upSpeed = it.filter { c -> c.isDigit() } },
                        label = { Text("Up Speed (Kbps)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = simultaneousDevices,
                    onValueChange = { simultaneousDevices = it.filter { c -> c.isDigit() } },
                    label = { Text("Simultaneous Devices") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Status selector
                Text("STATUS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Box {
                    OutlinedButton(
                        onClick = { statusMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(status.name, modifier = Modifier.weight(1f), color = Color.White)
                        Icon(AppIcons.ArrowDropDown, contentDescription = null, tint = MikroTikCyan)
                    }
                    DropdownMenu(
                        expanded = statusMenuExpanded,
                        onDismissRequest = { statusMenuExpanded = false }
                    ) {
                        VoucherStatus.values().forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.name) },
                                onClick = {
                                    status = s
                                    statusMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Customer Notes") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = Color(0xFF334155))
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "QUICK EXTEND (ACTIVE / USED VOUCHER)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MikroTikGreen
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = extraMinutes,
                        onValueChange = { extraMinutes = it.filter { c -> c.isDigit() } },
                        label = { Text("Add Minutes") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Button(
                        onClick = { extraMinutes.toIntOrNull()?.let { if (it > 0) onExtendTime(it) } },
                        colors = ButtonDefaults.buttonColors(containerColor = MikroTikGreen)
                    ) {
                        Icon(AppIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Time")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = extraMb,
                        onValueChange = { extraMb = it.filter { c -> c.isDigit() } },
                        label = { Text("Add Data (MB)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Button(
                        onClick = { extraMb.toLongOrNull()?.let { if (it > 0) onExtendData(it) } },
                        colors = ButtonDefaults.buttonColors(containerColor = MikroTikGreen)
                    ) {
                        Icon(AppIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Data")
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                profileName.trim().ifBlank { voucher.profileName },
                                timeLimitMins.toIntOrNull() ?: voucher.timeLimitMinutes,
                                dataLimitMb.toLongOrNull() ?: voucher.dataLimitMb,
                                downSpeed.toIntOrNull() ?: voucher.downloadSpeedKbps,
                                upSpeed.toIntOrNull() ?: voucher.uploadSpeedKbps,
                                simultaneousDevices.toIntOrNull() ?: voucher.simultaneousDevices,
                                status,
                                notes
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MikroTikCyan)
                    ) {
                        Text("Save Changes")
                    }
                }
            }
        }
    }
}

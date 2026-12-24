package com.agon.app.ui.components
import com.agon.app.ui.icons.AppIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.agon.app.model.VoucherProfile
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.RouterOsNavySurface

@Composable
fun BatchGeneratorDialog(
    profiles: List<VoucherProfile>,
    onDismiss: () -> Unit,
    onGenerate: (count: Int, profile: VoucherProfile, prefix: String, length: Int, notes: String) -> Unit
) {
    var selectedProfile by remember { mutableStateOf(profiles.firstOrNull() ?: VoucherProfile.DEFAULT_PROFILES.first()) }
    var voucherCount by remember { mutableIntStateOf(10) }
    var prefix by remember { mutableStateOf("MT-") }
    var codeLength by remember { mutableIntStateOf(6) }
    var notes by remember { mutableStateOf("Batch Generated") }

    // Custom overrides
    var useCustomLimits by remember { mutableStateOf(false) }
    var customTimeMins by remember { mutableStateOf("60") }
    var customDataMb by remember { mutableStateOf("1024") }
    var customDownMbps by remember { mutableStateOf("5") }
    var customUpMbps by remember { mutableStateOf("2") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = RouterOsNavySurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = AppIcons.ConfirmationNumber,
                            contentDescription = null,
                            tint = MikroTikCyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Batch Generate Vouchers",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(AppIcons.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Select Profile
                Text(
                    text = "SELECT PLAN TEMPLATE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    profiles.forEach { profile ->
                        val isSelected = profile.id == selectedProfile.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) MikroTikCyan.copy(alpha = 0.15f) else Color(0xFF0F172A),
                                    RoundedCornerShape(8.dp)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) MikroTikCyan else Color(0xFF334155),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedProfile = profile }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = profile.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "${if (profile.timeLimitMinutes > 0) "${profile.timeLimitMinutes}m" else "∞"} | ${if (profile.dataLimitMb > 0) "${profile.dataLimitMb}MB" else "∞"} | ${profile.downloadSpeedKbps / 1024}Mbps",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = AppIcons.Check,
                                    contentDescription = null,
                                    tint = MikroTikCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Custom parameters override toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = useCustomLimits,
                        onCheckedChange = { useCustomLimits = it },
                        colors = CheckboxDefaults.colors(checkedColor = MikroTikCyan)
                    )
                    Text("Customize time, data & speed for this batch", fontSize = 12.sp, color = Color.White)
                }

                if (useCustomLimits) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customTimeMins,
                            onValueChange = { customTimeMins = it },
                            label = { Text("Time (Mins)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = customDataMb,
                            onValueChange = { customDataMb = it },
                            label = { Text("Data (MB)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customDownMbps,
                            onValueChange = { customDownMbps = it },
                            label = { Text("Down (Mbps)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = customUpMbps,
                            onValueChange = { customUpMbps = it },
                            label = { Text("Up (Mbps)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Quantity
                Text(
                    text = "QUANTITY: $voucherCount VOUCHERS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = voucherCount.toFloat(),
                    onValueChange = { voucherCount = it.toInt() },
                    valueRange = 1f..50f,
                    steps = 49
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf(5, 10, 20, 50).forEach { cnt ->
                        Box(
                            modifier = Modifier
                                .background(
                                    if (voucherCount == cnt) MikroTikCyan else Color(0xFF0F172A),
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable { voucherCount = cnt }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "$cnt",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (voucherCount == cnt) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Prefix & Length
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = prefix,
                        onValueChange = { prefix = it.uppercase() },
                        label = { Text("Prefix") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = codeLength.toString(),
                        onValueChange = { codeLength = it.toIntOrNull()?.coerceIn(4, 12) ?: 6 },
                        label = { Text("Length") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Batch Memo / Note") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Actions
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
                            val effectiveProfile = if (useCustomLimits) {
                                selectedProfile.copy(
                                    timeLimitMinutes = customTimeMins.toIntOrNull() ?: selectedProfile.timeLimitMinutes,
                                    dataLimitMb = customDataMb.toLongOrNull() ?: selectedProfile.dataLimitMb,
                                    downloadSpeedKbps = (customDownMbps.toIntOrNull() ?: 5) * 1024,
                                    uploadSpeedKbps = (customUpMbps.toIntOrNull() ?: 2) * 1024
                                )
                            } else selectedProfile

                            onGenerate(voucherCount, effectiveProfile, prefix, codeLength, notes)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MikroTikCyan)
                    ) {
                        Icon(AppIcons.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Generate ($voucherCount)")
                    }
                }
            }
        }
    }
}

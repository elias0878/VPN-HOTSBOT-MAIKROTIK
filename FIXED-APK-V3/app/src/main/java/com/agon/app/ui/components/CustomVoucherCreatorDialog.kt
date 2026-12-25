package com.agon.app.ui.components
import com.agon.app.ui.icons.AppIcons

import androidx.compose.foundation.background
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.agon.app.model.VoucherStatus
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.RouterOsNavySurface
import java.security.SecureRandom

@Composable
fun CustomVoucherCreatorDialog(
    onDismiss: () -> Unit,
    onCreate: (Voucher) -> Unit
) {
    val random = remember { SecureRandom() }

    fun generateRandomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val sb = StringBuilder("MT-")
        for (i in 0 until 6) {
            sb.append(chars[random.nextInt(chars.length)])
        }
        return sb.toString()
    }

    var code by remember { mutableStateOf(generateRandomCode()) }
    var profileName by remember { mutableStateOf("Custom Voucher") }

    // Time limit
    var timeValue by remember { mutableStateOf("60") }
    var timeUnit by remember { mutableStateOf("Minutes") } // "Minutes", "Hours", "Days"
    var isUnlimitedTime by remember { mutableStateOf(false) }

    // Data limit
    var dataValue by remember { mutableStateOf("1024") }
    var dataUnit by remember { mutableStateOf("MB") } // "MB", "GB"
    var isUnlimitedData by remember { mutableStateOf(false) }

    // Speed limits
    var downSpeedValue by remember { mutableStateOf("5") }
    var downSpeedUnit by remember { mutableStateOf("Mbps") } // "Kbps", "Mbps"
    var isUnlimitedDownSpeed by remember { mutableStateOf(false) }

    var upSpeedValue by remember { mutableStateOf("2") }
    var upSpeedUnit by remember { mutableStateOf("Mbps") }
    var isUnlimitedUpSpeed by remember { mutableStateOf(false) }

    // Devices & Notes
    var simultaneousDevices by remember { mutableStateOf("1") }
    var customerNotes by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = RouterOsNavySurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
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
                            text = "Create Custom Voucher",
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

                // Voucher Code input + Auto-gen button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase() },
                        label = { Text("Voucher Code / PIN") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    IconButton(
                        onClick = { code = generateRandomCode() },
                        modifier = Modifier
                            .background(Color(0xFF0F172A), RoundedCornerShape(8.dp))
                            .size(50.dp)
                    ) {
                        Icon(AppIcons.Refresh, contentDescription = "Randomize", tint = MikroTikCyan)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = { Text("Plan / Profile Label") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Time Limit Section
                Text(
                    text = "TIME DURATION LIMIT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MikroTikCyan
                )
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isUnlimitedTime,
                        onCheckedChange = { isUnlimitedTime = it },
                        colors = CheckboxDefaults.colors(checkedColor = MikroTikCyan)
                    )
                    Text("Unlimited Time", fontSize = 13.sp, color = Color.White)
                }

                if (!isUnlimitedTime) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = timeValue,
                            onValueChange = { timeValue = it },
                            label = { Text("Amount") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        Row(modifier = Modifier.weight(1.5f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("Minutes", "Hours", "Days").forEach { unit ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(
                                            if (timeUnit == unit) MikroTikCyan else Color(0xFF0F172A),
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable { timeUnit = unit }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unit.take(3),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (timeUnit == unit) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Data Quota Section
                Text(
                    text = "DATA QUOTA LIMIT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MikroTikCyan
                )
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isUnlimitedData,
                        onCheckedChange = { isUnlimitedData = it },
                        colors = CheckboxDefaults.colors(checkedColor = MikroTikCyan)
                    )
                    Text("Unlimited Data Quota", fontSize = 13.sp, color = Color.White)
                }

                if (!isUnlimitedData) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = dataValue,
                            onValueChange = { dataValue = it },
                            label = { Text("Data Amount") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("MB", "GB").forEach { unit ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(
                                            if (dataUnit == unit) MikroTikCyan else Color(0xFF0F172A),
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable { dataUnit = unit }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unit,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (dataUnit == unit) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Bandwidth Speed Limits (Download / Upload)
                Text(
                    text = "BANDWIDTH SPEED THROTTLING (TC)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MikroTikCyan
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Down Speed
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Download Speed", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isUnlimitedDownSpeed,
                                onCheckedChange = { isUnlimitedDownSpeed = it },
                                colors = CheckboxDefaults.colors(checkedColor = MikroTikCyan)
                            )
                            Text("Max", fontSize = 12.sp, color = Color.White)
                        }
                        if (!isUnlimitedDownSpeed) {
                            OutlinedTextField(
                                value = downSpeedValue,
                                onValueChange = { downSpeedValue = it },
                                label = { Text("Mbps") },
                                singleLine = true
                            )
                        }
                    }

                    // Up Speed
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Upload Speed", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isUnlimitedUpSpeed,
                                onCheckedChange = { isUnlimitedUpSpeed = it },
                                colors = CheckboxDefaults.colors(checkedColor = MikroTikCyan)
                            )
                            Text("Max", fontSize = 12.sp, color = Color.White)
                        }
                        if (!isUnlimitedUpSpeed) {
                            OutlinedTextField(
                                value = upSpeedValue,
                                onValueChange = { upSpeedValue = it },
                                label = { Text("Mbps") },
                                singleLine = true
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Client Note
                OutlinedTextField(
                    value = customerNotes,
                    onValueChange = { customerNotes = it },
                    label = { Text("Client Name / Memo") },
                    placeholder = { Text("e.g. Room 204 or VIP John") },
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
                            if (code.isNotBlank()) {
                                // Calculate time limit in minutes
                                val totalMinutes = if (isUnlimitedTime) 0 else {
                                    val num = timeValue.toIntOrNull() ?: 60
                                    when (timeUnit) {
                                        "Hours" -> num * 60
                                        "Days" -> num * 1440
                                        else -> num
                                    }
                                }

                                // Calculate data limit in MB
                                val totalMb = if (isUnlimitedData) 0L else {
                                    val num = dataValue.toLongOrNull() ?: 1024L
                                    if (dataUnit == "GB") num * 1024L else num
                                }

                                // Calculate speed in Kbps
                                val downKbps = if (isUnlimitedDownSpeed) 0 else {
                                    (downSpeedValue.toIntOrNull() ?: 5) * 1024
                                }
                                val upKbps = if (isUnlimitedUpSpeed) 0 else {
                                    (upSpeedValue.toIntOrNull() ?: 2) * 1024
                                }

                                val voucher = Voucher(
                                    code = code.trim().uppercase(),
                                    profileName = profileName.ifBlank { "Custom" },
                                    timeLimitMinutes = totalMinutes,
                                    dataLimitMb = totalMb,
                                    downloadSpeedKbps = downKbps,
                                    uploadSpeedKbps = upKbps,
                                    simultaneousDevices = simultaneousDevices.toIntOrNull() ?: 1,
                                    status = VoucherStatus.UNUSED,
                                    customerNotes = customerNotes
                                )
                                onCreate(voucher)
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MikroTikCyan)
                    ) {
                        Icon(AppIcons.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Create Voucher")
                    }
                }
            }
        }
    }
}

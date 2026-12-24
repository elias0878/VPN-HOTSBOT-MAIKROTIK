package com.agon.app.ui.components
import com.agon.app.ui.icons.AppIcons

import androidx.compose.foundation.layout.Arrangement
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
import com.agon.app.model.VoucherProfile
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.RouterOsNavySurface
import java.util.UUID

@Composable
fun ProfileEditorDialog(
    initialProfile: VoucherProfile? = null,
    onDismiss: () -> Unit,
    onSave: (VoucherProfile) -> Unit
) {
    var name by remember { mutableStateOf(initialProfile?.name ?: "") }
    var timeLimitMins by remember { mutableIntStateOf(initialProfile?.timeLimitMinutes ?: 60) }
    var dataLimitMb by remember { mutableLongStateOf(initialProfile?.dataLimitMb ?: 1024) }
    var downSpeedKbps by remember { mutableIntStateOf(initialProfile?.downloadSpeedKbps ?: 2048) }
    var upSpeedKbps by remember { mutableIntStateOf(initialProfile?.uploadSpeedKbps ?: 1024) }
    var priceDisplay by remember { mutableStateOf(initialProfile?.priceDisplay ?: "$1.00") }
    var description by remember { mutableStateOf(initialProfile?.description ?: "") }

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
                        Icon(
                            imageVector = AppIcons.NetworkCheck,
                            contentDescription = null,
                            tint = MikroTikCyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (initialProfile != null) "Edit Plan Profile" else "New Plan Profile",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(AppIcons.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name") },
                    placeholder = { Text("e.g. 2 Hours Fast") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = timeLimitMins.toString(),
                        onValueChange = { timeLimitMins = it.toIntOrNull() ?: 0 },
                        label = { Text("Time Limit (Mins)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dataLimitMb.toString(),
                        onValueChange = { dataLimitMb = it.toLongOrNull() ?: 0L },
                        label = { Text("Data Limit (MB)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = (downSpeedKbps / 1024).toString(),
                        onValueChange = { downSpeedKbps = (it.toIntOrNull() ?: 2) * 1024 },
                        label = { Text("Down Speed (Mbps)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = (upSpeedKbps / 1024).toString(),
                        onValueChange = { upSpeedKbps = (it.toIntOrNull() ?: 1) * 1024 },
                        label = { Text("Up Speed (Mbps)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = priceDisplay,
                    onValueChange = { priceDisplay = it },
                    label = { Text("Price Display") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )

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
                            if (name.isNotBlank()) {
                                val prof = VoucherProfile(
                                    id = initialProfile?.id ?: "prof_${UUID.randomUUID().toString().take(8)}",
                                    name = name.trim(),
                                    timeLimitMinutes = timeLimitMins,
                                    dataLimitMb = dataLimitMb,
                                    downloadSpeedKbps = downSpeedKbps,
                                    uploadSpeedKbps = upSpeedKbps,
                                    priceDisplay = priceDisplay,
                                    description = description
                                )
                                onSave(prof)
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MikroTikCyan)
                    ) {
                        Text("Save Profile")
                    }
                }
            }
        }
    }
}

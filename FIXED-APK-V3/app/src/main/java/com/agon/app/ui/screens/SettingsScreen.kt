package com.agon.app.ui.screens
import com.agon.app.ui.icons.AppIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.widget.Toast
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.MikroTikGreen
import com.agon.app.ui.theme.RouterOsNavyCard
import com.agon.app.ui.theme.RouterOsNavyDark
import com.agon.app.viewmodel.MainViewModel

@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val currentConfig by viewModel.portalConfig.collectAsState()
    val currentCredentials by viewModel.adminCredentials.collectAsState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var adminUsername by remember(currentCredentials) { mutableStateOf(currentCredentials.username) }
    var adminPassword by remember(currentCredentials) { mutableStateOf(currentCredentials.password) }
    var passwordVisible by remember { mutableStateOf(false) }

    var portalTitle by remember(currentConfig) { mutableStateOf(currentConfig.portalTitle) }
    var companyName by remember(currentConfig) { mutableStateOf(currentConfig.companyName) }
    var welcomeMsg by remember(currentConfig) { mutableStateOf(currentConfig.welcomeMessage) }
    var supportContact by remember(currentConfig) { mutableStateOf(currentConfig.supportContact) }
    var serverPort by remember(currentConfig) { mutableStateOf(currentConfig.serverPort.toString()) }
    var gatewayIp by remember(currentConfig) { mutableStateOf(currentConfig.gatewayIp) }
    var hotspotIface by remember(currentConfig) { mutableStateOf(currentConfig.hotspotInterface) }

    var enableDnsmasq by remember(currentConfig) { mutableStateOf(currentConfig.enableDnsmasqSpoofing) }
    var enableTc by remember(currentConfig) { mutableStateOf(currentConfig.enableTcThrottling) }
    var enableAutoDrop by remember(currentConfig) { mutableStateOf(currentConfig.enableAutoDropUnauth) }
    var simulateDemo by remember(currentConfig) { mutableStateOf(currentConfig.simulateTrafficInDemo) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RouterOsNavyDark)
            .padding(16.dp)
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
                    imageVector = AppIcons.Settings,
                    contentDescription = null,
                    tint = MikroTikCyan,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "PORTAL & NETWORK CONFIG",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Text(
                        text = "Configure MikroTik hotspot parameters & network rules",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    val updated = currentConfig.copy(
                        portalTitle = portalTitle,
                        companyName = companyName,
                        welcomeMessage = welcomeMsg,
                        supportContact = supportContact,
                        serverPort = if (serverPort.toIntOrNull() == com.agon.app.server.MikrotikHttpServer.HTTPS_PORT) 8080 else (serverPort.toIntOrNull() ?: 8080).coerceIn(1, 65535),
                        gatewayIp = gatewayIp,
                        hotspotInterface = hotspotIface,
                        enableDnsmasqSpoofing = enableDnsmasq,
                        enableTcThrottling = enableTc,
                        enableAutoDropUnauth = enableAutoDrop,
                        simulateTrafficInDemo = simulateDemo
                    )
                    viewModel.updatePortalConfig(updated)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MikroTikCyan),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(AppIcons.Save, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Portal Branding Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = RouterOsNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "PORTAL BRANDING & TEXT",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MikroTikCyan
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = portalTitle,
                    onValueChange = { portalTitle = it },
                    label = { Text("Portal Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("Company / Organization Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = welcomeMsg,
                    onValueChange = { welcomeMsg = it },
                    label = { Text("Welcome Announcement") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = supportContact,
                    onValueChange = { supportContact = it },
                    label = { Text("Support Helpdesk Contact") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Networking parameters
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = RouterOsNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "NETWORK & FIREWALL PARAMETERS",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MikroTikCyan
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = serverPort,
                        onValueChange = { serverPort = it },
                        label = { Text("Server Port") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = gatewayIp,
                        onValueChange = { gatewayIp = it },
                        label = { Text("Gateway IP") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = hotspotIface,
                    onValueChange = { hotspotIface = it },
                    label = { Text("Hotspot Interface (e.g. wlan0, ap0)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Toggles Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = RouterOsNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "ENGINE FEATURES & SIMULATION",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MikroTikCyan
                )
                Spacer(modifier = Modifier.height(10.dp))

                val powerSave by viewModel.powerSave.collectAsState()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Battery & Thermal Saver (V3)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MikroTikGreen)
                        Text("Batched root rules, adaptive polling, no wakelocks", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = powerSave,
                        onCheckedChange = { viewModel.setPowerSave(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = MikroTikGreen)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable Linux 'tc' Bandwidth Throttling", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                        Text("Enforces download/upload rates per voucher", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = enableTc,
                        onCheckedChange = { enableTc = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = MikroTikCyan)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DNSmasq Captive Domain Spoofing", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                        Text("Intercepts Apple/Android captive portal probes", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = enableDnsmasq,
                        onCheckedChange = { enableDnsmasq = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = MikroTikCyan)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Simulate Demo Traffic Flows", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                        Text("Allows full in-app and browser testing without physical devices", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = simulateDemo,
                        onCheckedChange = { simulateDemo = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = MikroTikCyan)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Admin Panel Credentials Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = RouterOsNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.AdminPanelSettings, contentDescription = null, tint = MikroTikCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ADMIN PANEL LOGIN (WEB BROWSER)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MikroTikCyan
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Manage everything — vouchers, profiles, clients & settings — from any browser on the network. Credentials sync automatically with the app.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = adminUsername,
                    onValueChange = { adminUsername = it },
                    label = { Text("Admin Username") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = adminPassword,
                    onValueChange = { adminPassword = it },
                    label = { Text("Admin Password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) AppIcons.VisibilityOff else AppIcons.Visibility,
                                contentDescription = "Toggle password visibility"
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        if (adminUsername.isNotBlank() && adminPassword.isNotBlank()) {
                            viewModel.updateAdminCredentials(
                                com.agon.app.model.AdminCredentials(adminUsername.trim(), adminPassword.trim())
                            )
                            Toast.makeText(context, "Admin credentials updated", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MikroTikCyan),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Update Credentials")
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "ACCESS URLS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                val adminUrl = "http://${currentConfig.gatewayIp}:${currentConfig.serverPort}/admin"
                val loginUrl = "http://${currentConfig.gatewayIp}:${currentConfig.serverPort}/login"

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0F172A), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Admin Panel", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(adminUrl, fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = MikroTikGreen)
                    }
                    IconButton(onClick = {
                        clipboardManager.setText(AnnotatedString(adminUrl))
                        Toast.makeText(context, "Copied admin panel URL", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(AppIcons.ContentCopy, contentDescription = "Copy", tint = MikroTikCyan)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0F172A), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Client Login Portal", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(loginUrl, fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = MikroTikCyan)
                    }
                    IconButton(onClick = {
                        clipboardManager.setText(AnnotatedString(loginUrl))
                        Toast.makeText(context, "Copied client portal URL", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(AppIcons.ContentCopy, contentDescription = "Copy", tint = MikroTikCyan)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

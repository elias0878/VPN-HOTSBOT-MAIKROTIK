package com.agon.app.ui.screens
import com.agon.app.ui.icons.AppIcons

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agon.app.model.ShellLogEntry
import com.agon.app.ui.theme.MikroTikAmber
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.MikroTikGreen
import com.agon.app.ui.theme.MikroTikRed
import com.agon.app.ui.theme.RouterOsNavyCard
import com.agon.app.ui.theme.RouterOsNavyDark
import com.agon.app.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TerminalScreen(viewModel: MainViewModel) {
    val shellLogs by viewModel.shellLogs.collectAsState()
    val isRoot by viewModel.isRootAvailable.collectAsState()
    var commandInput by remember { mutableStateOf("") }

    val presetCommands = listOf(
        "iptables -nvx -L",
        "iptables -t nat -nvx -L",
        "tc -s qdisc show",
        "cat /proc/net/arp",
        "ip neigh",
        "ifconfig",
        "ip route show",
        "cat /proc/sys/net/ipv4/ip_forward"
    )

    val dateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RouterOsNavyDark)
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.Terminal,
                    contentDescription = null,
                    tint = MikroTikCyan,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "ROOT SHELL & IPTABLES CONSOLE",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Text(
                        text = if (isRoot) "Root execution active (uid=0)" else "Non-root shell (read-only mode)",
                        fontSize = 11.sp,
                        color = if (isRoot) MikroTikGreen else MikroTikAmber
                    )
                }
            }

            IconButton(onClick = { viewModel.clearTerminalLogs() }, modifier = Modifier.size(32.dp)) {
                Icon(AppIcons.Clear, contentDescription = "Clear logs", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Preset command chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(presetCommands) { cmd ->
                OutlinedButton(
                    onClick = {
                        commandInput = cmd
                        viewModel.executeCustomTerminalCommand(cmd)
                    },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(cmd, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Terminal command input box
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                placeholder = { Text("Enter shell / iptables command...") },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = RouterOsNavyCard,
                    unfocusedContainerColor = RouterOsNavyCard
                )
            )

            Button(
                onClick = {
                    if (commandInput.isNotBlank()) {
                        viewModel.executeCustomTerminalCommand(commandInput)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MikroTikCyan),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(AppIcons.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Run")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Output Console
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF070B14))
        ) {
            if (shellLogs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Terminal log ready. Tap a preset command above or type a command to execute.",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(shellLogs) { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0F172A), RoundedCornerShape(6.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "$ ${entry.command}",
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MikroTikCyan
                                )
                                Text(
                                    text = "exit:${entry.exitCode}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (entry.exitCode == 0) MikroTikGreen else MikroTikRed
                                )
                            }

                            if (entry.stdout.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = entry.stdout,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFE2E8F0)
                                )
                            }

                            if (entry.stderr.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = entry.stderr,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MikroTikRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.agon.app
import com.agon.app.ui.icons.AppIcons

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.agon.app.model.PortalConfig
import com.agon.app.ui.screens.ClientsScreen
import com.agon.app.ui.screens.DashboardScreen
import com.agon.app.ui.screens.PortalPreviewScreen
import com.agon.app.ui.screens.ProfilesScreen
import com.agon.app.ui.screens.SettingsScreen
import com.agon.app.ui.screens.TerminalScreen
import com.agon.app.ui.screens.VouchersScreen
import com.agon.app.ui.theme.AgonAppTheme
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.MikroTikGreen
import com.agon.app.ui.theme.MikroTikRed
import com.agon.app.ui.theme.RouterOsNavyDark
import com.agon.app.ui.theme.RouterOsNavySurface
import com.agon.app.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        if (needed.isNotEmpty()) requestPermissionLauncher.launch(needed.toTypedArray())

        setContent {
            AgonAppTheme {
                MainApp()
            }
        }
    }
}

data class NavItem(
    val title: String,
    val icon: ImageVector,
    val index: Int
)

@Composable
fun MainApp(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val isRunning by viewModel.isPortalRunning.collectAsState()
    val activeSessions by viewModel.activeSessions.collectAsState()
    val vouchers by viewModel.vouchers.collectAsState()
    val portalConfig by viewModel.portalConfig.collectAsState()

    val navItems = listOf(
        NavItem("Home", AppIcons.Dashboard, 0),
        NavItem("Vouchers", AppIcons.ConfirmationNumber, 1),
        NavItem("Clients", AppIcons.Devices, 2),
        NavItem("Profiles", AppIcons.Speed, 3),
        NavItem("Portal", AppIcons.Language, 4),
        NavItem("Terminal", AppIcons.Terminal, 5),
        NavItem("Settings", AppIcons.Settings, 6),
        NavItem("لوحة التحكم", AppIcons.AdminPanelSettings, 7)
    )

    Scaffold(
        topBar = {
            Surface(
                color = RouterOsNavySurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MikroTikCyan),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppIcons.WifiTethering,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "MikroTik HotSpot",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isRunning) MikroTikGreen else MikroTikRed)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isRunning) "Online (8080)" else "Stopped",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isRunning) MikroTikGreen else Color(0xFF94A3B8)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { viewModel.togglePortal(context) },
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                if (isRunning) MikroTikRed.copy(alpha = 0.2f) else MikroTikGreen.copy(alpha = 0.2f),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = AppIcons.PowerSettingsNew,
                            contentDescription = "Toggle Portal",
                            tint = if (isRunning) MikroTikRed else MikroTikGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = RouterOsNavySurface,
                contentColor = Color.White,
                tonalElevation = 8.dp
            ) {
                navItems.forEach { item ->
                    val isSelected = selectedTab == item.index
                    val badgeCount = when (item.index) {
                        1 -> vouchers.count { it.status == com.agon.app.model.VoucherStatus.UNUSED }
                        2 -> activeSessions.size
                        else -> 0
                    }

                    NavigationBarItem(
                        icon = {
                            if (badgeCount > 0 && !isSelected) {
                                BadgedBox(badge = {
                                    Badge(containerColor = MikroTikCyan) {
                                        Text("$badgeCount", fontSize = 10.sp, color = Color.White)
                                    }
                                }) {
                                    Icon(item.icon, contentDescription = item.title)
                                }
                            } else {
                                Icon(item.icon, contentDescription = item.title)
                            }
                        },
                        label = {
                            Text(
                                text = item.title,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        selected = isSelected,
                        onClick = { selectedTab = item.index },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MikroTikCyan,
                            selectedTextColor = MikroTikCyan,
                            unselectedIconColor = Color(0xFF94A3B8),
                            unselectedTextColor = Color(0xFF94A3B8),
                            indicatorColor = MikroTikCyan.copy(alpha = 0.15f)
                        )
                    )
                }
            }
        },
        containerColor = RouterOsNavyDark
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = selectedTab, label = "tab_transition") { tab ->
                when (tab) {
                    0 -> DashboardScreen(viewModel = viewModel, onNavigateToTab = { selectedTab = it })
                    1 -> VouchersScreen(viewModel = viewModel)
                    2 -> ClientsScreen(viewModel = viewModel)
                    3 -> ProfilesScreen(viewModel = viewModel)
                    4 -> PortalPreviewScreen(viewModel = viewModel)
                    5 -> TerminalScreen(viewModel = viewModel)
                    6 -> SettingsScreen(viewModel = viewModel)
                    7 -> AdminPanelScreen("http://${portalConfig.gatewayIp}:${portalConfig.serverPort}/admin")
                    else -> DashboardScreen(viewModel = viewModel, onNavigateToTab = { selectedTab = it })
                }
            }
        }
    }
}

/** Embedded Arabic RTL web admin panel (speeds, blocking, per-client rules, full login customization). */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AdminPanelScreen(url: String) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
                }
                loadUrl(url)
            }
        },
        update = { view ->
            if (view.url == null || !view.url!!.startsWith(url.substringBefore("/admin"))) {
                view.loadUrl(url)
            }
        }
    )
}

package com.example

import android.Manifest
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Traffic
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.remote.RiskLevel
import com.example.ui.MainViewModel
import com.example.ui.UiNavEvent
import com.example.ui.components.ApiKeyAndCacheDialog
import com.example.ui.components.SpiderMascotAvatar
import com.example.ui.components.SpiderWebBackground
import com.example.ui.screens.NetworkScanScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PentestScreen
import com.example.ui.screens.RadioSpyScreen
import com.example.ui.screens.YourTrafficScreen
import com.example.ui.theme.MonocleGold
import com.example.ui.theme.SpyderCrimson
import com.example.ui.theme.SpyderOnCrimson
import com.example.ui.theme.SpyderEmerald
import com.example.ui.theme.SpyderSurfaceDark
import com.example.ui.theme.SpyderSurfaceElevated
import com.example.ui.theme.SpyderTextMuted
import com.example.ui.theme.SpyderTextWhite
import com.example.ui.theme.TrafficSpyderTheme
import com.example.vpn.TrafficSpyderVpnService

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_YOUR_TRAFFIC = "your_traffic"
const val ROUTE_PENTEST = "pentest"
const val ROUTE_NETWORK_SCAN = "network_scan"
const val ROUTE_RADIO_SPY = "radio_spy"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(ROUTE_OVERVIEW, R.string.nav_overview, Icons.Filled.Radar, Icons.Outlined.Radar, "nav_overview"),
    NavDestination(ROUTE_YOUR_TRAFFIC, R.string.nav_your_traffic, Icons.Filled.Traffic, Icons.Outlined.Traffic, "nav_your_traffic"),
    NavDestination(ROUTE_PENTEST, R.string.nav_pentest, Icons.Filled.BugReport, Icons.Outlined.BugReport, "nav_pentest"),
    NavDestination(ROUTE_NETWORK_SCAN, R.string.nav_network_scan, Icons.Filled.Router, Icons.Outlined.Router, "nav_network_scan"),
    NavDestination(ROUTE_RADIO_SPY, R.string.nav_radio_spy, Icons.Filled.CellTower, Icons.Outlined.CellTower, "nav_radio_spy")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TrafficSpyderTheme {
                val app = application as TrafficSpyderApplication
                val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(app))
                TrafficSpyderRoot(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrafficSpyderRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val topDomains by viewModel.topDomains.collectAsStateWithLifecycle()
    val topIps by viewModel.topIps.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val totalPackets by viewModel.totalPackets.collectAsStateWithLifecycle()
    val uniqueDomainCount by viewModel.uniqueDomainCount.collectAsStateWithLifecycle()
    val uniqueIpCount by viewModel.uniqueIpCount.collectAsStateWithLifecycle()
    val hourlyTrends by viewModel.hourlyTrends.collectAsStateWithLifecycle()
    val trendWindow by viewModel.trendWindow.collectAsStateWithLifecycle()
    val cachedThreats by viewModel.cachedThreats.collectAsStateWithLifecycle()
    val activeThreat by viewModel.activeThreatDashboardReport.collectAsStateWithLifecycle()
    val scanningTarget by viewModel.scanningTarget.collectAsStateWithLifecycle()
    val showApiKeyDialog by viewModel.showApiKeyDialog.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val appTrafficSummaries by viewModel.appTrafficSummaries.collectAsStateWithLifecycle()
    val firewallRules by viewModel.firewallRules.collectAsStateWithLifecycle()
    val exportedConfigJson by viewModel.exportedConfigJson.collectAsStateWithLifecycle()
    val trafficSubTab by viewModel.trafficSubTab.collectAsStateWithLifecycle()
    val pentestPrefillHost by viewModel.pentestPrefillHost.collectAsStateWithLifecycle()
    val remoteEndpoints by viewModel.remoteEndpoints.collectAsStateWithLifecycle()

    val highRiskCount = remember(cachedThreats) {
        cachedThreats.count { it.riskLevel == RiskLevel.HIGH_RISK }
    }

    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.refreshPermissions()
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            TrafficSpyderVpnService.start(context)
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val requestVpnAndStart: () -> Unit = {
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            vpnConsentLauncher.launch(prepareIntent)
        } else {
            TrafficSpyderVpnService.start(context)
            viewModel.refreshPermissions()
        }
    }

    val requestUsageAccess: () -> Unit = {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
                viewModel.refreshInstalledApps()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.navEvents.collect { event ->
            when (event) {
                UiNavEvent.OpenThreatDashboard -> {
                    navController.navigate(ROUTE_YOUR_TRAFFIC) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }
    }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_OVERVIEW

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    SpiderWebBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = SpyderSurfaceDark.copy(alpha = 0.88f),
                            titleContentColor = SpyderTextWhite
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SpiderMascotAvatar(size = 38.dp)
                                Column {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = SpyderTextWhite
                                    )
                                    Text(
                                        text = if (vpnState.isRunning) "Live Packet Audit" else "Security & Traffic Auditor",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (vpnState.isRunning) SpyderEmerald else SpyderTextMuted
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { viewModel.openApiKeyDialog() },
                                modifier = Modifier.testTag("top_bar_api_key_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = "Configure VirusTotal API Key and Cache",
                                    tint = if (preferences.virusTotalApiKey.isNotBlank()) SpyderEmerald else MonocleGold
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = SpyderSurfaceDark.copy(alpha = 0.96f),
                            contentColor = SpyderTextWhite
                        ) {
                            Destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
                                        if (dest.route == ROUTE_YOUR_TRAFFIC && highRiskCount > 0) {
                                            BadgedBox(badge = {
                                                Badge(containerColor = SpyderCrimson) {
                                                    Text("$highRiskCount", color = SpyderOnCrimson)
                                                }
                                            }) {
                                                Icon(iconVector, contentDescription = stringResource(dest.labelRes))
                                            }
                                        } else {
                                            Icon(iconVector, contentDescription = stringResource(dest.labelRes))
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = SpyderTextWhite,
                                        selectedTextColor = SpyderTextWhite,
                                        indicatorColor = SpyderSurfaceElevated,
                                        unselectedIconColor = SpyderTextMuted,
                                        unselectedTextColor = SpyderTextMuted
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = SpyderSurfaceDark.copy(alpha = 0.92f),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.weight(0.1f))
                            Destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
                                        if (dest.route == ROUTE_YOUR_TRAFFIC && highRiskCount > 0) {
                                            BadgedBox(badge = {
                                                Badge(containerColor = SpyderCrimson) {
                                                    Text("$highRiskCount", color = SpyderOnCrimson)
                                                }
                                            }) {
                                                Icon(iconVector, contentDescription = stringResource(dest.labelRes))
                                            }
                                        } else {
                                            Icon(iconVector, contentDescription = stringResource(dest.labelRes))
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = SpyderTextWhite,
                                        selectedTextColor = SpyderTextWhite,
                                        indicatorColor = SpyderSurfaceElevated,
                                        unselectedIconColor = SpyderTextMuted,
                                        unselectedTextColor = SpyderTextMuted
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_OVERVIEW,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(ROUTE_OVERVIEW) {
                                OverviewScreen(
                                    permissions = permissions,
                                    vpnState = vpnState,
                                    preferences = preferences,
                                    totalPackets = totalPackets,
                                    uniqueDomains = uniqueDomainCount,
                                    uniqueIps = uniqueIpCount,
                                    cachedThreats = cachedThreats,
                                    trends = hourlyTrends,
                                    trendWindow = trendWindow,
                                    recentLogs = recentLogs,
                                    onToggleVpnInspector = {
                                        if (vpnState.isRunning) {
                                            TrafficSpyderVpnService.stop(context)
                                        } else {
                                            requestVpnAndStart()
                                        }
                                    },
                                    onRequestUsageAccess = requestUsageAccess,
                                    onRequestVpnConsent = requestVpnAndStart,
                                    onRequestNotifications = requestNotifications,
                                    onOpenApiKeyDialog = { viewModel.openApiKeyDialog() },
                                    onSelectTrendWindow = { viewModel.setTrendWindow(it) },
                                    onRunDiagnosticAudit = { viewModel.runDiagnosticAudit(it) },
                                    onScanDomain = { viewModel.scanDomainWithVirusTotal(it) }
                                )
                            }

                            composable(ROUTE_YOUR_TRAFFIC) {
                                YourTrafficScreen(
                                    activeSubTab = trafficSubTab,
                                    onSelectSubTab = { viewModel.selectTrafficSubTab(it) },
                                    domains = topDomains,
                                    ips = topIps,
                                    installedApps = installedApps,
                                    isLoadingApps = isLoadingApps,
                                    appTrafficSummaries = appTrafficSummaries,
                                    firewallRules = firewallRules,
                                    preferences = preferences,
                                    vpnState = vpnState,
                                    activeThreat = activeThreat,
                                    allThreats = cachedThreats,
                                    scanningTarget = scanningTarget,
                                    exportedConfigJson = exportedConfigJson,
                                    onToggleVpnInspector = {
                                        if (vpnState.isRunning) {
                                            TrafficSpyderVpnService.stop(context)
                                        } else {
                                            requestVpnAndStart()
                                        }
                                    },
                                    onScanDomain = { domain, force ->
                                        viewModel.scanDomainWithVirusTotal(domain, forceRefresh = force)
                                    },
                                    onScanIp = { ip, force ->
                                        viewModel.scanIpWithVirusTotal(ip, forceRefresh = force)
                                    },
                                    onToggleBlockDomain = { viewModel.toggleBlockDomain(it) },
                                    onToggleBlockIp = { viewModel.toggleBlockIp(it) },
                                    onTogglePreset = { preset, enable ->
                                        viewModel.toggleFirewallPreset(preset, enable)
                                    },
                                    onRefreshApps = { viewModel.refreshInstalledApps() },
                                    onScanFileHash = { hash, force ->
                                        viewModel.scanFileHashWithVirusTotal(hash, forceRefresh = force)
                                    },
                                    onScanFileUri = { uri, name ->
                                        viewModel.scanFileUriWithVirusTotal(uri, name)
                                    },
                                    onSelectThreat = { viewModel.selectThreatReport(it) },
                                    onStageFirewallRule = { target, type, reason ->
                                        viewModel.stageFirewallBlock(target, type, reason)
                                    },
                                    onToggleFirewallRule = { id, enabled ->
                                        viewModel.toggleFirewallRule(id, enabled)
                                    },
                                    onDeleteFirewallRule = { viewModel.deleteFirewallRule(it) },
                                    onSetFirewallEnforcement = { viewModel.setFirewallEnforcement(it) },
                                    onExportFirewallConfig = { viewModel.exportFirewallConfig() },
                                    onDismissExportedConfig = { viewModel.dismissExportedConfig() },
                                    onImportFirewallConfig = { viewModel.importFirewallConfig(it) }
                                )
                            }

                            composable(ROUTE_PENTEST) {
                                PentestScreen(
                                    prefillHost = pentestPrefillHost,
                                    onConsumePrefillHost = { viewModel.consumePentestPrefillHost() },
                                    remoteEndpoints = remoteEndpoints,
                                    onSaveRemoteEndpoints = { viewModel.saveRemoteEndpoints(it) }
                                )
                            }

                            composable(ROUTE_NETWORK_SCAN) {
                                NetworkScanScreen(
                                    onScanIpWithVt = { ip -> viewModel.scanIpWithVirusTotal(ip) },
                                    onInspectHostInPentest = { host ->
                                        viewModel.sendHostToPentest(host)
                                        navigateTo(ROUTE_PENTEST)
                                    }
                                )
                            }

                            composable(ROUTE_RADIO_SPY) {
                                RadioSpyScreen()
                            }
                        }
                    }
                }
            }
        }
    }

    if (showApiKeyDialog) {
        ApiKeyAndCacheDialog(
            preferences = preferences,
            onDismiss = { viewModel.dismissApiKeyDialog() },
            onSaveApiKey = { viewModel.saveVirusTotalApiKey(it) },
            onSelectCacheTtl = { viewModel.setCacheTtlHours(it) },
            onClearCache = { viewModel.clearVirusTotalCache() },
            onClearHistory = { viewModel.clearTrafficHistory() }
        )
    }
}

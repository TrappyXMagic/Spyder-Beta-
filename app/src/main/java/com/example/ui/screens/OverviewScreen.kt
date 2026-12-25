package com.example.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.HourlyTrafficBucketEntity
import com.example.data.local.TrafficLogEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.RiskLevel
import com.example.data.remote.ThreatReport
import com.example.telemetry.PermissionAuditStatus
import com.example.ui.TrendWindow
import com.example.ui.components.TrendLineChartCanvas
import com.example.ui.theme.MonocleGold
import com.example.ui.theme.SpyderAmber
import com.example.ui.theme.SpyderBgCharcoal
import com.example.ui.theme.SpyderCrimson
import com.example.ui.theme.SpyderCrimsonBg
import com.example.ui.theme.SpyderCyan
import com.example.ui.theme.SpyderEmerald
import com.example.ui.theme.SpyderEmeraldBg
import com.example.ui.theme.SpyderSurfaceContainer
import com.example.ui.theme.SpyderSurfaceDark
import com.example.ui.theme.SpyderSurfaceElevated
import com.example.ui.theme.SpyderSurfaceOutline
import com.example.ui.theme.SpyderTextMuted
import com.example.ui.theme.SpyderTextSecondary
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.ui.theme.SpyderOnBright
import com.example.ui.theme.SpyderOnCrimson
import com.example.ui.theme.SpyderTextWhite
import com.example.vpn.VpnInspectorState
import java.util.Date

@Composable
fun OverviewScreen(
    permissions: PermissionAuditStatus,
    vpnState: VpnInspectorState,
    preferences: UserPreferences,
    totalPackets: Long,
    uniqueDomains: Int,
    uniqueIps: Int,
    cachedThreats: List<ThreatReport>,
    trends: List<HourlyTrafficBucketEntity>,
    trendWindow: TrendWindow,
    recentLogs: List<TrafficLogEntity>,
    onToggleVpnInspector: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestVpnConsent: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenApiKeyDialog: () -> Unit,
    onSelectTrendWindow: (TrendWindow) -> Unit,
    onRunDiagnosticAudit: (String?) -> Unit,
    onScanDomain: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var probeInput by remember { mutableStateOf("") }
    val highRiskCount = cachedThreats.count { it.riskLevel == RiskLevel.HIGH_RISK }
    val totalCacheOps = preferences.cacheHitsCount + preferences.apiCallsCount
    val cacheHitPct = if (totalCacheOps > 0) (preferences.cacheHitsCount * 100) / totalCacheOps else 0

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Inspector Control Card with Spider Detective Banner
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SpyderSurfaceDark),
                    border = BorderStroke(
                        1.dp,
                        if (vpnState.isRunning) SpyderEmerald.copy(alpha = 0.6f) else SpyderSurfaceOutline
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(142.dp)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            SpyderCyan.copy(alpha = 0.22f),
                                            SpyderSurfaceDark,
                                            SpyderBgCharcoal
                                        ),
                                        center = Offset(220f, 120f),
                                        radius = 520f
                                    )
                                )
                        ) {
                            // Subtle neon-blue concentric cyber reticle behind the Spyder logo
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width * 0.16f, size.height * 0.48f)
                                drawCircle(
                                    color = SpyderCyan.copy(alpha = 0.20f),
                                    radius = size.height * 0.44f,
                                    center = center,
                                    style = Stroke(width = 1.5f)
                                )
                                drawCircle(
                                    color = SpyderCyan.copy(alpha = 0.11f),
                                    radius = size.height * 0.68f,
                                    center = center,
                                    style = Stroke(width = 1.1f)
                                )
                                drawLine(
                                    color = SpyderCyan.copy(alpha = 0.14f),
                                    start = Offset(0f, size.height * 0.48f),
                                    end = Offset(size.width, size.height * 0.48f),
                                    strokeWidth = 1f
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopStart)
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_spider_logo),
                                    contentDescription = "Spyder binary neon blue spider logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Column {
                                    Text(
                                        text = "SPYDER",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = SpyderTextWhite
                                    )
                                    Text(
                                        text = "01001110  NETWORK AUDIT  01010011",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SpyderCyan.copy(alpha = 0.72f)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (vpnState.isRunning) SpyderEmerald else SpyderAmber
                                                )
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (vpnState.isRunning) "PACKET INSPECTOR LIVE" else "INSPECTOR STANDBY",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (vpnState.isRunning) SpyderEmerald else SpyderAmber
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = vpnState.lastCapturedTarget?.let { "Last target: $it" }
                                            ?: "Inspect DNS, IPs & app telemetry",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SpyderTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = onToggleVpnInspector,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (vpnState.isRunning) SpyderCrimson else SpyderCyan
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.testTag("toggle_inspector_button")
                                ) {
                                    val btnInk = if (vpnState.isRunning) SpyderOnCrimson else SpyderOnBright
                                    Icon(
                                        imageVector = if (vpnState.isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = btnInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (vpnState.isRunning) "Stop" else "Start Audit",
                                        color = btnInk,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Live session telemetry counters
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MiniCounter("Packets", vpnState.packetsInspected.toString(), SpyderCyan)
                            MiniCounter("DNS Queries", vpnState.dnsQueriesLogged.toString(), SpyderTextWhite)
                            MiniCounter("Blocked", vpnState.blockedCount.toString(), SpyderCrimson)
                            MiniCounter(
                                "VT Key",
                                if (preferences.virusTotalApiKey.isNotBlank()) "READY" else "REQUIRED",
                                if (preferences.virusTotalApiKey.isNotBlank()) SpyderEmerald else MonocleGold
                            )
                        }
                    }
                }
            }

            // Permissions & VirusTotal Key Setup Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SpyderSurfaceContainer),
                    border = BorderStroke(1.dp, SpyderSurfaceOutline),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Audit Permissions & API Setup",
                            style = MaterialTheme.typography.titleMedium,
                            color = SpyderTextWhite
                        )
                        Text(
                            text = "Uses local VPN packet inspection and Usage Access for user & system app telemetry without invasive Accessibility Services.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SpyderTextMuted
                        )

                        PermissionRow(
                            title = "Usage Access (User & System Apps)",
                            subtitle = if (permissions.usageAccessGranted) "Granted — per-app network & usage telemetry active"
                            else "Required to attribute packets & NetworkStats per app",
                            granted = permissions.usageAccessGranted,
                            icon = Icons.Filled.VerifiedUser,
                            actionLabel = if (permissions.usageAccessGranted) "Granted" else "Grant",
                            testTag = "grant_usage_access_btn",
                            onClick = onRequestUsageAccess
                        )

                        PermissionRow(
                            title = "Local VPN Packet Inspection",
                            subtitle = if (permissions.vpnConsentGranted) "VPN profile authorized for DNS & IP capture"
                            else "Authorize local loopback VPN tunnel for packet inspection",
                            granted = permissions.vpnConsentGranted,
                            icon = Icons.Filled.Shield,
                            actionLabel = if (permissions.vpnConsentGranted) "Ready" else "Authorize",
                            testTag = "grant_vpn_btn",
                            onClick = onRequestVpnConsent
                        )

                        PermissionRow(
                            title = "Threat Alert Notifications",
                            subtitle = if (permissions.notificationsGranted) "Active for high-risk VirusTotal alerts"
                            else "Allow notifications for foreground audit & threat alerts",
                            granted = permissions.notificationsGranted,
                            icon = Icons.Filled.NotificationsActive,
                            actionLabel = if (permissions.notificationsGranted) "Allowed" else "Allow",
                            testTag = "grant_notifications_btn",
                            onClick = onRequestNotifications
                        )

                        PermissionRow(
                            title = "VirusTotal API v3 Key",
                            subtitle = if (preferences.virusTotalApiKey.isNotBlank())
                                "Configured (••••••••${preferences.virusTotalApiKey.takeLast(4)}) • Cache TTL ${preferences.cacheTtlHours}h"
                            else "Required to scan flagged domains, IPs, and files",
                            granted = preferences.virusTotalApiKey.isNotBlank(),
                            icon = Icons.Filled.VpnKey,
                            actionLabel = if (preferences.virusTotalApiKey.isNotBlank()) "Manage" else "Set Key",
                            testTag = "setup_vt_key_btn",
                            onClick = onOpenApiKeyDialog
                        )
                    }
                }
            }

            // KPI Grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Logged Events",
                        value = totalPackets.toString(),
                        accent = SpyderCyan,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Domains",
                        value = uniqueDomains.toString(),
                        accent = SpyderTextWhite,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Unique IPs",
                        value = uniqueIps.toString(),
                        accent = MonocleGold,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "High Risk",
                        value = highRiskCount.toString(),
                        accent = if (highRiskCount > 0) SpyderCrimson else SpyderEmerald,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Live DNS / Connectivity Diagnostic Probe
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SpyderSurfaceContainer),
                    border = BorderStroke(1.dp, SpyderSurfaceOutline),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Radar, null, tint = SpyderCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Live Network Resolver Probe",
                                style = MaterialTheme.typography.titleMedium,
                                color = SpyderTextWhite
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = probeInput,
                                onValueChange = { probeInput = it },
                                placeholder = {
                                    Text(
                                        "Optional host (e.g. dns.google)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SpyderTextMuted
                                    )
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SpyderCyan,
                                    unfocusedBorderColor = SpyderSurfaceOutline,
                                    focusedTextColor = SpyderTextWhite,
                                    unfocusedTextColor = SpyderTextWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("diagnostic_probe_input")
                            )
                            Button(
                                onClick = { onRunDiagnosticAudit(probeInput.ifBlank { null }) },
                                colors = ButtonDefaults.buttonColors(containerColor = SpyderSurfaceElevated),
                                border = BorderStroke(1.dp, SpyderCyan.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("run_diagnostic_probe_btn")
                            ) {
                                Icon(Icons.Filled.Search, null, tint = SpyderCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Probe", color = SpyderTextWhite)
                            }
                        }
                    }
                }
            }

            // Historical Trend Analysis Section
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SpyderSurfaceContainer),
                    border = BorderStroke(1.dp, SpyderSurfaceOutline),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Historical Traffic Trends",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SpyderTextWhite
                                )
                                Text(
                                    text = "API Cache Efficiency: $cacheHitPct% (${preferences.cacheHitsCount} hits)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SpyderEmerald
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TrendWindow.entries.forEach { win ->
                                    FilterChip(
                                        selected = trendWindow == win,
                                        onClick = { onSelectTrendWindow(win) },
                                        label = { Text(win.label, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SpyderCyan.copy(alpha = 0.25f),
                                            selectedLabelColor = SpyderCyan,
                                            labelColor = SpyderTextSecondary
                                        )
                                    )
                                }
                            }
                        }
                        TrendLineChartCanvas(buckets = trends)
                    }
                }
            }

            // Recent Packet Log Stream Header
            item {
                Text(
                    text = "Live Inspection Feed (${recentLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = SpyderTextWhite,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (recentLogs.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SpyderSurfaceContainer),
                        border = BorderStroke(1.dp, SpyderSurfaceOutline),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Security, null, tint = SpyderTextMuted, modifier = Modifier.size(30.dp))
                            Text(
                                text = "No packets logged yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = SpyderTextWhite
                            )
                            Text(
                                text = "Tap Start Audit above to capture live DNS queries and IP resolutions across user and system apps.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SpyderTextMuted
                            )
                        }
                    }
                }
            } else {
                items(recentLogs.take(25), key = { it.id }) { log ->
                    TrafficLogRow(log = log, onScanDomain = onScanDomain)
                }
            }
        }
    }
}

@Composable
private fun MiniCounter(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = SpyderTextMuted)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun KpiCard(title: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = SpyderSurfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SpyderSurfaceOutline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                maxLines = 1
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = SpyderTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    icon: ImageVector,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = SpyderBgCharcoal.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (granted) SpyderEmerald.copy(alpha = 0.45f) else SpyderSurfaceOutline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) SpyderEmerald else MonocleGold,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = SpyderTextWhite)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SpyderTextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, if (granted) SpyderEmerald else MonocleGold),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag(testTag)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) SpyderEmerald else MonocleGold
                )
            }
        }
    }
}

@Composable
private fun TrafficLogRow(
    log: TrafficLogEntity,
    onScanDomain: (String) -> Unit
) {
    val timeText = remember(log.timestamp) {
        DateFormat.format("HH:mm:ss", Date(log.timestamp)).toString()
    }
    val isBlocked = log.actionTaken == "BLOCKED"
    Surface(
        color = if (isBlocked) SpyderCrimsonBg.copy(alpha = 0.7f) else SpyderSurfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (isBlocked) SpyderCrimson.copy(alpha = 0.65f) else SpyderSurfaceOutline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (log.isSystemApp) SpyderSurfaceElevated else SpyderEmeraldBg,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (log.isSystemApp) "SYS" else "APP",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (log.isSystemApp) SpyderTextSecondary else SpyderEmerald,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = log.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = SpyderTextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${log.domain ?: log.ipAddress} → ${log.ipAddress}:${log.port}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SpyderCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$timeText • ${log.protocol} • ${log.actionTaken}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isBlocked) SpyderCrimson else SpyderTextMuted
                )
            }
            if (!log.domain.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { onScanDomain(log.domain) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    border = BorderStroke(1.dp, SpyderSurfaceOutline),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("VT", style = MaterialTheme.typography.labelSmall, color = SpyderTextWhite)
                }
            }
        }
    }
}

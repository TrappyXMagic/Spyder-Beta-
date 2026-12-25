package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppTrafficSummaryRow
import com.example.data.local.DomainWithThreatStatus
import com.example.data.local.FirewallRuleEntity
import com.example.data.local.IpWithThreatStatus
import com.example.data.local.UserPreferences
import com.example.data.remote.RiskLevel
import com.example.data.remote.ThreatReport
import com.example.data.remote.ThreatTargetType
import com.example.firewall.FirewallPreset
import com.example.telemetry.AppNetworkInventoryItem
import com.example.ui.theme.SpyderCyan
import com.example.ui.theme.SpyderOnBright
import com.example.ui.theme.SpyderSurfaceContainer
import com.example.ui.theme.SpyderTextSecondary
import com.example.vpn.VpnInspectorState

enum class TrafficSubTab(val label: String, val icon: ImageVector) {
    DOMAINS("Domains", Icons.Filled.Language),
    IPS("IPs", Icons.Filled.Dns),
    FIREWALL("Firewall", Icons.Filled.Shield),
    APPS("Apps & Lab", Icons.Filled.Apps),
    THREATS("Threats", Icons.Filled.Security)
}

@Composable
fun YourTrafficScreen(
    activeSubTab: TrafficSubTab,
    onSelectSubTab: (TrafficSubTab) -> Unit,
    domains: List<DomainWithThreatStatus>,
    ips: List<IpWithThreatStatus>,
    installedApps: List<AppNetworkInventoryItem>,
    isLoadingApps: Boolean,
    appTrafficSummaries: List<AppTrafficSummaryRow>,
    firewallRules: List<FirewallRuleEntity>,
    preferences: UserPreferences,
    vpnState: VpnInspectorState,
    activeThreat: ThreatReport?,
    allThreats: List<ThreatReport>,
    scanningTarget: String?,
    exportedConfigJson: String?,
    onToggleVpnInspector: () -> Unit,
    onScanDomain: (String, Boolean) -> Unit,
    onScanIp: (String, Boolean) -> Unit,
    onToggleBlockDomain: (String) -> Unit,
    onToggleBlockIp: (String) -> Unit,
    onTogglePreset: (FirewallPreset, Boolean) -> Unit,
    onRefreshApps: () -> Unit,
    onScanFileHash: (String, Boolean) -> Unit,
    onScanFileUri: (Uri, String) -> Unit,
    onSelectThreat: (ThreatReport) -> Unit,
    onStageFirewallRule: (target: String, targetType: String, reason: String) -> Unit,
    onToggleFirewallRule: (Long, Boolean) -> Unit,
    onDeleteFirewallRule: (Long) -> Unit,
    onSetFirewallEnforcement: (Boolean) -> Unit,
    onExportFirewallConfig: () -> Unit,
    onDismissExportedConfig: () -> Unit,
    onImportFirewallConfig: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val highRiskCount = remember(allThreats) {
        allThreats.count { it.riskLevel == RiskLevel.HIGH_RISK }
    }
    val blockedDomains = remember(firewallRules) {
        firewallRules
            .filter { it.enabled && it.action == "BLOCK" && it.targetType == "DOMAIN" }
            .map { it.target.lowercase().trim() }
            .toSet()
    }
    val blockedIps = remember(firewallRules) {
        firewallRules
            .filter { it.enabled && it.action == "BLOCK" && it.targetType == "IP" }
            .map { it.target.trim() }
            .toSet()
    }
    val activeRuleCount = remember(firewallRules) {
        firewallRules.count { it.enabled && it.action == "BLOCK" }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(TrafficSubTab.entries) { tab ->
                val selected = activeSubTab == tab
                val countSuffix = when (tab) {
                    TrafficSubTab.DOMAINS -> if (domains.isNotEmpty()) " (${domains.size})" else ""
                    TrafficSubTab.IPS -> if (ips.isNotEmpty()) " (${ips.size})" else ""
                    TrafficSubTab.FIREWALL -> if (activeRuleCount > 0) " ($activeRuleCount)" else ""
                    TrafficSubTab.THREATS -> if (highRiskCount > 0) " ($highRiskCount!)" else ""
                    TrafficSubTab.APPS -> ""
                }
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSubTab(tab) },
                    leadingIcon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = if (selected) SpyderOnBright else SpyderCyan
                        )
                    },
                    label = {
                        Text(
                            text = "${tab.label}$countSuffix",
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SpyderSurfaceContainer,
                        selectedContainerColor = SpyderCyan,
                        selectedLabelColor = SpyderOnBright,
                        labelColor = SpyderTextSecondary
                    ),
                    modifier = Modifier.testTag("traffic_subtab_${tab.name.lowercase()}")
                )
            }
        }

        when (activeSubTab) {
            TrafficSubTab.DOMAINS -> TopDomainsScreen(
                domains = domains,
                blockedDomains = blockedDomains,
                scanningTarget = scanningTarget,
                onScanDomain = { onScanDomain(it, false) },
                onToggleBlockDomain = onToggleBlockDomain,
                modifier = Modifier.weight(1f)
            )
            TrafficSubTab.IPS -> TopIpsScreen(
                ips = ips,
                blockedIps = blockedIps,
                scanningTarget = scanningTarget,
                onScanIp = { onScanIp(it, false) },
                onToggleBlockIp = onToggleBlockIp,
                modifier = Modifier.weight(1f)
            )
            TrafficSubTab.FIREWALL -> FirewallScreen(
                firewallRules = firewallRules,
                preferences = preferences,
                vpnState = vpnState,
                exportedConfigJson = exportedConfigJson,
                onToggleVpnInspector = onToggleVpnInspector,
                onStageFirewallRule = onStageFirewallRule,
                onTogglePreset = onTogglePreset,
                onToggleFirewallRule = onToggleFirewallRule,
                onDeleteFirewallRule = onDeleteFirewallRule,
                onSetFirewallEnforcement = onSetFirewallEnforcement,
                onExportFirewallConfig = onExportFirewallConfig,
                onDismissExportedConfig = onDismissExportedConfig,
                onImportFirewallConfig = onImportFirewallConfig,
                modifier = Modifier.weight(1f)
            )
            TrafficSubTab.APPS -> AppsAndLabScreen(
                installedApps = installedApps,
                isLoadingApps = isLoadingApps,
                appTrafficSummaries = appTrafficSummaries,
                firewallRules = firewallRules,
                preferences = preferences,
                scanningTarget = scanningTarget,
                exportedConfigJson = exportedConfigJson,
                onRefreshApps = onRefreshApps,
                onScanFileHash = { onScanFileHash(it, false) },
                onScanFileUri = onScanFileUri,
                onStageFirewallRule = onStageFirewallRule,
                onToggleFirewallRule = onToggleFirewallRule,
                onDeleteFirewallRule = onDeleteFirewallRule,
                onSetFirewallEnforcement = onSetFirewallEnforcement,
                onExportFirewallConfig = onExportFirewallConfig,
                onDismissExportedConfig = onDismissExportedConfig,
                onImportFirewallConfig = onImportFirewallConfig,
                modifier = Modifier.weight(1f)
            )
            TrafficSubTab.THREATS -> ThreatDashboardScreen(
                activeReport = activeThreat,
                allReports = allThreats,
                firewallRules = firewallRules,
                scanningTarget = scanningTarget,
                onSelectReport = onSelectThreat,
                onManualScanDomain = { onScanDomain(it, false) },
                onManualScanIp = { onScanIp(it, false) },
                onForceRefreshReport = { report ->
                    when (report.targetType) {
                        ThreatTargetType.DOMAIN -> onScanDomain(report.targetValue, true)
                        ThreatTargetType.IP -> onScanIp(report.targetValue, true)
                        ThreatTargetType.FILE -> onScanFileHash(report.cacheKey.removePrefix("file:"), true)
                    }
                },
                onStageFirewallBlock = onStageFirewallRule,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

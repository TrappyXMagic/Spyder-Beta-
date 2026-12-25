package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.MailLock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FirewallRuleEntity
import com.example.data.local.UserPreferences
import com.example.firewall.FirewallPreset
import com.example.firewall.FirewallPresets
import com.example.ui.theme.MonocleGold
import com.example.ui.theme.SpyderAmber
import com.example.ui.theme.SpyderBgCharcoal
import com.example.ui.theme.SpyderCrimson
import com.example.ui.theme.SpyderCrimsonBg
import com.example.ui.theme.SpyderCyan
import com.example.ui.theme.SpyderCyanBg
import com.example.ui.theme.SpyderEmerald
import com.example.ui.theme.SpyderOnBright
import com.example.ui.theme.SpyderOnCrimson
import com.example.ui.theme.SpyderSurfaceContainer
import com.example.ui.theme.SpyderSurfaceDark
import com.example.ui.theme.SpyderSurfaceElevated
import com.example.ui.theme.SpyderSurfaceOutline
import com.example.ui.theme.SpyderTextMuted
import com.example.ui.theme.SpyderTextSecondary
import com.example.ui.theme.SpyderTextWhite
import com.example.vpn.VpnInspectorState

private enum class RuleListFilter(val label: String) {
    ALL("All"),
    DOMAINS("Domains"),
    IPS("IPs"),
    PORTS("Ports"),
    PRESETS("Presets")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FirewallScreen(
    firewallRules: List<FirewallRuleEntity>,
    preferences: UserPreferences,
    vpnState: VpnInspectorState,
    exportedConfigJson: String?,
    onToggleVpnInspector: () -> Unit,
    onStageFirewallRule: (target: String, targetType: String, reason: String) -> Unit,
    onTogglePreset: (FirewallPreset, Boolean) -> Unit,
    onToggleFirewallRule: (Long, Boolean) -> Unit,
    onDeleteFirewallRule: (Long) -> Unit,
    onSetFirewallEnforcement: (Boolean) -> Unit,
    onExportFirewallConfig: () -> Unit,
    onDismissExportedConfig: () -> Unit,
    onImportFirewallConfig: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var newRuleTarget by remember { mutableStateOf("") }
    var newRuleReason by remember { mutableStateOf("") }
    var newRuleType by remember { mutableStateOf("DOMAIN") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var ruleFilter by remember { mutableStateOf(RuleListFilter.ALL) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonInput by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose { focusManager.clearFocus(force = true) }
    }

    val enabledPresetSources = remember(firewallRules) {
        firewallRules
            .filter { it.enabled && it.action == "BLOCK" && it.source.startsWith(FirewallPresets.SOURCE_PREFIX) }
            .map { it.source }
            .toSet()
    }

    val activeDomainCount = remember(firewallRules) {
        firewallRules.count { it.enabled && it.action == "BLOCK" && it.targetType == "DOMAIN" }
    }
    val activeIpCount = remember(firewallRules) {
        firewallRules.count { it.enabled && it.action == "BLOCK" && it.targetType == "IP" }
    }
    val activePortRuleCount = remember(firewallRules) {
        firewallRules.count { it.enabled && it.action == "BLOCK" && it.targetType == "PORT" }
    }

    val filteredRules = remember(firewallRules, ruleFilter) {
        firewallRules.filter { rule ->
            when (ruleFilter) {
                RuleListFilter.ALL -> true
                RuleListFilter.DOMAINS -> rule.targetType == "DOMAIN"
                RuleListFilter.IPS -> rule.targetType == "IP"
                RuleListFilter.PORTS -> rule.targetType == "PORT"
                RuleListFilter.PRESETS -> rule.source.startsWith(FirewallPresets.SOURCE_PREFIX)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Enforcement Status & Controls
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SpyderSurfaceDark),
                    border = BorderStroke(
                        1.dp,
                        if (preferences.firewallEnforceMode) SpyderCrimson else SpyderCyan.copy(alpha = 0.45f)
                    ),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Shield,
                                        null,
                                        tint = if (preferences.firewallEnforceMode) SpyderCrimson else SpyderCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Spyder Firewall",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = SpyderTextWhite
                                    )
                                }
                                Text(
                                    text = if (preferences.firewallEnforceMode)
                                        "ACTIVE ENFORCEMENT: Dropping blocked domains, IPs & ports"
                                    else "AUDIT MODE: Rules are logged only; toggle to block live traffic",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (preferences.firewallEnforceMode) SpyderCrimson else SpyderTextMuted
                                )
                            }
                            Switch(
                                checked = preferences.firewallEnforceMode,
                                onCheckedChange = onSetFirewallEnforcement,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = SpyderOnCrimson,
                                    checkedTrackColor = SpyderCrimson
                                ),
                                modifier = Modifier.testTag("firewall_enforce_switch")
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FirewallStatChip("Domains", activeDomainCount.toString(), SpyderCyan)
                            FirewallStatChip("IPs", activeIpCount.toString(), SpyderCyan)
                            FirewallStatChip("Port Rules", activePortRuleCount.toString(), SpyderAmber)
                            FirewallStatChip("Blocked", vpnState.blockedCount.toString(), SpyderCrimson)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (vpnState.isRunning) "Packet Inspector: RUNNING" else "Packet Inspector: STOPPED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (vpnState.isRunning) SpyderEmerald else SpyderAmber,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = onToggleVpnInspector,
                                border = BorderStroke(
                                    1.dp,
                                    if (vpnState.isRunning) SpyderCrimson else SpyderEmerald
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("firewall_toggle_vpn_btn")
                            ) {
                                Text(
                                    text = if (vpnState.isRunning) "Stop VPN" else "Start VPN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (vpnState.isRunning) SpyderCrimson else SpyderEmerald
                                )
                            }
                        }

                        Text(
                            text = "Local Android VPN mode actively enforces DNS domain sinkholing, /32 IPv4 blocking (TCP RST), and port-rule evaluation without disrupting unrelated browsing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SpyderTextMuted
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExportFirewallConfig,
                                border = BorderStroke(1.dp, SpyderCyan.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_firewall_json_btn")
                            ) {
                                Icon(Icons.Filled.Code, null, tint = SpyderCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export JSON", color = SpyderTextWhite)
                            }
                            OutlinedButton(
                                onClick = { showImportDialog = true },
                                border = BorderStroke(1.dp, MonocleGold.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_firewall_json_btn")
                            ) {
                                Icon(Icons.Filled.Add, null, tint = MonocleGold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import JSON", color = SpyderTextWhite)
                            }
                        }
                    }
                }
            }

            // 2. Manual Rule Builder (Domain / IP / Port or Range)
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Block, null, tint = SpyderCrimson, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Manual Block Rule",
                                style = MaterialTheme.typography.titleMedium,
                                color = SpyderTextWhite
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("DOMAIN" to "Domain", "IP" to "IP Address", "PORT" to "Port / Range").forEach { (type, label) ->
                                val selected = newRuleType == type
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        newRuleType = type
                                        validationError = null
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = SpyderSurfaceElevated,
                                        selectedContainerColor = SpyderCyan,
                                        selectedLabelColor = SpyderOnBright,
                                        labelColor = SpyderTextSecondary
                                    ),
                                    modifier = Modifier.testTag("fw_manual_type_${type.lowercase()}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = newRuleTarget,
                            onValueChange = {
                                newRuleTarget = it
                                validationError = null
                            },
                            label = {
                                Text(
                                    when (newRuleType) {
                                        "DOMAIN" -> "Domain to block"
                                        "IP" -> "IPv4 / IPv6 address"
                                        else -> "Port, comma list, or range"
                                    }
                                )
                            },
                            placeholder = {
                                Text(
                                    when (newRuleType) {
                                        "DOMAIN" -> "e.g. tracker.example.com"
                                        "IP" -> "e.g. 203.0.113.5"
                                        else -> "e.g. 22 or 22,23,445 or 5900-5903"
                                    },
                                    color = SpyderTextMuted
                                )
                            },
                            isError = validationError != null,
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SpyderCrimson,
                                unfocusedBorderColor = SpyderSurfaceOutline,
                                focusedTextColor = SpyderTextWhite,
                                unfocusedTextColor = SpyderTextWhite,
                                focusedLabelColor = SpyderCyan,
                                unfocusedLabelColor = SpyderTextMuted
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fw_manual_target_input")
                        )

                        OutlinedTextField(
                            value = newRuleReason,
                            onValueChange = { newRuleReason = it },
                            label = { Text("Reason (optional)") },
                            placeholder = { Text("e.g. Block unauthorized remote access", color = SpyderTextMuted) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SpyderCyan,
                                unfocusedBorderColor = SpyderSurfaceOutline,
                                focusedTextColor = SpyderTextWhite,
                                unfocusedTextColor = SpyderTextWhite,
                                focusedLabelColor = SpyderCyan,
                                unfocusedLabelColor = SpyderTextMuted
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fw_manual_reason_input")
                        )

                        validationError?.let { err ->
                            Text(text = err, style = MaterialTheme.typography.bodySmall, color = SpyderCrimson)
                        }

                        Button(
                            onClick = {
                                val (cleanTarget, error) = FirewallPresets.validateTarget(newRuleTarget, newRuleType)
                                if (error != null || cleanTarget == null) {
                                    validationError = error ?: "Invalid target."
                                } else {
                                    focusManager.clearFocus(force = true)
                                    val reason = newRuleReason.trim().ifBlank {
                                        when (newRuleType) {
                                            "PORT" -> "Manual port block"
                                            "IP" -> "Manual IP block"
                                            else -> "Manual domain block"
                                        }
                                    }
                                    onStageFirewallRule(cleanTarget, newRuleType, reason)
                                    newRuleTarget = ""
                                    newRuleReason = ""
                                    validationError = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SpyderCrimson),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fw_manual_block_btn")
                        ) {
                            Icon(Icons.Filled.Block, null, tint = SpyderOnCrimson, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (newRuleType) {
                                    "PORT" -> "Block Port(s)"
                                    "IP" -> "Block IP Address"
                                    else -> "Block Domain"
                                },
                                color = SpyderOnCrimson,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. Preset Port Block Profiles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Preset Port Block Lists",
                        style = MaterialTheme.typography.titleMedium,
                        color = SpyderTextWhite
                    )
                    Text(
                        text = "One-tap profiles to block groups of SSH/FTP transfer, casting, trojan, spyware, P2P, or legacy plaintext ports.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SpyderTextMuted
                    )
                }
            }

            items(FirewallPresets.ALL, key = { it.id }) { preset ->
                val isEnabled = enabledPresetSources.contains(FirewallPresets.sourceKey(preset))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isEnabled) SpyderCrimsonBg.copy(alpha = 0.55f) else SpyderSurfaceContainer
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isEnabled) SpyderCrimson.copy(alpha = 0.75f) else SpyderSurfaceOutline
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("fw_preset_card_${preset.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = if (isEnabled) SpyderCrimson.copy(alpha = 0.25f) else SpyderCyanBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = iconForPreset(preset.category),
                                        contentDescription = preset.title,
                                        tint = if (isEnabled) SpyderCrimson else SpyderCyan,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = SpyderTextWhite,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        color = SpyderSurfaceElevated,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = preset.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isEnabled) SpyderCrimson else SpyderCyan,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = preset.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SpyderTextSecondary
                                )
                            }
                            Switch(
                                checked = isEnabled,
                                onCheckedChange = { checked -> onTogglePreset(preset, checked) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = SpyderOnCrimson,
                                    checkedTrackColor = SpyderCrimson
                                ),
                                modifier = Modifier.testTag("fw_preset_switch_${preset.id}")
                            )
                        }

                        Surface(
                            color = SpyderBgCharcoal,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SpyderSurfaceOutline)
                        ) {
                            Text(
                                text = "Ports: ${preset.portSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isEnabled) SpyderCrimson else SpyderCyan,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 4. Active & Staged Rules List
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Active & Staged Rules (${firewallRules.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = SpyderTextWhite
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RuleListFilter.entries) { f ->
                            val selected = ruleFilter == f
                            FilterChip(
                                selected = selected,
                                onClick = { ruleFilter = f },
                                label = { Text(f.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SpyderSurfaceContainer,
                                    selectedContainerColor = SpyderCyan.copy(alpha = 0.25f),
                                    selectedLabelColor = SpyderCyan,
                                    labelColor = SpyderTextSecondary
                                )
                            )
                        }
                    }
                }
            }

            if (filteredRules.isEmpty()) {
                item {
                    Surface(
                        color = SpyderSurfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SpyderSurfaceOutline)
                    ) {
                        Text(
                            text = "No matching firewall rules yet. Tap Block next to any domain/IP in Your Traffic, add a manual target above, or enable a preset port block list.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SpyderTextMuted,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                }
            } else {
                items(filteredRules, key = { it.id }) { rule ->
                    Surface(
                        color = if (rule.enabled) SpyderCrimsonBg.copy(alpha = 0.5f) else SpyderSurfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (rule.enabled) SpyderCrimson.copy(alpha = 0.65f) else SpyderSurfaceOutline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = if (rule.targetType == "PORT") SpyderAmber.copy(alpha = 0.2f) else SpyderCyanBg,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = rule.targetType,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (rule.targetType == "PORT") SpyderAmber else SpyderCyan,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = rule.target,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SpyderTextWhite,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Text(
                                    text = "${rule.reason} • ${rule.source.removePrefix(FirewallPresets.SOURCE_PREFIX)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SpyderTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onToggleFirewallRule(rule.id, it) }
                                )
                                IconButton(onClick = { onDeleteFirewallRule(rule.id) }) {
                                    Icon(Icons.Filled.Delete, "Delete firewall rule", tint = SpyderTextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (exportedConfigJson != null) {
        AlertDialog(
            onDismissRequest = onDismissExportedConfig,
            containerColor = SpyderSurfaceDark,
            titleContentColor = SpyderTextWhite,
            title = { Text("Firewall Config API JSON", style = MaterialTheme.typography.titleLarge) },
            text = {
                Surface(
                    color = SpyderBgCharcoal,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SpyderSurfaceOutline),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = exportedConfigJson,
                        style = MaterialTheme.typography.labelSmall,
                        color = SpyderCyan,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissExportedConfig) {
                    Text("Close", color = SpyderTextWhite)
                }
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = SpyderSurfaceDark,
            titleContentColor = SpyderTextWhite,
            title = { Text("Import Firewall Config JSON", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = importJsonInput,
                    onValueChange = { importJsonInput = it },
                    placeholder = { Text("Paste FirewallConfigPayload JSON…", color = SpyderTextMuted) },
                    minLines = 5,
                    maxLines = 9,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MonocleGold,
                        unfocusedBorderColor = SpyderSurfaceOutline,
                        focusedTextColor = SpyderTextWhite,
                        unfocusedTextColor = SpyderTextWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportFirewallConfig(importJsonInput)
                        showImportDialog = false
                        importJsonInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SpyderCyan)
                ) {
                    Text("Apply Rules", color = SpyderOnBright, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel", color = SpyderTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun FirewallStatChip(label: String, value: String, accent: androidx.compose.ui.graphics.Color) {
    Surface(
        color = SpyderSurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun iconForPreset(category: String): ImageVector = when (category) {
    "TRANSFER" -> Icons.Filled.FolderZip
    "CASTING" -> Icons.Filled.Cast
    "TROJAN" -> Icons.Filled.BugReport
    "SPYWARE" -> Icons.Filled.VisibilityOff
    "P2P" -> Icons.Filled.SyncAlt
    "LEGACY" -> Icons.Filled.MailLock
    else -> Icons.Filled.Public
}

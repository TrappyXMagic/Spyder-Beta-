package com.example.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FirewallRuleEntity
import com.example.data.remote.RiskLevel
import com.example.data.remote.ThreatReport
import com.example.data.remote.ThreatTargetType
import com.example.ui.components.DetectionStackedBar
import com.example.ui.components.RiskStatusPill
import com.example.ui.components.SeverityGaugeCanvas
import com.example.ui.theme.MonocleGold
import com.example.ui.theme.SpyderAmber
import com.example.ui.theme.SpyderAmberBg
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
import com.example.ui.theme.SpyderOnBright
import com.example.ui.theme.SpyderOnCrimson
import com.example.ui.theme.SpyderTextMuted
import com.example.ui.theme.SpyderTextSecondary
import com.example.ui.theme.SpyderTextWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThreatDashboardScreen(
    activeReport: ThreatReport?,
    allReports: List<ThreatReport>,
    firewallRules: List<FirewallRuleEntity>,
    scanningTarget: String?,
    onSelectReport: (ThreatReport) -> Unit,
    onManualScanDomain: (String) -> Unit,
    onManualScanIp: (String) -> Unit,
    onForceRefreshReport: (ThreatReport) -> Unit,
    onStageFirewallBlock: (target: String, targetType: String, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetInput by remember { mutableStateOf("") }
    val ipv4Regex = remember { Regex("""^\d{1,3}(\.\d{1,3}){3}$""") }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Manual Target Lookup Card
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
                            text = "VirusTotal Threat Intelligence",
                            style = MaterialTheme.typography.headlineSmall,
                            color = SpyderTextWhite
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = targetInput,
                                onValueChange = { targetInput = it },
                                placeholder = {
                                    Text("Enter domain or IPv4 to inspect…", color = SpyderTextMuted)
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MonocleGold,
                                    unfocusedBorderColor = SpyderSurfaceOutline,
                                    focusedTextColor = SpyderTextWhite,
                                    unfocusedTextColor = SpyderTextWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vt_manual_target_input")
                            )
                            Button(
                                onClick = {
                                    val trimmed = targetInput.trim()
                                    if (trimmed.isNotBlank()) {
                                        if (ipv4Regex.matches(trimmed)) {
                                            onManualScanIp(trimmed)
                                        } else {
                                            onManualScanDomain(trimmed)
                                        }
                                    }
                                },
                                enabled = scanningTarget == null && targetInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = SpyderCyan),
                                modifier = Modifier.testTag("vt_manual_scan_btn")
                            ) {
                                if (scanningTarget != null) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = SpyderOnBright
                                    )
                                } else {
                                    Text("Scan", color = SpyderOnBright, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (activeReport == null) {
                item {
                    Surface(
                        color = SpyderSurfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SpyderSurfaceOutline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Security, null, tint = MonocleGold, modifier = Modifier.size(36.dp))
                            Text(
                                text = "No VirusTotal Reports Cached Yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = SpyderTextWhite
                            )
                            Text(
                                text = "Tap the VT Scan button next to any domain or IP in the Top 100 reports, or enter a target above to visualize severity scores and vendor detections.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SpyderTextMuted
                            )
                        }
                    }
                }
            } else {
                // Active Threat Intelligence Detail Card
                item {
                    val (alertTitle, alertAccent, alertBg, alertIcon) = when (activeReport.riskLevel) {
                        RiskLevel.HIGH_RISK -> Quad(
                            "HIGH-RISK THREAT DETECTED",
                            SpyderCrimson,
                            SpyderCrimsonBg,
                            Icons.Filled.Dangerous
                        )
                        RiskLevel.SUSPICIOUS -> Quad(
                            "SUSPICIOUS ACTIVITY FLAGGED",
                            SpyderAmber,
                            SpyderAmberBg,
                            Icons.Filled.Warning
                        )
                        RiskLevel.CLEAN -> Quad(
                            "NO MALICIOUS DETECTIONS",
                            SpyderEmerald,
                            SpyderEmeraldBg,
                            Icons.Filled.CheckCircle
                        )
                    }

                    val alreadyStaged = firewallRules.any {
                        it.target.equals(activeReport.targetValue, ignoreCase = true) && it.enabled
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = SpyderSurfaceDark),
                        border = BorderStroke(1.5.dp, alertAccent.copy(alpha = 0.75f)),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Color-coded alert header
                            Surface(
                                color = alertBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, alertAccent.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(alertIcon, null, tint = alertAccent, modifier = Modifier.size(20.dp))
                                        Text(
                                            text = alertTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = alertAccent
                                        )
                                    }
                                    Text(
                                        text = if (activeReport.fromCache) "CACHED" else "LIVE API",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SpyderCyan
                                    )
                                }
                            }

                            // Gauge + Target Info
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                SeverityGaugeCanvas(
                                    score = activeReport.severityScore,
                                    riskLevel = activeReport.riskLevel
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = activeReport.targetType.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MonocleGold
                                    )
                                    Text(
                                        text = activeReport.targetValue,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SpyderTextWhite,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${activeReport.maliciousCount} malicious • ${activeReport.suspiciousCount} suspicious • ${activeReport.harmlessCount} clean",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SpyderTextSecondary
                                    )
                                    val cachedAgo = DateUtils.getRelativeTimeSpanString(
                                        activeReport.cachedAtTimestamp,
                                        System.currentTimeMillis(),
                                        DateUtils.MINUTE_IN_MILLIS
                                    )
                                    Text(
                                        text = "Checked $cachedAgo",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SpyderTextMuted
                                    )
                                }
                            }

                            // Detection Breakdown Stacked Bar
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Vendor Consensus Ratio",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SpyderTextWhite
                                )
                                DetectionStackedBar(
                                    malicious = activeReport.maliciousCount,
                                    suspicious = activeReport.suspiciousCount,
                                    harmless = activeReport.harmlessCount,
                                    undetected = activeReport.undetectedCount
                                )
                            }

                            // Network / Attribution Metadata Chips
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeReport.asOwner?.let { MetaTag("ASN Owner", it) }
                                activeReport.country?.let { MetaTag("Country", it) }
                                activeReport.registrar?.let { MetaTag("Registrar", it) }
                                MetaTag("Reputation", activeReport.reputation.toString())
                                activeReport.categories.take(3).forEach { cat ->
                                    MetaTag("Category", cat)
                                }
                            }

                            // Actions: Force Refresh + Stage Firewall Block Rule
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onForceRefreshReport(activeReport) },
                                    enabled = scanningTarget == null,
                                    border = BorderStroke(1.dp, SpyderCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("force_refresh_vt_btn")
                                ) {
                                    Icon(Icons.Filled.Refresh, null, tint = SpyderCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Refresh Live", color = SpyderTextWhite)
                                }

                                if (activeReport.targetType != ThreatTargetType.FILE) {
                                    Button(
                                        onClick = {
                                            onStageFirewallBlock(
                                                activeReport.targetValue,
                                                activeReport.targetType.name,
                                                "VT Score ${activeReport.severityScore} (${activeReport.maliciousCount} malicious)"
                                            )
                                        },
                                        enabled = !alreadyStaged,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (alreadyStaged) SpyderSurfaceElevated else SpyderCrimson
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("stage_firewall_rule_btn")
                                    ) {
                                        Icon(
                                            Icons.Filled.Block,
                                            null,
                                            tint = if (alreadyStaged) SpyderTextWhite else SpyderOnCrimson,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (alreadyStaged) "Rule Staged" else "Stage Block",
                                            color = if (alreadyStaged) SpyderTextWhite else SpyderOnCrimson
                                        )
                                    }
                                }
                            }

                            // Detailed Engine Breakdown
                            if (activeReport.engineDetections.isNotEmpty()) {
                                Text(
                                    text = "Engine Threat Breakdown",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SpyderTextWhite
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    activeReport.engineDetections.take(18).forEach { engine ->
                                        val engColor = when (engine.category) {
                                            "malicious" -> SpyderCrimson
                                            "suspicious" -> SpyderAmber
                                            "harmless" -> SpyderEmerald
                                            else -> SpyderTextMuted
                                        }
                                        Surface(
                                            color = SpyderBgCharcoal.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, SpyderSurfaceOutline)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = engine.vendor,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = SpyderTextWhite,
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = engine.result,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = engColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Cached Threat History List
            if (allReports.isNotEmpty()) {
                item {
                    Text(
                        text = "Cached Threat History (${allReports.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = SpyderTextWhite
                    )
                }
                items(allReports, key = { it.cacheKey }) { report ->
                    val isSelected = activeReport?.cacheKey == report.cacheKey
                    Surface(
                        color = if (isSelected) SpyderSurfaceElevated else SpyderSurfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MonocleGold else SpyderSurfaceOutline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectReport(report) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = report.targetValue,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SpyderTextWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${report.targetType.name} • ${report.maliciousCount} malicious / ${report.suspiciousCount} suspicious",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SpyderTextMuted
                                )
                            }
                            RiskStatusPill(
                                riskLevel = report.riskLevel.name,
                                severityScore = report.severityScore
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaTag(label: String, value: String) {
    Surface(
        color = SpyderSurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, SpyderSurfaceOutline)
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.bodySmall,
            color = SpyderTextSecondary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

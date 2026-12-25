package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DomainWithThreatStatus
import com.example.data.local.IpWithThreatStatus
import com.example.data.remote.RiskLevel
import com.example.ui.components.BlockCompactButton
import com.example.ui.components.RiskStatusPill
import com.example.ui.components.VtScanCompactButton
import com.example.ui.theme.MonocleGold
import com.example.ui.theme.SpyderCrimson
import com.example.ui.theme.SpyderCrimsonBg
import com.example.ui.theme.SpyderCyan
import com.example.ui.theme.SpyderEmerald
import com.example.ui.theme.SpyderEmeraldBg
import com.example.ui.theme.SpyderSurfaceContainer
import com.example.ui.theme.SpyderSurfaceElevated
import com.example.ui.theme.SpyderSurfaceOutline
import com.example.ui.theme.SpyderTextMuted
import com.example.ui.theme.SpyderTextSecondary
import com.example.ui.theme.SpyderTextWhite

private enum class ReportFilter(val label: String) {
    ALL("All"),
    USER("User Apps"),
    SYSTEM("System Apps"),
    RISKY("Flagged")
}

@Composable
fun TopDomainsScreen(
    domains: List<DomainWithThreatStatus>,
    blockedDomains: Set<String>,
    scanningTarget: String?,
    onScanDomain: (String) -> Unit,
    onToggleBlockDomain: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ReportFilter.ALL) }

    val filtered = remember(domains, query, filter) {
        domains.filter { row ->
            val matchesQuery = query.isBlank() ||
                row.domain.contains(query, ignoreCase = true) ||
                row.lastAppName.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                ReportFilter.ALL -> true
                ReportFilter.USER -> !row.lastIsSystemApp
                ReportFilter.SYSTEM -> row.lastIsSystemApp
                ReportFilter.RISKY -> row.riskLevel == RiskLevel.HIGH_RISK.name ||
                    row.riskLevel == RiskLevel.SUSPICIOUS.name
            }
            matchesQuery && matchesFilter
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ReportHeader(
                    title = "Top 100 Most Visited Domains",
                    subtitle = "Sorted highest to lowest visit count • Scan with VT or Block any domain",
                    query = query,
                    onQueryChange = { query = it },
                    selectedFilter = filter,
                    onFilterSelected = { filter = it },
                    searchTag = "top_domains_search_input"
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyReportCard(
                        icon = Icons.Filled.Language,
                        title = "No visited domains logged yet",
                        description = "Enable Packet Inspector on Overview or run a Live Network Probe to populate the Top 100 Domains report."
                    )
                }
            } else {
                itemsIndexed(filtered, key = { _, item -> item.domain }) { index, item ->
                    val isHighRisk = item.riskLevel == RiskLevel.HIGH_RISK.name
                    val isBlocked = blockedDomains.contains(item.domain.lowercase().trim())
                    Surface(
                        color = when {
                            isBlocked -> SpyderCrimsonBg.copy(alpha = 0.65f)
                            isHighRisk -> SpyderCrimsonBg.copy(alpha = 0.45f)
                            else -> SpyderSurfaceContainer
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            when {
                                isBlocked -> SpyderCrimson.copy(alpha = 0.85f)
                                isHighRisk -> SpyderCrimson.copy(alpha = 0.65f)
                                else -> SpyderSurfaceOutline
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RankBadge(rank = index + 1)
                                Text(
                                    text = item.domain,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isBlocked) SpyderCrimson else SpyderTextWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                CountPill(count = item.hitCount)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AppTypeTag(
                                        isSystem = item.lastIsSystemApp,
                                        appName = item.lastAppName,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    RiskStatusPill(
                                        riskLevel = item.riskLevel,
                                        severityScore = item.severityScore
                                    )
                                }
                                VtScanCompactButton(
                                    isScanning = scanningTarget == item.domain,
                                    riskLevel = item.riskLevel,
                                    testTag = "vt_scan_domain_${index}",
                                    onClick = { onScanDomain(item.domain) }
                                )
                                BlockCompactButton(
                                    isBlocked = isBlocked,
                                    targetLabel = item.domain,
                                    testTag = "block_domain_${index}",
                                    onClick = { onToggleBlockDomain(item.domain) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TopIpsScreen(
    ips: List<IpWithThreatStatus>,
    blockedIps: Set<String>,
    scanningTarget: String?,
    onScanIp: (String) -> Unit,
    onToggleBlockIp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ReportFilter.ALL) }

    val filtered = remember(ips, query, filter) {
        ips.filter { row ->
            val matchesQuery = query.isBlank() ||
                row.ipAddress.contains(query, ignoreCase = true) ||
                (row.lastDomain?.contains(query, ignoreCase = true) == true) ||
                row.lastAppName.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                ReportFilter.ALL -> true
                ReportFilter.USER -> !row.lastIsSystemApp
                ReportFilter.SYSTEM -> row.lastIsSystemApp
                ReportFilter.RISKY -> row.riskLevel == RiskLevel.HIGH_RISK.name ||
                    row.riskLevel == RiskLevel.SUSPICIOUS.name
            }
            matchesQuery && matchesFilter
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ReportHeader(
                    title = "Top 100 Most Visited IPs",
                    subtitle = "Sorted highest to lowest connection count • Scan with VT or Block any IP",
                    query = query,
                    onQueryChange = { query = it },
                    selectedFilter = filter,
                    onFilterSelected = { filter = it },
                    searchTag = "top_ips_search_input"
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyReportCard(
                        icon = Icons.Filled.Dns,
                        title = "No destination IPs logged yet",
                        description = "Enable Packet Inspector on Overview or run a Live Network Probe to populate the Top 100 IPs report."
                    )
                }
            } else {
                itemsIndexed(filtered, key = { _, item -> item.ipAddress }) { index, item ->
                    val isHighRisk = item.riskLevel == RiskLevel.HIGH_RISK.name
                    val isBlocked = blockedIps.contains(item.ipAddress.trim())
                    Surface(
                        color = when {
                            isBlocked -> SpyderCrimsonBg.copy(alpha = 0.65f)
                            isHighRisk -> SpyderCrimsonBg.copy(alpha = 0.45f)
                            else -> SpyderSurfaceContainer
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            when {
                                isBlocked -> SpyderCrimson.copy(alpha = 0.85f)
                                isHighRisk -> SpyderCrimson.copy(alpha = 0.65f)
                                else -> SpyderSurfaceOutline
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RankBadge(rank = index + 1)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.ipAddress,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isBlocked) SpyderCrimson else SpyderTextWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!item.lastDomain.isNullOrBlank()) {
                                        Text(
                                            text = item.lastDomain,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SpyderCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                CountPill(count = item.hitCount)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AppTypeTag(
                                        isSystem = item.lastIsSystemApp,
                                        appName = item.lastAppName,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    RiskStatusPill(
                                        riskLevel = item.riskLevel,
                                        severityScore = item.severityScore
                                    )
                                }
                                VtScanCompactButton(
                                    isScanning = scanningTarget == item.ipAddress,
                                    riskLevel = item.riskLevel,
                                    testTag = "vt_scan_ip_${index}",
                                    onClick = { onScanIp(item.ipAddress) }
                                )
                                BlockCompactButton(
                                    isBlocked = isBlocked,
                                    targetLabel = item.ipAddress,
                                    testTag = "block_ip_${index}",
                                    onClick = { onToggleBlockIp(item.ipAddress) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportHeader(
    title: String,
    subtitle: String,
    query: String,
    onQueryChange: (String) -> Unit,
    selectedFilter: ReportFilter,
    onFilterSelected: (ReportFilter) -> Unit,
    searchTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text = title, style = MaterialTheme.typography.headlineSmall, color = SpyderTextWhite)
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = SpyderTextMuted)
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = SpyderTextMuted) },
            placeholder = { Text("Filter by host, IP, or app name…", color = SpyderTextMuted) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SpyderCyan,
                unfocusedBorderColor = SpyderSurfaceOutline,
                focusedTextColor = SpyderTextWhite,
                unfocusedTextColor = SpyderTextWhite
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(searchTag)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ReportFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(filter.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SpyderCyan.copy(alpha = 0.22f),
                        selectedLabelColor = SpyderCyan,
                        labelColor = SpyderTextSecondary
                    )
                )
            }
        }
    }
}

@Composable
private fun RankBadge(rank: Int) {
    Surface(
        color = SpyderSurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (rank <= 3) MonocleGold.copy(alpha = 0.7f) else SpyderSurfaceOutline)
    ) {
        Text(
            text = "#$rank",
            style = MaterialTheme.typography.labelSmall,
            color = if (rank <= 3) MonocleGold else SpyderTextSecondary,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun CountPill(count: Long) {
    Surface(
        color = SpyderSurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, SpyderCyan.copy(alpha = 0.35f))
    ) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = SpyderCyan,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun AppTypeTag(
    isSystem: Boolean,
    appName: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            color = if (isSystem) SpyderSurfaceElevated else SpyderEmeraldBg,
            shape = RoundedCornerShape(4.dp)
        ) {
            Text(
                text = if (isSystem) "SYS" else "USER",
                style = MaterialTheme.typography.labelSmall,
                color = if (isSystem) SpyderTextSecondary else SpyderEmerald,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
        Text(
            text = appName,
            style = MaterialTheme.typography.bodySmall,
            color = SpyderTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyReportCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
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
            Icon(icon, null, tint = SpyderTextMuted, modifier = Modifier.size(34.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = SpyderTextWhite)
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = SpyderTextMuted)
        }
    }
}

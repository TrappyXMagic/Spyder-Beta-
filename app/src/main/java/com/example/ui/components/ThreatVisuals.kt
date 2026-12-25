package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.HourlyTrafficBucketEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.RiskLevel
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

fun riskColors(riskLevel: String?): Pair<Color, Color> = when (riskLevel) {
    RiskLevel.HIGH_RISK.name -> SpyderCrimson to SpyderCrimsonBg
    RiskLevel.SUSPICIOUS.name -> SpyderAmber to SpyderAmberBg
    RiskLevel.CLEAN.name -> SpyderEmerald to SpyderEmeraldBg
    else -> SpyderTextMuted to SpyderSurfaceElevated
}

@Composable
fun RiskStatusPill(
    riskLevel: String?,
    severityScore: Int?,
    modifier: Modifier = Modifier
) {
    if (riskLevel == null) return
    val (fg, bg) = riskColors(riskLevel)
    val label = when (riskLevel) {
        RiskLevel.HIGH_RISK.name -> "HIGH ${severityScore ?: 0}"
        RiskLevel.SUSPICIOUS.name -> "WARN ${severityScore ?: 0}"
        else -> "CLEAN ${severityScore ?: 0}"
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun VtScanCompactButton(
    isScanning: Boolean,
    riskLevel: String?,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (riskLevel) {
        RiskLevel.HIGH_RISK.name -> SpyderCrimson
        RiskLevel.SUSPICIOUS.name -> SpyderAmber
        RiskLevel.CLEAN.name -> SpyderEmerald
        else -> SpyderCyan
    }
    OutlinedButton(
        onClick = onClick,
        enabled = !isScanning,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SpyderSurfaceElevated,
            contentColor = SpyderTextWhite
        ),
        modifier = modifier
            .height(34.dp)
            .testTag(testTag)
    ) {
        if (isScanning) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = accent
            )
            Spacer(Modifier.width(5.dp))
            Text("Scan", style = MaterialTheme.typography.labelSmall, color = SpyderTextWhite)
        } else {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = "Check with VirusTotal API",
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (riskLevel != null) "VT View" else "VT Scan",
                style = MaterialTheme.typography.labelSmall,
                color = SpyderTextWhite
            )
        }
    }
}

@Composable
fun BlockCompactButton(
    isBlocked: Boolean,
    targetLabel: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        border = BorderStroke(1.dp, if (isBlocked) SpyderCrimson else SpyderCrimson.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isBlocked) SpyderCrimson else SpyderCrimsonBg,
            contentColor = if (isBlocked) SpyderOnCrimson else SpyderCrimson
        ),
        modifier = modifier
            .height(34.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = if (isBlocked) "Unblock $targetLabel" else "Block $targetLabel",
            tint = if (isBlocked) SpyderOnCrimson else SpyderCrimson,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (isBlocked) "Blocked" else "Block",
            style = MaterialTheme.typography.labelSmall,
            color = if (isBlocked) SpyderOnCrimson else SpyderCrimson,
            maxLines = 1
        )
    }
}

@Composable
fun SeverityGaugeCanvas(
    score: Int,
    riskLevel: RiskLevel,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 650),
        label = "severity_gauge"
    )
    val gaugeColor = when (riskLevel) {
        RiskLevel.HIGH_RISK -> SpyderCrimson
        RiskLevel.SUSPICIOUS -> SpyderAmber
        RiskLevel.CLEAN -> SpyderEmerald
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(132.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 12.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            // Background track
            drawArc(
                color = SpyderSurfaceOutline,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            // Value arc
            drawArc(
                color = gaugeColor,
                startAngle = 140f,
                sweepAngle = 260f * animatedProgress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                style = MaterialTheme.typography.displaySmall,
                color = gaugeColor
            )
            Text(
                text = "SEVERITY",
                style = MaterialTheme.typography.labelSmall,
                color = SpyderTextMuted
            )
        }
    }
}

@Composable
fun DetectionStackedBar(
    malicious: Int,
    suspicious: Int,
    harmless: Int,
    undetected: Int,
    modifier: Modifier = Modifier
) {
    val total = (malicious + suspicious + harmless + undetected).coerceAtLeast(1)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(SpyderSurfaceOutline)
    ) {
        if (malicious > 0) {
            Box(
                modifier = Modifier
                    .weight(malicious.toFloat() / total)
                    .height(12.dp)
                    .background(SpyderCrimson)
            )
        }
        if (suspicious > 0) {
            Box(
                modifier = Modifier
                    .weight(suspicious.toFloat() / total)
                    .height(12.dp)
                    .background(SpyderAmber)
            )
        }
        if (harmless > 0) {
            Box(
                modifier = Modifier
                    .weight(harmless.toFloat() / total)
                    .height(12.dp)
                    .background(SpyderEmerald)
            )
        }
        if (undetected > 0) {
            Box(
                modifier = Modifier
                    .weight(undetected.toFloat() / total)
                    .height(12.dp)
                    .background(SpyderSurfaceElevated)
            )
        }
    }
}

@Composable
fun TrendLineChartCanvas(
    buckets: List<HourlyTrafficBucketEntity>,
    modifier: Modifier = Modifier
) {
    if (buckets.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SpyderBgCharcoal.copy(alpha = 0.65f))
                .border(1.dp, SpyderSurfaceOutline, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Text(
                text = "Start the Packet Inspector or run a Live Audit to build historical traffic trends.",
                style = MaterialTheme.typography.bodyMedium,
                color = SpyderTextMuted
            )
        }
        return
    }

    val maxPackets = buckets.maxOf { it.totalPackets }.coerceAtLeast(1L).toFloat()
    val maxThreats = buckets.maxOf { (it.maliciousEvents + it.suspiciousEvents) }.coerceAtLeast(1).toFloat()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SpyderBgCharcoal.copy(alpha = 0.72f))
            .border(1.dp, SpyderSurfaceOutline, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            val w = size.width
            val h = size.height
            // Horizontal gridlines
            for (i in 0..3) {
                val y = h * (i / 3f)
                drawLine(
                    color = SpyderSurfaceOutline.copy(alpha = 0.6f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
            }

            val count = buckets.size
            val stepX = if (count > 1) w / (count - 1).toFloat() else w

            val packetPath = Path()
            val threatPath = Path()

            buckets.forEachIndexed { index, bucket ->
                val x = if (count == 1) w / 2f else index * stepX
                val yPacket = h - ((bucket.totalPackets.toFloat() / maxPackets) * (h * 0.85f)) - (h * 0.06f)
                val threatSum = (bucket.maliciousEvents + bucket.suspiciousEvents).toFloat()
                val yThreat = h - ((threatSum / maxThreats) * (h * 0.65f)) - (h * 0.06f)

                if (index == 0) {
                    packetPath.moveTo(x, yPacket)
                    threatPath.moveTo(x, yThreat)
                } else {
                    packetPath.lineTo(x, yPacket)
                    threatPath.lineTo(x, yThreat)
                }

                drawCircle(
                    color = SpyderCyan,
                    radius = 4.dp.toPx(),
                    center = Offset(x, yPacket)
                )
                if (threatSum > 0f) {
                    drawCircle(
                        color = SpyderCrimson,
                        radius = 4.dp.toPx(),
                        center = Offset(x, yThreat)
                    )
                }
            }

            if (count > 1) {
                drawPath(
                    path = packetPath,
                    color = SpyderCyan,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = threatPath,
                    color = SpyderCrimson.copy(alpha = 0.85f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = SpyderCyan, label = "Connections (${buckets.sumOf { it.totalPackets }})")
            LegendDot(
                color = SpyderCrimson,
                label = "Flagged Threats (${buckets.sumOf { it.maliciousEvents + it.suspiciousEvents }})"
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = SpyderTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ApiKeyAndCacheDialog(
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onSelectCacheTtl: (Int) -> Unit,
    onClearCache: () -> Unit,
    onClearHistory: () -> Unit
) {
    var apiKeyInput by remember(preferences.virusTotalApiKey) {
        mutableStateOf(preferences.virusTotalApiKey)
    }
    var revealKey by remember { mutableStateOf(false) }

    val totalQueries = preferences.cacheHitsCount + preferences.apiCallsCount
    val hitRate = if (totalQueries > 0) {
        (preferences.cacheHitsCount * 100) / totalQueries
    } else 0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpyderSurfaceDark,
        titleContentColor = SpyderTextWhite,
        textContentColor = SpyderTextSecondary,
        icon = {
            Icon(
                imageVector = Icons.Filled.Key,
                contentDescription = null,
                tint = MonocleGold
            )
        },
        title = {
            Text(
                text = "VirusTotal API & Cache",
                style = MaterialTheme.typography.titleLarge,
                color = SpyderTextWhite
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Provide your personal VirusTotal v3 API key to scan flagged domains, IPs, and files. Responses are cached locally to save API quota.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SpyderTextSecondary
                )
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("VirusTotal API Key (x-apikey)") },
                    singleLine = true,
                    visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { revealKey = !revealKey }) {
                            Icon(
                                imageVector = if (revealKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (revealKey) "Hide API key" else "Show API key",
                                tint = SpyderTextSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MonocleGold,
                        unfocusedBorderColor = SpyderSurfaceOutline,
                        focusedTextColor = SpyderTextWhite,
                        unfocusedTextColor = SpyderTextWhite,
                        focusedLabelColor = MonocleGold,
                        unfocusedLabelColor = SpyderTextMuted
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vt_api_key_input")
                )

                Text(
                    text = "Cache TTL (Cost Optimization)",
                    style = MaterialTheme.typography.titleSmall,
                    color = SpyderTextWhite
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(6, 24, 72, 168).forEach { hours ->
                        val label = if (hours >= 24) "${hours / 24}d" else "${hours}h"
                        FilterChip(
                            selected = preferences.cacheTtlHours == hours,
                            onClick = { onSelectCacheTtl(hours) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SpyderCyan.copy(alpha = 0.25f),
                                selectedLabelColor = SpyderCyan,
                                labelColor = SpyderTextSecondary
                            )
                        )
                    }
                }

                Surface(
                    color = SpyderSurfaceContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SpyderSurfaceOutline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Cache Hits", style = MaterialTheme.typography.bodySmall, color = SpyderTextMuted)
                            Text(
                                "${preferences.cacheHitsCount} ($hitRate% saved)",
                                style = MaterialTheme.typography.labelMedium,
                                color = SpyderEmerald
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Live API Calls", style = MaterialTheme.typography.bodySmall, color = SpyderTextMuted)
                            Text(
                                "${preferences.apiCallsCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SpyderTextWhite
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onClearCache,
                        modifier = Modifier.testTag("clear_vt_cache_btn")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, null, tint = SpyderAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear VT Cache", color = SpyderAmber)
                    }
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier.testTag("clear_traffic_history_btn")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, null, tint = SpyderCrimson, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear Logs", color = SpyderCrimson)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveApiKey(apiKeyInput) },
                colors = ButtonDefaults.buttonColors(containerColor = SpyderCyan),
                modifier = Modifier.testTag("save_vt_api_key_btn")
            ) {
                Text("Save Key", color = SpyderOnBright, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SpyderTextSecondary)
            }
        }
    )
}

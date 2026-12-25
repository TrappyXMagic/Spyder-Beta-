package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppTrafficSummaryRow
import com.example.data.local.FirewallRuleEntity
import com.example.data.local.UserPreferences
import com.example.telemetry.AppNetworkInventoryItem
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
import com.example.ui.theme.SpyderOnBright
import com.example.ui.theme.SpyderOnCrimson
import com.example.ui.theme.SpyderTextMuted
import com.example.ui.theme.SpyderTextSecondary
import com.example.ui.theme.SpyderTextWhite
import java.util.Locale

private enum class LabSection(val label: String) {
    APPS("Apps Audit"),
    FILE_SCAN("File Scanner")
}

private enum class AppKindFilter(val label: String) {
    ALL("All"),
    USER("User Apps"),
    SYSTEM("System Apps")
}

@Composable
fun AppsAndLabScreen(
    installedApps: List<AppNetworkInventoryItem>,
    isLoadingApps: Boolean,
    appTrafficSummaries: List<AppTrafficSummaryRow>,
    firewallRules: List<FirewallRuleEntity>,
    preferences: UserPreferences,
    scanningTarget: String?,
    exportedConfigJson: String?,
    onRefreshApps: () -> Unit,
    onScanFileHash: (String) -> Unit,
    onScanFileUri: (Uri, String) -> Unit,
    onStageFirewallRule: (target: String, targetType: String, reason: String) -> Unit,
    onToggleFirewallRule: (Long, Boolean) -> Unit,
    onDeleteFirewallRule: (Long) -> Unit,
    onSetFirewallEnforcement: (Boolean) -> Unit,
    onExportFirewallConfig: () -> Unit,
    onDismissExportedConfig: () -> Unit,
    onImportFirewallConfig: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by remember { mutableStateOf(LabSection.APPS) }
    var appFilter by remember { mutableStateOf(AppKindFilter.ALL) }
    var appSearch by remember { mutableStateOf("") }
    var hashInput by remember { mutableStateOf("") }

    var newRuleTarget by remember { mutableStateOf("") }
    var newRuleType by remember { mutableStateOf("DOMAIN") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonInput by remember { mutableStateOf("") }

    val context = LocalContext.current
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = resolveFileName(context, uri)
            onScanFileUri(uri, name)
        }
    }

    val summaryMap = remember(appTrafficSummaries) {
        appTrafficSummaries.associateBy { it.packageName }
    }

    val filteredApps = remember(installedApps, appFilter, appSearch) {
        installedApps.filter { app ->
            val matchType = when (appFilter) {
                AppKindFilter.ALL -> true
                AppKindFilter.USER -> !app.isSystemApp
                AppKindFilter.SYSTEM -> app.isSystemApp
            }
            val matchQuery = appSearch.isBlank() ||
                app.appName.contains(appSearch, ignoreCase = true) ||
                app.packageName.contains(appSearch, ignoreCase = true)
            matchType && matchQuery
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
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Apps Audit & File Scanner",
                        style = MaterialTheme.typography.headlineSmall,
                        color = SpyderTextWhite
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LabSection.entries.forEach { sec ->
                            FilterChip(
                                selected = activeSection == sec,
                                onClick = { activeSection = sec },
                                label = { Text(sec.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MonocleGold.copy(alpha = 0.25f),
                                    selectedLabelColor = MonocleGold,
                                    labelColor = SpyderTextSecondary
                                ),
                                modifier = Modifier.testTag("lab_tab_${sec.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            when (activeSection) {
                LabSection.APPS -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = appSearch,
                                    onValueChange = { appSearch = it },
                                    placeholder = { Text("Filter user or system apps…", color = SpyderTextMuted) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SpyderCyan,
                                        unfocusedBorderColor = SpyderSurfaceOutline,
                                        focusedTextColor = SpyderTextWhite,
                                        unfocusedTextColor = SpyderTextWhite
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onRefreshApps) {
                                    if (isLoadingApps) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Filled.Refresh, "Refresh apps telemetry", tint = SpyderCyan)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppKindFilter.entries.forEach { f ->
                                    FilterChip(
                                        selected = appFilter == f,
                                        onClick = { appFilter = f },
                                        label = { Text(f.label, style = MaterialTheme.typography.labelSmall) },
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

                    items(filteredApps.take(120), key = { it.packageName }) { app ->
                        val logged = summaryMap[app.packageName]
                        Surface(
                            color = SpyderSurfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SpyderSurfaceOutline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = if (app.isSystemApp) SpyderSurfaceElevated else SpyderEmeraldBg,
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = if (app.isSystemApp) "SYSTEM" else "USER",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (app.isSystemApp) SpyderTextSecondary else SpyderEmerald,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = SpyderTextWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${app.packageName} (UID ${app.uid})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SpyderTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "24h Rx: ${formatBytes(app.rxBytes24h)} • Tx: ${formatBytes(app.txBytes24h)} • Logged: ${logged?.connectionCount ?: 0}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SpyderCyan
                                    )
                                }
                                Icon(Icons.Filled.Apps, null, tint = SpyderTextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                LabSection.FILE_SCAN -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SpyderSurfaceContainer),
                            border = BorderStroke(1.dp, SpyderSurfaceOutline),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Scan Flagged Files & APKs via VirusTotal",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SpyderTextWhite
                                )
                                Text(
                                    text = "Select any file using Android's zero-permission document picker (SHA-256 checked locally first to save API quota) or enter a file hash.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SpyderTextMuted
                                )
                                Button(
                                    onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                    enabled = scanningTarget == null,
                                    colors = ButtonDefaults.buttonColors(containerColor = SpyderCyan),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pick_file_for_vt_btn")
                                ) {
                                    if (scanningTarget != null) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = SpyderOnBright
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Scanning $scanningTarget…", color = SpyderOnBright, fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(Icons.Filled.FileUpload, null, tint = SpyderOnBright)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Select File / APK to Scan", color = SpyderOnBright, fontWeight = FontWeight.Bold)
                                    }
                                }

                                OutlinedTextField(
                                    value = hashInput,
                                    onValueChange = { hashInput = it },
                                    label = { Text("Or enter SHA-256 / SHA-1 / MD5 hash") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SpyderCyan,
                                        unfocusedBorderColor = SpyderSurfaceOutline,
                                        focusedTextColor = SpyderTextWhite,
                                        unfocusedTextColor = SpyderTextWhite
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedButton(
                                    onClick = { onScanFileHash(hashInput) },
                                    enabled = hashInput.trim().length >= 32 && scanningTarget == null,
                                    border = BorderStroke(1.dp, SpyderCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Lookup Hash on VirusTotal", color = SpyderTextWhite)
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
                    border = BorderStroke(1.dp, SpyderSurfaceOutline)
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

private fun resolveFileName(context: android.content.Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
    }
    return uri.lastPathSegment ?: "selected_file"
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "${bytes}B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1fKB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1fMB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2fGB", gb)
}

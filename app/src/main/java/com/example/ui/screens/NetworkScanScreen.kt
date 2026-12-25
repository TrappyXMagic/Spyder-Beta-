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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.network.DeviceNetworkInfo
import com.example.network.DiscoveredHost
import com.example.network.NetworkScannerEngine
import com.example.ui.theme.SpyderAmber
import com.example.ui.theme.SpyderCrimson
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetworkScanScreen(
    onScanIpWithVt: (String) -> Unit,
    onInspectHostInPentest: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val engine = remember { NetworkScannerEngine(context) }
    val scope = rememberCoroutineScope()

    var deviceInfo by remember { mutableStateOf<DeviceNetworkInfo?>(null) }
    var targetInput by remember { mutableStateOf("") }
    var portsInput by remember { mutableStateOf(NetworkScannerEngine.DEFAULT_PORTS_TEXT) }
    var isScanning by remember { mutableStateOf(false) }
    var scannedCount by remember { mutableIntStateOf(0) }
    var totalCount by remember { mutableIntStateOf(0) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var discoveredHosts by remember { mutableStateOf<List<DiscoveredHost>>(emptyList()) }

    fun refreshNetwork() {
        val info = engine.detectCurrentNetwork()
        deviceInfo = info
        targetInput = info.defaultCidrTarget
    }

    LaunchedEffect(Unit) {
        refreshNetwork()
    }

    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus(force = true)
            scanJob?.cancel()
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
                Card(
                    colors = CardDefaults.cardColors(containerColor = SpyderSurfaceDark),
                    border = BorderStroke(1.dp, SpyderCyan.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Router, null, tint = SpyderCyan)
                                Text(
                                    text = "Network Scan",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = SpyderTextWhite
                                )
                            }
                            IconButton(onClick = { refreshNetwork() }) {
                                Icon(Icons.Filled.Refresh, "Refresh device network", tint = SpyderCyan)
                            }
                        }

                        deviceInfo?.let { info ->
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NetMetaBadge("Device IP", "${info.ipv4Address}/${info.prefixLength}")
                                NetMetaBadge("Interface", info.interfaceName)
                                info.gateway?.let { NetMetaBadge("Gateway", it) }
                                if (info.dnsServers.isNotEmpty()) {
                                    NetMetaBadge("DNS", info.dnsServers.joinToString(", "))
                                }
                            }
                        }

                        OutlinedTextField(
                            value = targetInput,
                            onValueChange = { targetInput = it },
                            label = { Text("Target IP / CIDR / Range") },
                            placeholder = { Text("e.g. 192.168.1.0/24 or 192.168.1.1-50", color = SpyderTextMuted) },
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
                                .testTag("network_scan_target_input")
                        )

                        OutlinedTextField(
                            value = portsInput,
                            onValueChange = { portsInput = it },
                            label = { Text("Ports to Scan (comma or range)") },
                            placeholder = { Text("22,80,443,8080 or 1-100", color = SpyderTextMuted) },
                            singleLine = false,
                            maxLines = 2,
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
                                .testTag("network_scan_ports_input")
                        )

                        // Quick port preset chips
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "Default" to NetworkScannerEngine.DEFAULT_PORTS_TEXT,
                                "Web" to "80,443,8000,8080,8443,3000,5000",
                                "Admin" to "21,22,23,3389,5900,8080,8443",
                                "Top 1-100" to "1-100"
                            ).forEach { (label, preset) ->
                                OutlinedButton(
                                    onClick = { portsInput = preset },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    border = BorderStroke(1.dp, SpyderSurfaceOutline),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = SpyderCyan)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (isScanning) {
                                        scanJob?.cancel()
                                        isScanning = false
                                    } else {
                                        focusManager.clearFocus(force = true)
                                        errorMsg = null
                                        val hostsToCheck = engine.parseTargetHosts(targetInput)
                                        if (hostsToCheck.isEmpty()) {
                                            errorMsg = "Enter a valid IPv4, CIDR (e.g. 192.168.1.0/24), or range."
                                            return@Button
                                        }
                                        discoveredHosts = emptyList()
                                        scannedCount = 0
                                        totalCount = hostsToCheck.size
                                        isScanning = true
                                        val localIp = deviceInfo?.ipv4Address.orEmpty()
                                        val hostMap = linkedMapOf<String, DiscoveredHost>()
                                        scanJob = scope.launch {
                                            try {
                                                engine.scanNetwork(
                                                    targetSpec = targetInput,
                                                    portsSpec = portsInput,
                                                    localIp = localIp,
                                                    onProgress = { done, total, host ->
                                                        scannedCount = done
                                                        totalCount = total
                                                        if (host != null) {
                                                            hostMap[host.ipAddress] = host
                                                            discoveredHosts = hostMap.values.sortedBy {
                                                                NetworkScannerEngine.ipToLong(it.ipAddress) ?: Long.MAX_VALUE
                                                            }
                                                        }
                                                    }
                                                )
                                            } catch (_: CancellationException) {
                                                // Stopped by user
                                            } catch (e: Exception) {
                                                errorMsg = e.localizedMessage ?: "Network scan error."
                                            } finally {
                                                isScanning = false
                                            }
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isScanning) SpyderCrimson else SpyderCyan
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("network_scan_start_btn")
                            ) {
                                val ink = if (isScanning) SpyderOnCrimson else SpyderOnBright
                                Icon(
                                    if (isScanning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    null,
                                    tint = ink,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isScanning) "Stop Scan" else "Start Scan",
                                    color = ink,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (isScanning || totalCount > 0) {
                            val progress = if (totalCount > 0) scannedCount.toFloat() / totalCount.toFloat() else 0f
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                color = SpyderCyan,
                                trackColor = SpyderSurfaceElevated,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Scanned $scannedCount / $totalCount hosts • ${discoveredHosts.size} online host(s) discovered",
                                style = MaterialTheme.typography.bodySmall,
                                color = SpyderTextSecondary
                            )
                        }

                        errorMsg?.let {
                            Text(text = it, style = MaterialTheme.typography.bodySmall, color = SpyderCrimson)
                        }
                    }
                }
            }

            if (discoveredHosts.isEmpty() && !isScanning) {
                item {
                    Surface(
                        color = SpyderSurfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SpyderSurfaceOutline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Lan, null, tint = SpyderCyan, modifier = Modifier.size(34.dp))
                            Text(
                                text = "Ready to Scan Local Network",
                                style = MaterialTheme.typography.titleMedium,
                                color = SpyderTextWhite
                            )
                            Text(
                                text = "Default target matches your device's active subnet. Tap Start Scan to discover online hosts and open TCP ports.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SpyderTextMuted
                            )
                        }
                    }
                }
            } else {
                items(discoveredHosts, key = { it.ipAddress }) { host ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SpyderSurfaceContainer),
                        border = BorderStroke(
                            1.dp,
                            if (host.openPorts.isNotEmpty()) SpyderCyan.copy(alpha = 0.55f) else SpyderSurfaceOutline
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Filled.Devices,
                                        null,
                                        tint = if (host.isLocalDevice) SpyderEmerald else SpyderCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = host.ipAddress + if (host.isLocalDevice) " (This Device)" else "",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SpyderTextWhite
                                        )
                                        Text(
                                            text = (host.hostname ?: "No reverse DNS") + " • ${host.responseMs}ms",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SpyderTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { onScanIpWithVt(host.ipAddress) }) {
                                        Icon(Icons.Filled.Security, "Check host with VirusTotal", tint = SpyderCyan, modifier = Modifier.size(18.dp))
                                    }
                                    OutlinedButton(
                                        onClick = { onInspectHostInPentest(host.ipAddress) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        border = BorderStroke(1.dp, SpyderSurfaceOutline),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text("HTTP", style = MaterialTheme.typography.labelSmall, color = SpyderCyan)
                                    }
                                }
                            }

                            if (host.openPorts.isEmpty()) {
                                Text(
                                    text = "Reachable • No open ports in selected range",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SpyderTextMuted
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    host.openPorts.forEach { p ->
                                        Surface(
                                            color = SpyderCyanBg,
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, SpyderCyan.copy(alpha = 0.6f))
                                        ) {
                                            Text(
                                                text = "${p.port}/${p.service}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (p.port in listOf(21, 23, 445, 3389)) SpyderAmber else SpyderTextWhite,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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
    }
}

@Composable
private fun NetMetaBadge(label: String, value: String) {
    Surface(
        color = SpyderSurfaceElevated,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, SpyderSurfaceOutline)
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelSmall,
            color = SpyderTextSecondary,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

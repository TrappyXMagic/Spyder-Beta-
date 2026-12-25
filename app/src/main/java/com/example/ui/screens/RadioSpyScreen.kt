package com.example.ui.screens

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.radio.BluetoothDeviceItem
import com.example.radio.GnssFixState
import com.example.radio.RadioSpyManager
import com.example.radio.SatelliteInfoItem
import com.example.radio.WifiNetworkItem
import com.example.ui.theme.SpyderAmber
import com.example.ui.theme.SpyderBgCharcoal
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
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private enum class RadioTab(val label: String) {
    WIFI("Wi-Fi SSIDs"),
    BLUETOOTH("Bluetooth"),
    SATELLITES("Satellite Finder")
}

@Composable
fun RadioSpyScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val manager = remember { RadioSpyManager(context) }

    val wifiNetworks by manager.wifiNetworks.collectAsStateWithLifecycle()
    val wifiScanning by manager.wifiScanning.collectAsStateWithLifecycle()
    val btDevices by manager.btDevices.collectAsStateWithLifecycle()
    val btScanning by manager.btScanning.collectAsStateWithLifecycle()
    val gnssState by manager.gnssState.collectAsStateWithLifecycle()
    val statusMsg by manager.statusMessage.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(RadioTab.WIFI) }

    val wifiPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (manager.hasWifiPermissions()) manager.startWifiScan()
    }

    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (manager.hasBluetoothPermissions()) manager.startBluetoothScan()
    }

    val gnssPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (manager.hasLocationPermission()) manager.startGnssTracking()
    }

    DisposableEffect(Unit) {
        onDispose { manager.release() }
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
                        text = "Radio Spy",
                        style = MaterialTheme.typography.headlineSmall,
                        color = SpyderTextWhite
                    )
                    Text(
                        text = "Live RF spectrum auditing for Wi-Fi SSIDs, Bluetooth/BLE beacons, and GNSS satellite constellations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SpyderTextMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RadioTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            FilterChip(
                                selected = selected,
                                onClick = { activeTab = tab },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SpyderSurfaceContainer,
                                    selectedContainerColor = SpyderCyan,
                                    selectedLabelColor = SpyderOnBright,
                                    labelColor = SpyderTextSecondary
                                ),
                                modifier = Modifier.testTag("radio_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                    statusMsg?.let { msg ->
                        Surface(
                            color = SpyderCyanBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SpyderCyan.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = SpyderTextWhite,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                RadioTab.WIFI -> {
                    item {
                        Button(
                            onClick = {
                                if (!manager.hasWifiPermissions()) {
                                    val perms = buildList {
                                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            add(Manifest.permission.NEARBY_WIFI_DEVICES)
                                        }
                                    }.toTypedArray()
                                    wifiPermLauncher.launch(perms)
                                } else {
                                    manager.startWifiScan()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SpyderCyan),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("radio_wifi_scan_btn")
                        ) {
                            Icon(Icons.Filled.WifiFind, null, tint = SpyderOnBright)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (wifiScanning) "Scanning Wi-Fi SSIDs…" else "Scan Nearby Wi-Fi SSIDs",
                                color = SpyderOnBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (wifiNetworks.isEmpty()) {
                        item {
                            RadioEmptyCard(
                                icon = Icons.Filled.Wifi,
                                title = "No Wi-Fi SSIDs Scanned",
                                body = "Tap Scan Nearby Wi-Fi SSIDs and grant Location / Nearby Wi-Fi permissions to inspect nearby access points, channels, and RSSI strength."
                            )
                        }
                    } else {
                        items(wifiNetworks, key = { "${it.bssid}_${it.frequencyMhz}" }) { net ->
                            WifiNetworkCard(net)
                        }
                    }
                }

                RadioTab.BLUETOOTH -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (btScanning) {
                                        manager.stopBluetoothScan()
                                    } else if (!manager.hasBluetoothPermissions()) {
                                        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            arrayOf(
                                                Manifest.permission.BLUETOOTH_SCAN,
                                                Manifest.permission.BLUETOOTH_CONNECT
                                            )
                                        } else {
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        }
                                        btPermLauncher.launch(perms)
                                    } else if (!manager.isBluetoothEnabled()) {
                                        runCatching {
                                            context.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                        }
                                    } else {
                                        manager.startBluetoothScan()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (btScanning) SpyderCrimson else SpyderCyan
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("radio_bt_scan_btn")
                            ) {
                                val ink = if (btScanning) SpyderOnCrimson else SpyderOnBright
                                Icon(
                                    if (btScanning) Icons.Filled.Stop else Icons.Filled.BluetoothSearching,
                                    null,
                                    tint = ink
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (btScanning) "Stop Scan" else "Scan Bluetooth / BLE",
                                    color = ink,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                                },
                                border = BorderStroke(1.dp, SpyderSurfaceOutline)
                            ) {
                                Text("Settings", color = SpyderCyan)
                            }
                        }
                    }

                    if (btDevices.isEmpty()) {
                        item {
                            RadioEmptyCard(
                                icon = Icons.Filled.Bluetooth,
                                title = "No Bluetooth Devices Discovered",
                                body = "Tap Scan Bluetooth / BLE to detect paired, classic Bluetooth, and BLE advertising beacons around your device."
                            )
                        }
                    } else {
                        items(btDevices, key = { it.address }) { dev ->
                            BluetoothDeviceCard(dev)
                        }
                    }
                }

                RadioTab.SATELLITES -> {
                    item {
                        Button(
                            onClick = {
                                if (gnssState.isListening) {
                                    manager.stopGnssTracking()
                                } else if (!manager.hasLocationPermission()) {
                                    gnssPermLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                } else {
                                    manager.startGnssTracking()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (gnssState.isListening) SpyderCrimson else SpyderCyan
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("radio_gnss_toggle_btn")
                        ) {
                            val ink = if (gnssState.isListening) SpyderOnCrimson else SpyderOnBright
                            Icon(
                                if (gnssState.isListening) Icons.Filled.Stop else Icons.Filled.GpsFixed,
                                null,
                                tint = ink
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (gnssState.isListening) "Stop Satellite Finder" else "Start Satellite Finder",
                                color = ink,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    item {
                        SatelliteRadarCard(gnssState = gnssState)
                    }

                    if (gnssState.satellites.isNotEmpty()) {
                        items(gnssState.satellites, key = { "${it.constellation}_${it.svid}" }) { sat ->
                            SatelliteRowCard(sat)
                        }
                    } else {
                        item {
                            RadioEmptyCard(
                                icon = Icons.Filled.SatelliteAlt,
                                title = if (gnssState.isListening) "Acquiring GNSS Signals…" else "Satellite Finder Standby",
                                body = "Best results outdoors with clear sky view. Shows live GPS, GLONASS, Galileo, BeiDou, and QZSS azimuth, elevation, and C/N0 dB-Hz strength."
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WifiNetworkCard(net: WifiNetworkItem) {
    val strengthFrac = ((net.rssiDbm + 100f) / 60f).coerceIn(0f, 1f)
    val sigColor = when {
        net.rssiDbm >= -60 -> SpyderEmerald
        net.rssiDbm >= -75 -> SpyderCyan
        else -> SpyderAmber
    }
    Surface(
        color = SpyderSurfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SpyderSurfaceOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = net.ssid,
                        style = MaterialTheme.typography.titleSmall,
                        color = SpyderTextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${net.bssid} • Ch ${net.channel} (${net.bandLabel}, ${net.frequencyMhz} MHz)",
                        style = MaterialTheme.typography.bodySmall,
                        color = SpyderTextMuted
                    )
                }
                Text(
                    text = "${net.rssiDbm} dBm",
                    style = MaterialTheme.typography.labelMedium,
                    color = sigColor
                )
            }
            LinearProgressIndicator(
                progress = { strengthFrac },
                color = sigColor,
                trackColor = SpyderSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Text(
                text = "Security: ${net.capabilities}",
                style = MaterialTheme.typography.labelSmall,
                color = if (net.capabilities.contains("WPA3", true)) SpyderEmerald else SpyderTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BluetoothDeviceCard(dev: BluetoothDeviceItem) {
    val strengthFrac = ((dev.rssiDbm + 105f) / 65f).coerceIn(0f, 1f)
    Surface(
        color = SpyderSurfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SpyderSurfaceOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dev.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = SpyderTextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${dev.address} • ${dev.deviceType}" + if (dev.isBonded) " (Bonded)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = SpyderTextMuted
                    )
                }
                Text(
                    text = "${dev.rssiDbm} dBm",
                    style = MaterialTheme.typography.labelMedium,
                    color = SpyderCyan
                )
            }
            LinearProgressIndicator(
                progress = { strengthFrac },
                color = SpyderCyan,
                trackColor = SpyderSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun SatelliteRadarCard(gnssState: GnssFixState) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SpyderSurfaceDark),
        border = BorderStroke(1.dp, SpyderCyan.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "In View: ${gnssState.satellitesInView}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SpyderCyan
                )
                Text(
                    text = "Used in Fix: ${gnssState.satellitesUsedInFix}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SpyderEmerald
                )
            }

            // Polar Sky Plot Radar Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SpyderBgCharcoal)
                    .border(1.5.dp, SpyderCyan.copy(alpha = 0.55f), RoundedCornerShape(999.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = min(cx, cy)

                    // Concentric elevation rings: 0°, 30°, 60°
                    listOf(1f, 0.66f, 0.33f).forEach { frac ->
                        drawCircle(
                            color = SpyderCyan.copy(alpha = 0.25f),
                            radius = radius * frac,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.2f)
                        )
                    }
                    // Crosshairs
                    drawLine(
                        color = SpyderCyan.copy(alpha = 0.22f),
                        start = Offset(cx, cy - radius),
                        end = Offset(cx, cy + radius),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = SpyderCyan.copy(alpha = 0.22f),
                        start = Offset(cx - radius, cy),
                        end = Offset(cx + radius, cy),
                        strokeWidth = 1f
                    )

                    // Compass labels N / E / S / W
                    val paint = android.graphics.Paint().apply {
                        color = android.graphics.Color.rgb(0, 229, 255)
                        textSize = 30f
                        textAlign = android.graphics.Paint.Align.CENTER
                        isFakeBoldText = true
                    }
                    drawContext.canvas.nativeCanvas.drawText("N", cx, cy - radius + 24f, paint)
                    drawContext.canvas.nativeCanvas.drawText("S", cx, cy + radius - 6f, paint)
                    drawContext.canvas.nativeCanvas.drawText("E", cx + radius - 14f, cy + 10f, paint)
                    drawContext.canvas.nativeCanvas.drawText("W", cx - radius + 14f, cy + 10f, paint)

                    // Satellite blips
                    gnssState.satellites.forEach { sat ->
                        val elevNorm = ((90f - sat.elevationDeg.coerceIn(0f, 90f)) / 90f)
                        val r = radius * elevNorm
                        val azRad = Math.toRadians((sat.azimuthDeg - 90f).toDouble())
                        val sx = cx + (r * cos(azRad)).toFloat()
                        val sy = cy + (r * sin(azRad)).toFloat()
                        val satColor = constellationColor(sat.constellation)
                        if (sat.usedInFix) {
                            drawCircle(
                                color = SpyderEmerald.copy(alpha = 0.45f),
                                radius = 14f,
                                center = Offset(sx, sy),
                                style = Stroke(width = 2.5f)
                            )
                        }
                        drawCircle(
                            color = satColor,
                            radius = 8f,
                            center = Offset(sx, sy)
                        )
                    }
                }
            }

            if (gnssState.latitude != null && gnssState.longitude != null) {
                Text(
                    text = String.format(
                        Locale.US,
                        "Lat %.5f°  Lon %.5f°  Alt %.1fm  ±%.1fm",
                        gnssState.latitude,
                        gnssState.longitude,
                        gnssState.altitudeMeters ?: 0.0,
                        gnssState.accuracyMeters ?: 0f
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = SpyderTextWhite
                )
            } else {
                Text(
                    text = "GPS Fix: Waiting for coordinates…",
                    style = MaterialTheme.typography.bodySmall,
                    color = SpyderTextMuted
                )
            }
        }
    }
}

@Composable
private fun SatelliteRowCard(sat: SatelliteInfoItem) {
    val satColor = constellationColor(sat.constellation)
    val snrFrac = (sat.cn0DbHz / 50f).coerceIn(0f, 1f)
    Surface(
        color = SpyderSurfaceContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (sat.usedInFix) SpyderEmerald.copy(alpha = 0.55f) else SpyderSurfaceOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${sat.constellation} #${sat.svid}" + if (sat.usedInFix) " • LOCKED" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = satColor
                )
                Text(
                    text = String.format(Locale.US, "Az %.0f°  El %.0f°  Ephemeris: %s", sat.azimuthDeg, sat.elevationDeg, if (sat.hasEphemeris) "Yes" else "No"),
                    style = MaterialTheme.typography.bodySmall,
                    color = SpyderTextMuted
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { snrFrac },
                    color = if (sat.usedInFix) SpyderEmerald else satColor,
                    trackColor = SpyderSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
            Text(
                text = String.format(Locale.US, "%.1f\ndB-Hz", sat.cn0DbHz),
                style = MaterialTheme.typography.labelSmall,
                color = SpyderTextWhite
            )
        }
    }
}

@Composable
private fun RadioEmptyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    Surface(
        color = SpyderSurfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SpyderSurfaceOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, null, tint = SpyderCyan, modifier = Modifier.size(32.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = SpyderTextWhite)
            Text(text = body, style = MaterialTheme.typography.bodySmall, color = SpyderTextMuted)
        }
    }
}

private fun constellationColor(name: String): Color = when (name) {
    "GPS" -> SpyderCyan
    "GLONASS" -> SpyderAmber
    "Galileo" -> SpyderEmerald
    "BeiDou" -> Color(0xFFA78BFA)
    "QZSS" -> Color(0xFFFF7A90)
    else -> SpyderTextSecondary
}

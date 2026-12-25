package com.example.radio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class WifiNetworkItem(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val bandLabel: String,
    val channel: Int,
    val capabilities: String
)

data class BluetoothDeviceItem(
    val name: String,
    val address: String,
    val rssiDbm: Int,
    val deviceType: String, // "BLE" | "Classic" | "Paired"
    val isBonded: Boolean
)

data class SatelliteInfoItem(
    val svid: Int,
    val constellation: String,
    val azimuthDeg: Float,
    val elevationDeg: Float,
    val cn0DbHz: Float,
    val usedInFix: Boolean,
    val hasEphemeris: Boolean
)

data class GnssFixState(
    val isListening: Boolean = false,
    val satellites: List<SatelliteInfoItem> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val speedMps: Float? = null,
    val satellitesInView: Int = 0,
    val satellitesUsedInFix: Int = 0
)

class RadioSpyManager(private val context: Context) {

    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _wifiNetworks = MutableStateFlow<List<WifiNetworkItem>>(emptyList())
    val wifiNetworks: StateFlow<List<WifiNetworkItem>> = _wifiNetworks.asStateFlow()

    private val _wifiScanning = MutableStateFlow(false)
    val wifiScanning: StateFlow<Boolean> = _wifiScanning.asStateFlow()

    private val _btDevices = MutableStateFlow<List<BluetoothDeviceItem>>(emptyList())
    val btDevices: StateFlow<List<BluetoothDeviceItem>> = _btDevices.asStateFlow()

    private val _btScanning = MutableStateFlow(false)
    val btScanning: StateFlow<Boolean> = _btScanning.asStateFlow()

    private val _gnssState = MutableStateFlow(GnssFixState())
    val gnssState: StateFlow<GnssFixState> = _gnssState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val discoveredBtMap = linkedMapOf<String, BluetoothDeviceItem>()

    private var wifiReceiverRegistered = false
    private val wifiScanReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            readWifiResults()
            _wifiScanning.value = false
        }
    }

    private var btReceiverRegistered = false
    private val btDiscoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == BluetoothDevice.ACTION_FOUND) {
                val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }
                val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE).toInt()
                if (device != null && hasBluetoothPermissions()) {
                    val addr = device.address ?: return
                    val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Unnamed Device"
                    val bonded = runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
                    synchronized(discoveredBtMap) {
                        discoveredBtMap[addr] = BluetoothDeviceItem(
                            name = name,
                            address = addr,
                            rssiDbm = if (rssi == Short.MIN_VALUE.toInt()) -90 else rssi,
                            deviceType = if (bonded) "Paired" else "Classic",
                            isBonded = bonded
                        )
                        _btDevices.value = discoveredBtMap.values.sortedByDescending { it.rssiDbm }
                    }
                }
            }
        }
    }

    private val bleScanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!hasBluetoothPermissions()) return
            val device = result.device ?: return
            val addr = device.address ?: return
            val name = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                ?: runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: "BLE Beacon"
            val bonded = runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
            synchronized(discoveredBtMap) {
                discoveredBtMap[addr] = BluetoothDeviceItem(
                    name = name,
                    address = addr,
                    rssiDbm = result.rssi,
                    deviceType = "BLE",
                    isBonded = bonded
                )
                _btDevices.value = discoveredBtMap.values.sortedByDescending { it.rssiDbm }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _statusMessage.value = "BLE scan error code: $errorCode"
        }
    }

    private val gnssStatusCallback = object : GnssStatus.Callback() {
        override fun onSatelliteStatusChanged(status: GnssStatus) {
            val list = mutableListOf<SatelliteInfoItem>()
            var usedCount = 0
            for (i in 0 until status.satelliteCount) {
                val used = status.usedInFix(i)
                if (used) usedCount++
                list.add(
                    SatelliteInfoItem(
                        svid = status.getSvid(i),
                        constellation = constellationName(status.getConstellationType(i)),
                        azimuthDeg = status.getAzimuthDegrees(i),
                        elevationDeg = status.getElevationDegrees(i),
                        cn0DbHz = status.getCn0DbHz(i),
                        usedInFix = used,
                        hasEphemeris = status.hasEphemerisData(i)
                    )
                )
            }
            _gnssState.update {
                it.copy(
                    satellites = list.sortedWith(compareByDescending<SatelliteInfoItem> { s -> s.usedInFix }.thenByDescending { s -> s.cn0DbHz }),
                    satellitesInView = status.satelliteCount,
                    satellitesUsedInFix = usedCount
                )
            }
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            _gnssState.update {
                it.copy(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    altitudeMeters = if (location.hasAltitude()) location.altitude else null,
                    accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                    speedMps = if (location.hasSpeed()) location.speed else null
                )
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasWifiPermissions(): Boolean {
        val loc = hasLocationPermission()
        val nearby = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.NEARBY_WIFI_DEVICES) ==
                PackageManager.PERMISSION_GRANTED
        } else true
        return loc && nearby
    }

    fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            hasLocationPermission()
        }
    }

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun startWifiScan() {
        if (!hasWifiPermissions()) {
            _statusMessage.value = "Grant Location & Nearby Wi-Fi permissions to scan SSIDs."
            return
        }
        val wm = wifiManager ?: run {
            _statusMessage.value = "Wi-Fi hardware unavailable."
            return
        }
        if (!wifiReceiverRegistered) {
            runCatching {
                context.registerReceiver(
                    wifiScanReceiver,
                    IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
                )
                wifiReceiverRegistered = true
            }
        }
        _wifiScanning.value = true
        // Immediately show cached scan results while triggering a fresh scan
        readWifiResults()
        @Suppress("DEPRECATION")
        val started = runCatching { wm.startScan() }.getOrDefault(false)
        if (!started) {
            _statusMessage.value = "Displayed cached Wi-Fi results (Android throttles rapid scans)."
            _wifiScanning.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun readWifiResults() {
        if (!hasWifiPermissions()) return
        val wm = wifiManager ?: return
        val results = runCatching { wm.scanResults.orEmpty() }.getOrDefault(emptyList())
        _wifiNetworks.value = results.map { sr ->
            val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sr.wifiSsid?.toString()?.trim('"')?.ifBlank { "<Hidden SSID>" } ?: "<Hidden SSID>"
            } else {
                @Suppress("DEPRECATION")
                sr.SSID?.ifBlank { "<Hidden SSID>" } ?: "<Hidden SSID>"
            }
            WifiNetworkItem(
                ssid = ssid,
                bssid = sr.BSSID ?: "00:00:00:00:00:00",
                rssiDbm = sr.level,
                frequencyMhz = sr.frequency,
                bandLabel = frequencyToBand(sr.frequency),
                channel = frequencyToChannel(sr.frequency),
                capabilities = sr.capabilities.orEmpty().ifBlank { "Open" }
            )
        }.sortedByDescending { it.rssiDbm }
    }

    @SuppressLint("MissingPermission")
    fun startBluetoothScan() {
        if (!hasBluetoothPermissions()) {
            _statusMessage.value = "Grant Bluetooth scan permissions to discover nearby devices."
            return
        }
        val adapter = bluetoothAdapter ?: run {
            _statusMessage.value = "Bluetooth adapter unavailable on this device."
            return
        }
        if (!adapter.isEnabled) {
            _statusMessage.value = "Turn on Bluetooth to scan for nearby RF devices."
            return
        }

        // Seed with bonded/paired devices immediately
        synchronized(discoveredBtMap) {
            runCatching {
                adapter.bondedDevices?.forEach { dev ->
                    val addr = dev.address ?: return@forEach
                    discoveredBtMap.putIfAbsent(
                        addr,
                        BluetoothDeviceItem(
                            name = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Paired Device",
                            address = addr,
                            rssiDbm = -75,
                            deviceType = "Paired",
                            isBonded = true
                        )
                    )
                }
                _btDevices.value = discoveredBtMap.values.sortedByDescending { it.rssiDbm }
            }
        }

        if (!btReceiverRegistered) {
            runCatching {
                context.registerReceiver(btDiscoveryReceiver, IntentFilter(BluetoothDevice.ACTION_FOUND))
                btReceiverRegistered = true
            }
        }

        runCatching { adapter.bluetoothLeScanner?.startScan(bleScanCallback) }
        runCatching { if (!adapter.isDiscovering) adapter.startDiscovery() }
        _btScanning.value = true
    }

    @SuppressLint("MissingPermission")
    fun stopBluetoothScan() {
        if (hasBluetoothPermissions()) {
            runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(bleScanCallback) }
            runCatching { if (bluetoothAdapter?.isDiscovering == true) bluetoothAdapter.cancelDiscovery() }
        }
        _btScanning.value = false
    }

    @SuppressLint("MissingPermission")
    fun startGnssTracking() {
        if (!hasLocationPermission()) {
            _statusMessage.value = "Grant Fine Location permission for GNSS Satellite Finder."
            return
        }
        val lm = locationManager ?: run {
            _statusMessage.value = "Location/GNSS hardware unavailable."
            return
        }
        runCatching {
            lm.registerGnssStatusCallback(gnssStatusCallback, mainHandler)
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, locationListener, Looper.getMainLooper())
            }
            val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            if (last != null) {
                locationListener.onLocationChanged(last)
            }
            _gnssState.update { it.copy(isListening = true) }
        }.onFailure { err ->
            _statusMessage.value = "GNSS listener error: ${err.localizedMessage}"
        }
    }

    @SuppressLint("MissingPermission")
    fun stopGnssTracking() {
        val lm = locationManager ?: return
        runCatching { lm.unregisterGnssStatusCallback(gnssStatusCallback) }
        runCatching { lm.removeUpdates(locationListener) }
        _gnssState.update { it.copy(isListening = false) }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun release() {
        stopBluetoothScan()
        stopGnssTracking()
        if (wifiReceiverRegistered) {
            runCatching { context.unregisterReceiver(wifiScanReceiver) }
            wifiReceiverRegistered = false
        }
        if (btReceiverRegistered) {
            runCatching { context.unregisterReceiver(btDiscoveryReceiver) }
            btReceiverRegistered = false
        }
    }

    private fun frequencyToBand(freqMhz: Int): String = when {
        freqMhz in 2400..2500 -> "2.4 GHz"
        freqMhz in 4900..5900 -> "5 GHz"
        freqMhz in 5925..7125 -> "6 GHz"
        else -> "${freqMhz} MHz"
    }

    private fun frequencyToChannel(freqMhz: Int): Int = when {
        freqMhz == 2484 -> 14
        freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
        freqMhz in 5170..5825 -> (freqMhz - 5000) / 5
        freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
        else -> 0
    }

    private fun constellationName(type: Int): String = when (type) {
        GnssStatus.CONSTELLATION_GPS -> "GPS"
        GnssStatus.CONSTELLATION_GLONASS -> "GLONASS"
        GnssStatus.CONSTELLATION_GALILEO -> "Galileo"
        GnssStatus.CONSTELLATION_BEIDOU -> "BeiDou"
        GnssStatus.CONSTELLATION_QZSS -> "QZSS"
        GnssStatus.CONSTELLATION_SBAS -> "SBAS"
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && type == GnssStatus.CONSTELLATION_IRNSS) {
            "NavIC"
        } else "GNSS"
    }
}

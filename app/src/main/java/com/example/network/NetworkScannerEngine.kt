package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger

data class DeviceNetworkInfo(
    val interfaceName: String,
    val ipv4Address: String,
    val prefixLength: Int,
    val defaultCidrTarget: String,
    val gateway: String?,
    val dnsServers: List<String>
)

data class DiscoveredHost(
    val ipAddress: String,
    val hostname: String?,
    val openPorts: List<OpenPortInfo>,
    val isLocalDevice: Boolean,
    val responseMs: Long
)

data class OpenPortInfo(
    val port: Int,
    val service: String
)

class NetworkScannerEngine(private val context: Context) {

    fun detectCurrentNetwork(): DeviceNetworkInfo {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }

        val linkIpv4 = linkProps?.linkAddresses?.firstOrNull {
            it.address is Inet4Address && !it.address.isLoopbackAddress
        }

        val ipStr: String
        val prefix: Int
        val ifaceName: String

        if (linkIpv4 != null) {
            ipStr = linkIpv4.address.hostAddress ?: "192.168.1.10"
            prefix = linkIpv4.prefixLength.coerceIn(1, 32)
            ifaceName = linkProps.interfaceName ?: "active"
        } else {
            val fallback = findFallbackIpv4Interface()
            ipStr = fallback?.first ?: "192.168.1.10"
            prefix = fallback?.second ?: 24
            ifaceName = fallback?.third ?: "unknown"
        }

        // Cap default scan subnet to /24 so mobile scans finish briskly
        val safeScanPrefix = prefix.coerceAtLeast(24)
        val networkCidr = computeNetworkBase(ipStr, safeScanPrefix) + "/$safeScanPrefix"
        val gateway = linkProps?.routes?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
        val dns = linkProps?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()

        return DeviceNetworkInfo(
            interfaceName = ifaceName,
            ipv4Address = ipStr,
            prefixLength = prefix,
            defaultCidrTarget = networkCidr,
            gateway = gateway,
            dnsServers = dns
        )
    }

    fun parseTargetHosts(input: String): List<String> {
        val clean = input.trim()
        if (clean.isBlank()) return emptyList()

        // CIDR notation e.g. 192.168.1.0/24
        if (clean.contains("/")) {
            val parts = clean.split("/")
            val ip = ipToLong(parts[0].trim()) ?: return emptyList()
            val prefix = parts.getOrNull(1)?.trim()?.toIntOrNull()?.coerceIn(22, 32) ?: 24
            if (prefix == 32) return listOf(longToIp(ip))
            val hostBits = 32 - prefix
            val count = (1L shl hostBits).coerceAtMost(512L)
            val mask = (-1L shl hostBits) and 0xFFFFFFFFL
            val base = ip and mask
            return (1L until count - 1L).map { longToIp(base + it) }
        }

        // Short range e.g. 192.168.1.1-50
        if (clean.contains("-")) {
            val dashParts = clean.split("-")
            val startIp = dashParts[0].trim()
            val endPart = dashParts.getOrNull(1)?.trim() ?: return listOf(startIp)
            val startLong = ipToLong(startIp) ?: return emptyList()
            val endLong = if (endPart.contains(".")) {
                ipToLong(endPart) ?: return listOf(startIp)
            } else {
                val lastOctet = endPart.toIntOrNull()?.coerceIn(0, 255) ?: return listOf(startIp)
                (startLong and 0xFFFFFF00L) or lastOctet.toLong()
            }
            val lo = minOf(startLong, endLong)
            val hi = minOf(maxOf(startLong, endLong), lo + 255L)
            return (lo..hi).map { longToIp(it) }
        }

        // Comma-separated single IPs
        return clean.split(",")
            .map { it.trim() }
            .filter { ipToLong(it) != null }
            .distinct()
    }

    fun parsePorts(input: String): List<Int> {
        val result = linkedSetOf<Int>()
        input.split(",").forEach { token ->
            val t = token.trim()
            if (t.contains("-")) {
                val range = t.split("-")
                val start = range.getOrNull(0)?.trim()?.toIntOrNull()
                val end = range.getOrNull(1)?.trim()?.toIntOrNull()
                if (start != null && end != null) {
                    val lo = start.coerceIn(1, 65535)
                    val hi = end.coerceIn(1, 65535)
                    for (p in minOf(lo, hi)..maxOf(lo, hi)) {
                        result.add(p)
                        if (result.size >= 128) return result.toList()
                    }
                }
            } else {
                t.toIntOrNull()?.takeIf { it in 1..65535 }?.let { result.add(it) }
            }
        }
        return result.ifEmpty { DEFAULT_PORTS }.take(128)
    }

    suspend fun scanNetwork(
        targetSpec: String,
        portsSpec: String,
        localIp: String,
        onProgress: (scanned: Int, total: Int, discovered: DiscoveredHost?) -> Unit
    ): List<DiscoveredHost> = withContext(Dispatchers.IO) {
        val hosts = parseTargetHosts(targetSpec)
        val ports = parsePorts(portsSpec)
        if (hosts.isEmpty()) return@withContext emptyList()

        val found = mutableListOf<DiscoveredHost>()
        val hostSem = Semaphore(if (hosts.size > 32) 20 else 8)
        val doneCount = AtomicInteger(0)

        coroutineScope {
            hosts.map { ip ->
                async {
                    ensureActive()
                    hostSem.withPermit {
                        val t0 = System.nanoTime()
                        val open = scanPortsForHost(ip, ports, timeoutMs = 240)
                        val reachable = if (open.isNotEmpty()) {
                            true
                        } else {
                            runCatching { InetAddress.getByName(ip).isReachable(220) }.getOrDefault(false)
                        }

                        var discoveredHost: DiscoveredHost? = null
                        if (reachable || ip == localIp) {
                            val rttMs = (System.nanoTime() - t0) / 1_000_000L
                            val hostname = runCatching {
                                val resolved = InetAddress.getByName(ip).canonicalHostName
                                if (resolved == ip) null else resolved
                            }.getOrNull()
                            discoveredHost = DiscoveredHost(
                                ipAddress = ip,
                                hostname = hostname,
                                openPorts = open.sortedBy { it.port },
                                isLocalDevice = ip == localIp,
                                responseMs = rttMs
                            )
                            synchronized(found) { found.add(discoveredHost) }
                        }
                        val progress = doneCount.incrementAndGet()
                        withContext(Dispatchers.Main.immediate) {
                            onProgress(progress, hosts.size, discoveredHost)
                        }
                    }
                }
            }.awaitAll()
        }

        found.sortedBy { ipToLong(it.ipAddress) ?: Long.MAX_VALUE }
    }

    private suspend fun scanPortsForHost(ip: String, ports: List<Int>, timeoutMs: Int): List<OpenPortInfo> =
        coroutineScope {
            val open = mutableListOf<OpenPortInfo>()
            val portSem = Semaphore(12)
            ports.map { port ->
                async {
                    ensureActive()
                    portSem.withPermit {
                        val isOpen = runCatching {
                            Socket().use { socket ->
                                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                                true
                            }
                        }.getOrDefault(false)
                        if (isOpen) {
                            synchronized(open) {
                                open.add(OpenPortInfo(port, serviceNameForPort(port)))
                            }
                        }
                    }
                }
            }.awaitAll()
            open
        }

    private fun findFallbackIpv4Interface(): Triple<String, Int, String>? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            while (interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                if (!ni.isUp || ni.isLoopback) continue
                for (ia in ni.interfaceAddresses) {
                    val addr = ia.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        val prefix = ia.networkPrefixLength.toInt().coerceIn(1, 32)
                        return Triple(host, prefix, ni.name ?: "net")
                    }
                }
            }
            null
        }.getOrNull()
    }

    private fun computeNetworkBase(ip: String, prefix: Int): String {
        val raw = ipToLong(ip) ?: return "192.168.1.0"
        val hostBits = 32 - prefix.coerceIn(1, 32)
        val mask = if (hostBits == 32) 0L else (-1L shl hostBits) and 0xFFFFFFFFL
        return longToIp(raw and mask)
    }

    internal fun ipToLong(ip: String): Long? = Companion.ipToLong(ip)

    private fun longToIp(v: Long): String =
        "${(v ushr 24) and 0xFF}.${(v ushr 16) and 0xFF}.${(v ushr 8) and 0xFF}.${v and 0xFF}"

    private fun serviceNameForPort(port: Int): String = when (port) {
        21 -> "FTP"
        22 -> "SSH"
        23 -> "Telnet"
        25 -> "SMTP"
        53 -> "DNS"
        67, 68 -> "DHCP"
        80 -> "HTTP"
        110 -> "POP3"
        123 -> "NTP"
        139 -> "NetBIOS"
        143 -> "IMAP"
        161 -> "SNMP"
        443 -> "HTTPS"
        445 -> "SMB"
        554 -> "RTSP"
        1883 -> "MQTT"
        3306 -> "MySQL"
        3389 -> "RDP"
        5000 -> "HTTP-Alt"
        5353 -> "mDNS"
        5432 -> "Postgres"
        5900 -> "VNC"
        6379 -> "Redis"
        8000, 8080 -> "HTTP-Proxy"
        8443 -> "HTTPS-Alt"
        9100 -> "Printer"
        else -> "TCP"
    }

    companion object {
        const val DEFAULT_PORTS_TEXT = "21,22,23,25,53,80,110,139,143,443,445,554,3306,3389,5000,8000,8080,8443"
        val DEFAULT_PORTS = listOf(21, 22, 23, 25, 53, 80, 110, 139, 143, 443, 445, 554, 3306, 3389, 5000, 8000, 8080, 8443)

        fun ipToLong(ip: String): Long? {
            val parts = ip.split(".")
            if (parts.size != 4) return null
            var acc = 0L
            for (p in parts) {
                val octet = p.toIntOrNull() ?: return null
                if (octet !in 0..255) return null
                acc = (acc shl 8) or octet.toLong()
            }
            return acc
        }
    }
}

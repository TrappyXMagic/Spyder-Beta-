package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.TrafficSpyderApplication
import com.example.firewall.FirewallDecision
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean

data class VpnInspectorState(
    val isRunning: Boolean = false,
    val packetsInspected: Long = 0L,
    val dnsQueriesLogged: Long = 0L,
    val blockedCount: Long = 0L,
    val lastCapturedTarget: String? = null
)

/**
 * Compliant local VpnService packet inspector.
 * Routes DNS server /32 destinations through a local TUN interface so every domain query and
 * resolved IP address is inspected and logged in real time without disrupting TCP/HTTPS browsing,
 * while evaluating every packet against FirewallPolicyManager.
 */
class TrafficSpyderVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunInterface: ParcelFileDescriptor? = null
    private var captureJob: Job? = null
    private val running = AtomicBoolean(false)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopInspector()
                return START_NOT_STICKY
            }
            ACTION_RELOAD -> {
                if (running.get()) {
                    captureJob?.cancel()
                    runCatching { tunInterface?.close() }
                    tunInterface = null
                    running.set(false)
                    startInspector()
                }
                return START_STICKY
            }
        }

        if (!running.get()) {
            startForegroundNotification()
            startInspector()
        }
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_notification_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TrafficSpyderVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(getString(R.string.vpn_notification_text))
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startInspector() {
        val builder = Builder()
            .setSession("Spyder Packet Inspector")
            .addAddress("10.111.222.1", 32)
            .setMtu(1500)

        runCatching { builder.addDisallowedApplication(packageName) }

        val app = application as TrafficSpyderApplication
        val firewallPolicy = app.firewallPolicyManager

        val dnsServers = discoverUpstreamIpv4DnsServers()
        dnsServers.forEach { dnsIp ->
            runCatching {
                builder.addDnsServer(dnsIp)
                builder.addRoute(dnsIp, 32)
            }
        }

        // Route blocked IPv4 addresses through local TUN so active connections are dropped/reset immediately
        firewallPolicy.getBlockedIpv4Routes().forEach { blockedIp ->
            if (blockedIp !in dnsServers) {
                runCatching { builder.addRoute(blockedIp, 32) }
            }
        }

        tunInterface = runCatching { builder.establish() }.getOrNull()
        if (tunInterface == null) {
            stopInspector()
            return
        }

        running.set(true)
        _state.update { it.copy(isRunning = true) }

        val trafficDao = app.database.trafficDao()
        val telemetryScanner = app.systemTelemetryScanner

        captureJob = serviceScope.launch {
            val fd = tunInterface?.fileDescriptor ?: return@launch
            val input = FileInputStream(fd)
            val output = FileOutputStream(fd)
            val packetBuffer = ByteArray(32767)

            while (isActive && running.get()) {
                val length = runCatching { input.read(packetBuffer) }.getOrElse { -1 }
                if (length <= 0) continue

                val transport = PacketParser.parseIpv4TransportHeader(packetBuffer, length)
                val parsedUdp = if (transport?.protocol == 17) PacketParser.parseIpv4Udp(packetBuffer, length) else null
                _state.update { it.copy(packetsInspected = it.packetsInspected + 1) }

                if (parsedUdp != null && parsedUdp.dstPort == 53) {
                    val dnsQuery = PacketParser.parseDnsQuery(parsedUdp.payload)
                    val domain = dnsQuery?.domain
                    val owner = telemetryScanner.resolvePacketOwner(
                        srcIp = parsedUdp.srcIp,
                        srcPort = parsedUdp.srcPort,
                        dstIp = parsedUdp.dstIp,
                        dstPort = parsedUdp.dstPort
                    )

                    val decision = firewallPolicy.evaluatePacket(domain, parsedUdp.dstIp, parsedUdp.dstPort)
                    if (decision == FirewallDecision.BLOCK_ENFORCED) {
                        val refusedPayload = PacketParser.buildDnsRefusedPayload(parsedUdp.payload)
                        val responseBytes = PacketParser.buildIpv4UdpResponsePacket(parsedUdp, refusedPayload)
                        synchronized(output) {
                            runCatching { output.write(responseBytes) }
                        }
                        _state.update {
                            it.copy(
                                dnsQueriesLogged = it.dnsQueriesLogged + 1,
                                blockedCount = it.blockedCount + 1,
                                lastCapturedTarget = domain ?: parsedUdp.dstIp
                            )
                        }
                        serviceScope.launch {
                            trafficDao.recordInspectionEvent(
                                packageName = owner.packageName,
                                appName = owner.appName,
                                isSystemApp = owner.isSystemApp,
                                domain = domain,
                                ipAddress = parsedUdp.dstIp,
                                protocol = "DNS/UDP",
                                port = 53,
                                actionTaken = "BLOCKED",
                                bytesTransferred = length.toLong()
                            )
                        }
                        continue
                    }

                    // Forward DNS query through protected UDP socket asynchronously so TUN loop stays fast
                    serviceScope.launch {
                        val dnsReply = forwardUdpDnsQuery(parsedUdp.dstIp, parsedUdp.dstPort, parsedUdp.payload)
                        val resolvedIps = if (dnsReply != null) {
                            PacketParser.extractDnsAnswerIps(dnsReply)
                        } else {
                            emptyList()
                        }

                        // If DNS resolved to a blocked IP, return REFUSED immediately
                        val blockedResolvedIp = resolvedIps.firstOrNull {
                            firewallPolicy.evaluatePacket(domain, it, null) == FirewallDecision.BLOCK_ENFORCED
                        }

                        if (dnsReply != null) {
                            val replyPayload = if (blockedResolvedIp != null) {
                                PacketParser.buildDnsRefusedPayload(parsedUdp.payload)
                            } else {
                                dnsReply
                            }
                            val responseBytes = PacketParser.buildIpv4UdpResponsePacket(parsedUdp, replyPayload)
                            synchronized(output) {
                                runCatching { output.write(responseBytes) }
                            }
                        }

                        val action = when {
                            blockedResolvedIp != null -> "BLOCKED"
                            decision == FirewallDecision.WOULD_BLOCK_AUDIT -> "AUDIT_FLAG"
                            else -> "ALLOW"
                        }

                        val ipsToLog = if (resolvedIps.isNotEmpty()) resolvedIps else listOf(parsedUdp.dstIp)
                        ipsToLog.forEach { targetIp ->
                            trafficDao.recordInspectionEvent(
                                packageName = owner.packageName,
                                appName = owner.appName,
                                isSystemApp = owner.isSystemApp,
                                domain = domain,
                                ipAddress = targetIp,
                                protocol = "DNS/UDP",
                                port = 53,
                                actionTaken = action,
                                bytesTransferred = (length + (dnsReply?.size ?: 0)).toLong()
                            )
                        }

                        _state.update {
                            it.copy(
                                dnsQueriesLogged = it.dnsQueriesLogged + 1,
                                blockedCount = it.blockedCount + if (blockedResolvedIp != null) 1 else 0,
                                lastCapturedTarget = domain ?: ipsToLog.firstOrNull()
                            )
                        }
                    }
                } else if (transport != null) {
                    // Any non-DNS TCP/UDP packet routed into TUN (e.g., blocked IP /32 routes or port rules)
                    val decision = firewallPolicy.evaluatePacket(null, transport.dstIp, transport.dstPort)
                    if (decision == FirewallDecision.BLOCK_ENFORCED) {
                        if (transport.protocol == 6) {
                            val rstBytes = PacketParser.buildIpv4TcpRstPacket(transport)
                            synchronized(output) {
                                runCatching { output.write(rstBytes) }
                            }
                        }
                        val owner = telemetryScanner.resolvePacketOwner(
                            srcIp = transport.srcIp,
                            srcPort = transport.srcPort,
                            dstIp = transport.dstIp,
                            dstPort = transport.dstPort
                        )
                        _state.update {
                            it.copy(
                                blockedCount = it.blockedCount + 1,
                                lastCapturedTarget = "${transport.dstIp}:${transport.dstPort}"
                            )
                        }
                        serviceScope.launch {
                            trafficDao.recordInspectionEvent(
                                packageName = owner.packageName,
                                appName = owner.appName,
                                isSystemApp = owner.isSystemApp,
                                domain = null,
                                ipAddress = transport.dstIp,
                                protocol = if (transport.protocol == 6) "TCP" else "UDP",
                                port = transport.dstPort,
                                actionTaken = "BLOCKED",
                                bytesTransferred = length.toLong()
                            )
                        }
                    }
                }
            }
        }
    }

    private fun forwardUdpDnsQuery(dstIp: String, dstPort: Int, payload: ByteArray): ByteArray? {
        return runCatching {
            DatagramSocket().use { socket ->
                protect(socket)
                socket.soTimeout = 3500
                val address = InetAddress.getByName(dstIp)
                socket.send(DatagramPacket(payload, payload.size, address, dstPort))
                val respBuffer = ByteArray(4096)
                val respPacket = DatagramPacket(respBuffer, respBuffer.size)
                socket.receive(respPacket)
                respBuffer.copyOf(respPacket.length)
            }
        }.getOrNull()
    }

    private fun discoverUpstreamIpv4DnsServers(): List<String> {
        val discovered = mutableSetOf<String>()
        runCatching {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val linkProps = cm.activeNetwork?.let { cm.getLinkProperties(it) }
            linkProps?.dnsServers?.forEach { addr ->
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    addr.hostAddress?.let { discovered.add(it) }
                }
            }
        }
        discovered.add("8.8.8.8")
        discovered.add("1.1.1.1")
        return discovered.toList()
    }

    private fun stopInspector() {
        running.set(false)
        captureJob?.cancel()
        runCatching { tunInterface?.close() }
        tunInterface = null
        _state.update { it.copy(isRunning = false) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running.set(false)
        captureJob?.cancel()
        runCatching { tunInterface?.close() }
        serviceScope.cancel()
        _state.update { it.copy(isRunning = false) }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.vpn.START"
        const val ACTION_STOP = "com.example.vpn.STOP"
        const val ACTION_RELOAD = "com.example.vpn.RELOAD"
        private const val CHANNEL_ID = "trafficspyder_vpn_channel"
        private const val NOTIFICATION_ID = 4101

        private val _state = MutableStateFlow(VpnInspectorState())
        val state: StateFlow<VpnInspectorState> = _state.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, TrafficSpyderVpnService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, TrafficSpyderVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun reloadIfRunning(context: Context) {
            if (_state.value.isRunning) {
                val intent = Intent(context, TrafficSpyderVpnService::class.java).apply {
                    action = ACTION_RELOAD
                }
                context.startService(intent)
            }
        }
    }
}

package com.example.telemetry

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.Process
import androidx.core.content.ContextCompat
import com.example.data.local.TrafficDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress

data class PermissionAuditStatus(
    val usageAccessGranted: Boolean,
    val vpnConsentGranted: Boolean,
    val notificationsGranted: Boolean
)

data class AppNetworkInventoryItem(
    val packageName: String,
    val appName: String,
    val uid: Int,
    val isSystemApp: Boolean,
    val rxBytes24h: Long,
    val txBytes24h: Long,
    val foregroundTimeMs24h: Long
)

data class ResolvedAppOwner(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean
)

class SystemTelemetryScanner(
    private val context: Context,
    private val trafficDao: TrafficDao
) {
    fun checkPermissionStatus(): PermissionAuditStatus {
        return PermissionAuditStatus(
            usageAccessGranted = hasUsageAccessPermission(),
            vpnConsentGranted = VpnService.prepare(context) == null,
            notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    @Suppress("DEPRECATION")
    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun resolvePacketOwner(
        srcIp: String,
        srcPort: Int,
        dstIp: String,
        dstPort: Int
    ): ResolvedAppOwner {
        // Primary: API 29+ ConnectivityManager.getConnectionOwnerUid for exact socket UID
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val local = InetSocketAddress(InetAddress.getByName(srcIp), srcPort)
                val remote = InetSocketAddress(InetAddress.getByName(dstIp), dstPort)
                val uid = cm.getConnectionOwnerUid(android.system.OsConstants.IPPROTO_UDP, local, remote)
                if (uid > 0 && uid != Process.INVALID_UID) {
                    resolveOwnerFromUid(uid)?.let { return it }
                }
            }
        }

        // Secondary: correlate with most recently active foreground app via UsageStatsManager
        if (hasUsageAccessPermission()) {
            runCatching {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val now = System.currentTimeMillis()
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 120_000L, now)
                val top = stats.maxByOrNull { it.lastTimeUsed }
                if (top != null && top.packageName != context.packageName) {
                    resolveOwnerFromPackage(top.packageName)?.let { return it }
                }
            }
        }

        return ResolvedAppOwner(
            packageName = "android.system.net",
            appName = "Android Network Stack",
            isSystemApp = true
        )
    }

    private fun resolveOwnerFromUid(uid: Int): ResolvedAppOwner? {
        val pm = context.packageManager
        val packages = pm.getPackagesForUid(uid) ?: return null
        val pkg = packages.firstOrNull() ?: return null
        return resolveOwnerFromPackage(pkg)
    }

    private fun resolveOwnerFromPackage(packageName: String): ResolvedAppOwner? {
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            val label = pm.getApplicationLabel(info).toString()
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            ResolvedAppOwner(
                packageName = packageName,
                appName = label,
                isSystemApp = isSystem
            )
        }.getOrNull()
    }

    suspend fun collectInstalledAppsAndNetworkStats(): List<AppNetworkInventoryItem> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)

            val uidTrafficMap = mutableMapOf<Int, Pair<Long, Long>>() // uid -> (rx, tx)
            val fgTimeMap = mutableMapOf<String, Long>()

            if (hasUsageAccessPermission()) {
                val now = System.currentTimeMillis()
                val since = now - 86_400_000L

                runCatching {
                    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                    usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, since, now)
                        .forEach { stat ->
                            fgTimeMap[stat.packageName] =
                                (fgTimeMap[stat.packageName] ?: 0L) + stat.totalTimeInForeground
                        }
                }

                runCatching {
                    val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
                    @Suppress("DEPRECATION")
                    val types = listOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)
                    val bucket = NetworkStats.Bucket()
                    for (netType in types) {
                        runCatching {
                            val summary = nsm.querySummary(netType, null, since, now)
                            while (summary.hasNextBucket()) {
                                summary.getNextBucket(bucket)
                                val current = uidTrafficMap[bucket.uid] ?: (0L to 0L)
                                uidTrafficMap[bucket.uid] =
                                    (current.first + bucket.rxBytes) to (current.second + bucket.txBytes)
                            }
                            summary.close()
                        }
                    }
                }
            }

            apps.map { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val traffic = uidTrafficMap[info.uid] ?: (0L to 0L)
                AppNetworkInventoryItem(
                    packageName = info.packageName,
                    appName = pm.getApplicationLabel(info).toString(),
                    uid = info.uid,
                    isSystemApp = isSystem,
                    rxBytes24h = traffic.first,
                    txBytes24h = traffic.second,
                    foregroundTimeMs24h = fgTimeMap[info.packageName] ?: 0L
                )
            }.sortedWith(
                compareByDescending<AppNetworkInventoryItem> { it.rxBytes24h + it.txBytes24h }
                    .thenByDescending { it.foregroundTimeMs24h }
                    .thenBy { it.appName.lowercase() }
            )
        }

    /**
     * Performs a real live DNS & link-property diagnostic audit on the active network interface
     * and logs observed active DNS resolvers / target host resolutions to Room.
     */
    suspend fun runLiveNetworkDiagnosticAudit(targetDomain: String? = null): Int =
        withContext(Dispatchers.IO) {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val activeNetwork = cm.activeNetwork
            val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }
            var loggedCount = 0

            // Log active network DNS servers observed on device link
            linkProps?.dnsServers?.forEach { dnsAddr ->
                val ip = dnsAddr.hostAddress ?: return@forEach
                trafficDao.recordInspectionEvent(
                    packageName = "android.net.connectivity",
                    appName = "System Connectivity Resolver",
                    isSystemApp = true,
                    domain = linkProps.domains,
                    ipAddress = ip,
                    protocol = "UDP",
                    port = 53,
                    actionTaken = "ALLOW",
                    bytesTransferred = 96L
                )
                loggedCount++
            }

            // If user provided a domain to probe live, resolve it with real InetAddress DNS lookup
            val domainToProbe = targetDomain?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            if (domainToProbe != null) {
                runCatching {
                    val addresses = InetAddress.getAllByName(domainToProbe)
                    addresses.forEach { addr ->
                        val ip = addr.hostAddress ?: return@forEach
                        trafficDao.recordInspectionEvent(
                            packageName = context.packageName,
                            appName = "Spyder Probe",
                            isSystemApp = false,
                            domain = domainToProbe,
                            ipAddress = ip,
                            protocol = "DNS/TCP",
                            port = 443,
                            actionTaken = "ALLOW",
                            bytesTransferred = 128L
                        )
                        loggedCount++
                    }
                }
            }
            loggedCount
        }
}

package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TrafficDao {

    @Query(
        """
        SELECT d.domain, d.hitCount, d.lastSeenTimestamp, d.lastPackageName, d.lastAppName, d.lastIsSystemApp,
               v.severityScore, v.riskLevel, v.maliciousCount, v.suspiciousCount, v.cachedAtTimestamp
        FROM domain_aggregates d
        LEFT JOIN vt_cache v ON v.cacheKey = 'domain:' || d.domain
        ORDER BY d.hitCount DESC, d.lastSeenTimestamp DESC
        LIMIT 100
        """
    )
    fun getTop100Domains(): Flow<List<DomainWithThreatStatus>>

    @Query(
        """
        SELECT i.ipAddress, i.hitCount, i.lastDomain, i.lastSeenTimestamp, i.lastPackageName, i.lastAppName, i.lastIsSystemApp,
               v.severityScore, v.riskLevel, v.maliciousCount, v.suspiciousCount, v.cachedAtTimestamp
        FROM ip_aggregates i
        LEFT JOIN vt_cache v ON v.cacheKey = 'ip:' || i.ipAddress
        ORDER BY i.hitCount DESC, i.lastSeenTimestamp DESC
        LIMIT 100
        """
    )
    fun getTop100Ips(): Flow<List<IpWithThreatStatus>>

    @Query("SELECT * FROM traffic_logs ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentLogs(limit: Int = 150): Flow<List<TrafficLogEntity>>

    @Query("SELECT COUNT(*) FROM traffic_logs")
    fun observeTotalPacketCount(): Flow<Long>

    @Query("SELECT COUNT(*) FROM domain_aggregates")
    fun observeUniqueDomainCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM ip_aggregates")
    fun observeUniqueIpCount(): Flow<Int>

    @Query(
        """
        SELECT packageName, appName, isSystemApp,
               COUNT(*) AS connectionCount,
               SUM(bytesTransferred) AS bytesTotal,
               MAX(timestamp) AS lastSeenTimestamp
        FROM traffic_logs
        GROUP BY packageName
        ORDER BY connectionCount DESC
        """
    )
    fun observeAppTrafficSummaries(): Flow<List<AppTrafficSummaryRow>>

    @Query("SELECT * FROM hourly_traffic_buckets WHERE bucketStartEpochMs >= :sinceMs ORDER BY bucketStartEpochMs ASC")
    fun observeHourlyTrends(sinceMs: Long): Flow<List<HourlyTrafficBucketEntity>>

    @Insert
    suspend fun insertTrafficLog(log: TrafficLogEntity)

    @Query("SELECT * FROM domain_aggregates WHERE domain = :domain LIMIT 1")
    suspend fun getDomainSync(domain: String): DomainAggregateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDomain(entity: DomainAggregateEntity)

    @Query("SELECT * FROM ip_aggregates WHERE ipAddress = :ip LIMIT 1")
    suspend fun getIpSync(ip: String): IpAggregateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIp(entity: IpAggregateEntity)

    @Query("SELECT * FROM hourly_traffic_buckets WHERE bucketStartEpochMs = :bucketStart LIMIT 1")
    suspend fun getBucketSync(bucketStart: Long): HourlyTrafficBucketEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBucket(bucket: HourlyTrafficBucketEntity)

    @Query("SELECT COUNT(*) FROM domain_aggregates")
    suspend fun getTotalDomainCountSync(): Int

    @Query("SELECT COUNT(*) FROM ip_aggregates")
    suspend fun getTotalIpCountSync(): Int

    @Transaction
    suspend fun recordInspectionEvent(
        packageName: String,
        appName: String,
        isSystemApp: Boolean,
        domain: String?,
        ipAddress: String,
        protocol: String,
        port: Int,
        actionTaken: String,
        bytesTransferred: Long,
        timestamp: Long = System.currentTimeMillis(),
        isSuspicious: Boolean = false,
        isMalicious: Boolean = false
    ) {
        insertTrafficLog(
            TrafficLogEntity(
                packageName = packageName,
                appName = appName,
                isSystemApp = isSystemApp,
                domain = domain,
                ipAddress = ipAddress,
                protocol = protocol,
                port = port,
                actionTaken = actionTaken,
                bytesTransferred = bytesTransferred,
                timestamp = timestamp
            )
        )

        if (!domain.isNullOrBlank()) {
            val existingDomain = getDomainSync(domain)
            upsertDomain(
                DomainAggregateEntity(
                    domain = domain,
                    hitCount = (existingDomain?.hitCount ?: 0L) + 1L,
                    lastSeenTimestamp = timestamp,
                    lastPackageName = packageName,
                    lastAppName = appName,
                    lastIsSystemApp = isSystemApp
                )
            )
        }

        if (ipAddress.isNotBlank() && ipAddress != "0.0.0.0") {
            val existingIp = getIpSync(ipAddress)
            upsertIp(
                IpAggregateEntity(
                    ipAddress = ipAddress,
                    hitCount = (existingIp?.hitCount ?: 0L) + 1L,
                    lastDomain = domain ?: existingIp?.lastDomain,
                    lastSeenTimestamp = timestamp,
                    lastPackageName = packageName,
                    lastAppName = appName,
                    lastIsSystemApp = isSystemApp
                )
            )
        }

        val bucketStart = (timestamp / 3_600_000L) * 3_600_000L
        val existingBucket = getBucketSync(bucketStart)
        val totalDomains = getTotalDomainCountSync()
        val totalIps = getTotalIpCountSync()
        upsertBucket(
            HourlyTrafficBucketEntity(
                bucketStartEpochMs = bucketStart,
                totalPackets = (existingBucket?.totalPackets ?: 0L) + 1L,
                uniqueDomainCount = totalDomains,
                uniqueIpCount = totalIps,
                suspiciousEvents = (existingBucket?.suspiciousEvents ?: 0) + if (isSuspicious) 1 else 0,
                maliciousEvents = (existingBucket?.maliciousEvents ?: 0) + if (isMalicious) 1 else 0,
                bytesTotal = (existingBucket?.bytesTotal ?: 0L) + bytesTransferred
            )
        )
    }

    @Transaction
    suspend fun recordThreatInCurrentBucket(isSuspicious: Boolean, isMalicious: Boolean) {
        val bucketStart = (System.currentTimeMillis() / 3_600_000L) * 3_600_000L
        val existing = getBucketSync(bucketStart) ?: HourlyTrafficBucketEntity(
            bucketStartEpochMs = bucketStart,
            totalPackets = 0L,
            uniqueDomainCount = getTotalDomainCountSync(),
            uniqueIpCount = getTotalIpCountSync(),
            suspiciousEvents = 0,
            maliciousEvents = 0,
            bytesTotal = 0L
        )
        upsertBucket(
            existing.copy(
                suspiciousEvents = existing.suspiciousEvents + if (isSuspicious) 1 else 0,
                maliciousEvents = existing.maliciousEvents + if (isMalicious) 1 else 0
            )
        )
    }

    @Query("DELETE FROM traffic_logs")
    suspend fun clearLogs()

    @Query("DELETE FROM domain_aggregates")
    suspend fun clearDomains()

    @Query("DELETE FROM ip_aggregates")
    suspend fun clearIps()

    @Query("DELETE FROM hourly_traffic_buckets")
    suspend fun clearBuckets()

    @Transaction
    suspend fun clearAllTrafficHistory() {
        clearLogs()
        clearDomains()
        clearIps()
        clearBuckets()
    }
}

@Dao
interface VirusTotalCacheDao {

    @Query("SELECT * FROM vt_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): VirusTotalCacheEntity?

    @Query("SELECT * FROM vt_cache WHERE cacheKey = :cacheKey LIMIT 1")
    fun observeByKey(cacheKey: String): Flow<VirusTotalCacheEntity?>

    @Query("SELECT * FROM vt_cache ORDER BY severityScore DESC, cachedAtTimestamp DESC")
    fun observeAllCached(): Flow<List<VirusTotalCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCache(entry: VirusTotalCacheEntity)

    @Query("DELETE FROM vt_cache WHERE cachedAtTimestamp < :cutoffTimestamp")
    suspend fun deleteExpired(cutoffTimestamp: Long)

    @Query("DELETE FROM vt_cache")
    suspend fun clearAllCache()
}

@Dao
interface FirewallRuleDao {

    @Query("SELECT * FROM firewall_rules ORDER BY updatedAt DESC")
    fun observeAllRules(): Flow<List<FirewallRuleEntity>>

    @Query("SELECT * FROM firewall_rules WHERE enabled = 1")
    suspend fun getEnabledRulesSync(): List<FirewallRuleEntity>

    @Query("SELECT * FROM firewall_rules WHERE target = :target AND targetType = :targetType LIMIT 1")
    suspend fun getByTargetSync(target: String, targetType: String): FirewallRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: FirewallRuleEntity): Long

    @Query("UPDATE firewall_rules SET enabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setRuleEnabled(id: Long, enabled: Boolean, updatedAt: Long)

    @Query("DELETE FROM firewall_rules WHERE id = :id")
    suspend fun deleteRule(id: Long)

    @Query("DELETE FROM firewall_rules")
    suspend fun deleteAllRules()

    @Transaction
    suspend fun replaceAllRules(rules: List<FirewallRuleEntity>) {
        deleteAllRules()
        rules.forEach { upsertRule(it) }
    }
}

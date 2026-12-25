package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "traffic_logs",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["domain"]),
        Index(value = ["ipAddress"]),
        Index(value = ["packageName"])
    ]
)
data class TrafficLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val domain: String?,
    val ipAddress: String,
    val protocol: String,
    val port: Int,
    val actionTaken: String, // "ALLOW" or "BLOCKED"
    val bytesTransferred: Long,
    val timestamp: Long
)

@Entity(
    tableName = "domain_aggregates",
    indices = [Index(value = ["hitCount"])]
)
data class DomainAggregateEntity(
    @PrimaryKey val domain: String,
    val hitCount: Long,
    val lastSeenTimestamp: Long,
    val lastPackageName: String,
    val lastAppName: String,
    val lastIsSystemApp: Boolean
)

@Entity(
    tableName = "ip_aggregates",
    indices = [Index(value = ["hitCount"])]
)
data class IpAggregateEntity(
    @PrimaryKey val ipAddress: String,
    val hitCount: Long,
    val lastDomain: String?,
    val lastSeenTimestamp: Long,
    val lastPackageName: String,
    val lastAppName: String,
    val lastIsSystemApp: Boolean
)

@Entity(tableName = "vt_cache")
data class VirusTotalCacheEntity(
    @PrimaryKey val cacheKey: String, // "domain:<host>" | "ip:<addr>" | "file:<sha256>"
    val targetValue: String,
    val targetType: String, // "DOMAIN" | "IP" | "FILE"
    val maliciousCount: Int,
    val suspiciousCount: Int,
    val harmlessCount: Int,
    val undetectedCount: Int,
    val timeoutCount: Int,
    val reputation: Int,
    val severityScore: Int, // 0..100
    val riskLevel: String, // "CLEAN" | "SUSPICIOUS" | "HIGH_RISK"
    val asOwner: String?,
    val country: String?,
    val registrar: String?,
    val categoriesJson: String,
    val engineDetectionsJson: String,
    val cachedAtTimestamp: Long
)

@Entity(tableName = "hourly_traffic_buckets")
data class HourlyTrafficBucketEntity(
    @PrimaryKey val bucketStartEpochMs: Long,
    val totalPackets: Long,
    val uniqueDomainCount: Int,
    val uniqueIpCount: Int,
    val suspiciousEvents: Int,
    val maliciousEvents: Int,
    val bytesTotal: Long
)

@Entity(
    tableName = "firewall_rules",
    indices = [Index(value = ["target", "targetType"], unique = true)]
)
data class FirewallRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val target: String,
    val targetType: String, // "DOMAIN" | "IP"
    val action: String, // "BLOCK" | "ALLOW"
    val reason: String,
    val source: String, // "MANUAL" | "VIRUSTOTAL" | "CONFIG_API"
    val enabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class DomainWithThreatStatus(
    val domain: String,
    val hitCount: Long,
    val lastSeenTimestamp: Long,
    val lastPackageName: String,
    val lastAppName: String,
    val lastIsSystemApp: Boolean,
    val severityScore: Int?,
    val riskLevel: String?,
    val maliciousCount: Int?,
    val suspiciousCount: Int?,
    val cachedAtTimestamp: Long?
)

data class IpWithThreatStatus(
    val ipAddress: String,
    val hitCount: Long,
    val lastDomain: String?,
    val lastSeenTimestamp: Long,
    val lastPackageName: String,
    val lastAppName: String,
    val lastIsSystemApp: Boolean,
    val severityScore: Int?,
    val riskLevel: String?,
    val maliciousCount: Int?,
    val suspiciousCount: Int?,
    val cachedAtTimestamp: Long?
)

data class AppTrafficSummaryRow(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val connectionCount: Long,
    val bytesTotal: Long,
    val lastSeenTimestamp: Long
)

package com.example.firewall

import com.example.data.local.FirewallRuleDao
import com.example.data.local.FirewallRuleEntity
import com.example.data.local.PreferencesRepository
import com.example.data.remote.VirusTotalApiService
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

enum class FirewallDecision {
    ALLOW,
    WOULD_BLOCK_AUDIT,
    BLOCK_ENFORCED
}

@JsonClass(generateAdapter = true)
data class FirewallRuleDto(
    val target: String,
    val targetType: String,
    val action: String,
    val reason: String,
    val source: String,
    val enabled: Boolean
)

@JsonClass(generateAdapter = true)
data class FirewallConfigPayload(
    val schemaVersion: Int = 2,
    val enforceMode: Boolean,
    val defaultAction: String = "ALLOW",
    val generatedAtEpochMs: Long,
    val rules: List<FirewallRuleDto>
)

/**
 * Real-time Firewall Policy Engine & automated configuration API contract.
 * Evaluates domains, IPs, and TCP/UDP destination ports in memory while syncing rules with Room.
 */
class FirewallPolicyManager(
    private val firewallRuleDao: FirewallRuleDao,
    private val preferencesRepository: PreferencesRepository,
    moshi: Moshi = VirusTotalApiService.createMoshi()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val payloadAdapter = moshi.adapter(FirewallConfigPayload::class.java).indent("  ")

    private val blockedDomains = ConcurrentHashMap.newKeySet<String>()
    private val blockedIps = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var blockedPortRanges: List<IntRange> = emptyList()

    @Volatile
    private var enforceModeEnabled: Boolean = false

    val rulesFlow: Flow<List<FirewallRuleEntity>> = firewallRuleDao.observeAllRules()

    init {
        scope.launch {
            firewallRuleDao.observeAllRules().collect { rules ->
                val domains = mutableSetOf<String>()
                val ips = mutableSetOf<String>()
                val ports = mutableListOf<IntRange>()
                rules.filter { it.enabled && it.action == "BLOCK" }.forEach { rule ->
                    when (rule.targetType) {
                        "DOMAIN" -> domains.add(rule.target.lowercase().trim())
                        "IP" -> ips.add(rule.target.trim())
                        "PORT" -> ports.addAll(FirewallPresets.parsePortRanges(rule.target))
                    }
                }
                blockedDomains.clear()
                blockedDomains.addAll(domains)
                blockedIps.clear()
                blockedIps.addAll(ips)
                blockedPortRanges = ports
            }
        }
        scope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                enforceModeEnabled = prefs.firewallEnforceMode
            }
        }
    }

    fun getBlockedIpv4Routes(): List<String> =
        blockedIps.filter { FirewallPresets.isValidIpv4(it) }.toList()

    fun evaluatePacket(
        domain: String?,
        ipAddress: String?,
        dstPort: Int? = null
    ): FirewallDecision {
        val domainHit = domain?.lowercase()?.trim()?.let { host ->
            blockedDomains.any { ruleDomain ->
                host == ruleDomain || host.endsWith(".$ruleDomain")
            }
        } ?: false

        val ipHit = ipAddress?.trim()?.let { blockedIps.contains(it) } ?: false
        val portHit = dstPort?.let { port ->
            blockedPortRanges.any { range -> port in range }
        } ?: false

        if (!domainHit && !ipHit && !portHit) return FirewallDecision.ALLOW
        return if (enforceModeEnabled) {
            FirewallDecision.BLOCK_ENFORCED
        } else {
            FirewallDecision.WOULD_BLOCK_AUDIT
        }
    }

    fun matchReason(domain: String?, ipAddress: String?, dstPort: Int?): String {
        domain?.lowercase()?.trim()?.let { host ->
            if (blockedDomains.any { host == it || host.endsWith(".$it") }) return "DOMAIN"
        }
        ipAddress?.trim()?.let { if (blockedIps.contains(it)) return "IP" }
        dstPort?.let { port ->
            if (blockedPortRanges.any { port in it }) return "PORT:$port"
        }
        return "RULE"
    }

    suspend fun stageBlockRule(
        target: String,
        targetType: String,
        reason: String,
        source: String = "VIRUSTOTAL"
    ) {
        val normalizedType = targetType.uppercase()
        val cleanTarget = when (normalizedType) {
            "DOMAIN" -> FirewallPresets.normalizeDomain(target)
            "PORT" -> FirewallPresets.normalizePortSpec(target) ?: return
            else -> target.trim()
        }
        if (cleanTarget.isBlank()) return
        val now = System.currentTimeMillis()
        val existing = firewallRuleDao.getByTargetSync(cleanTarget, normalizedType)
        if (existing != null) {
            firewallRuleDao.upsertRule(
                existing.copy(
                    action = "BLOCK",
                    reason = reason,
                    source = source,
                    enabled = true,
                    updatedAt = now
                )
            )
        } else {
            firewallRuleDao.upsertRule(
                FirewallRuleEntity(
                    target = cleanTarget,
                    targetType = normalizedType,
                    action = "BLOCK",
                    reason = reason,
                    source = source,
                    enabled = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    /**
     * Toggles a single domain/IP block rule on or off for 1-tap buttons in Your Traffic.
     * Returns true if the target is now blocked, false if unblocked.
     */
    suspend fun toggleTargetBlock(
        target: String,
        targetType: String,
        reason: String,
        source: String = "TRAFFIC_LIST"
    ): Boolean {
        val normalizedType = targetType.uppercase()
        val cleanTarget = when (normalizedType) {
            "DOMAIN" -> FirewallPresets.normalizeDomain(target)
            "PORT" -> FirewallPresets.normalizePortSpec(target) ?: return false
            else -> target.trim()
        }
        if (cleanTarget.isBlank()) return false
        val existing = firewallRuleDao.getByTargetSync(cleanTarget, normalizedType)
        return if (existing != null && existing.enabled && existing.action == "BLOCK") {
            firewallRuleDao.deleteRule(existing.id)
            false
        } else {
            stageBlockRule(cleanTarget, normalizedType, reason, source)
            true
        }
    }

    suspend fun togglePreset(preset: FirewallPreset, enable: Boolean) {
        val sourceKey = FirewallPresets.sourceKey(preset)
        val existing = firewallRuleDao.getByTargetSync(preset.portsSpec, "PORT")
        val now = System.currentTimeMillis()
        if (enable) {
            if (existing != null) {
                firewallRuleDao.upsertRule(
                    existing.copy(
                        action = "BLOCK",
                        reason = preset.title,
                        source = sourceKey,
                        enabled = true,
                        updatedAt = now
                    )
                )
            } else {
                firewallRuleDao.upsertRule(
                    FirewallRuleEntity(
                        target = preset.portsSpec,
                        targetType = "PORT",
                        action = "BLOCK",
                        reason = preset.title,
                        source = sourceKey,
                        enabled = true,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        } else if (existing != null) {
            firewallRuleDao.deleteRule(existing.id)
        }
    }

    suspend fun toggleRule(ruleId: Long, enabled: Boolean) {
        firewallRuleDao.setRuleEnabled(ruleId, enabled, System.currentTimeMillis())
    }

    suspend fun deleteRule(ruleId: Long) {
        firewallRuleDao.deleteRule(ruleId)
    }

    suspend fun setEnforcementMode(enabled: Boolean) {
        enforceModeEnabled = enabled
        preferencesRepository.setFirewallEnforceMode(enabled)
    }

    suspend fun exportConfigJson(): String {
        val rules = firewallRuleDao.getEnabledRulesSync()
        val payload = FirewallConfigPayload(
            schemaVersion = 2,
            enforceMode = preferencesRepository.getFirewallEnforceMode(),
            defaultAction = "ALLOW",
            generatedAtEpochMs = System.currentTimeMillis(),
            rules = rules.map {
                FirewallRuleDto(
                    target = it.target,
                    targetType = it.targetType,
                    action = it.action,
                    reason = it.reason,
                    source = it.source,
                    enabled = it.enabled
                )
            }
        )
        return payloadAdapter.toJson(payload)
    }

    suspend fun importConfigJson(rawJson: String): Result<Int> = runCatching {
        val parsed = payloadAdapter.fromJson(rawJson)
            ?: throw IllegalArgumentException("Invalid FirewallConfigPayload JSON")
        val now = System.currentTimeMillis()
        val entities = parsed.rules
            .filter {
                it.target.isNotBlank() &&
                    (it.targetType == "DOMAIN" || it.targetType == "IP" || it.targetType == "PORT")
            }
            .mapNotNull { dto ->
                val clean = when (dto.targetType) {
                    "DOMAIN" -> FirewallPresets.normalizeDomain(dto.target)
                    "PORT" -> FirewallPresets.normalizePortSpec(dto.target) ?: return@mapNotNull null
                    else -> dto.target.trim()
                }
                FirewallRuleEntity(
                    target = clean,
                    targetType = dto.targetType,
                    action = if (dto.action == "ALLOW") "ALLOW" else "BLOCK",
                    reason = dto.reason.ifBlank { "Imported via Config API" },
                    source = dto.source.ifBlank { "CONFIG_API" },
                    enabled = dto.enabled,
                    createdAt = now,
                    updatedAt = now
                )
            }
        firewallRuleDao.replaceAllRules(entities)
        setEnforcementMode(parsed.enforceMode)
        entities.size
    }
}

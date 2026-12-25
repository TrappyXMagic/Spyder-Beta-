package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.LruCache
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrafficDao
import com.example.data.local.VirusTotalCacheDao
import com.example.data.local.VirusTotalCacheEntity
import com.example.data.remote.EngineDetectionItem
import com.example.data.remote.RiskLevel
import com.example.data.remote.ThreatReport
import com.example.data.remote.ThreatTargetType
import com.example.data.remote.VirusTotalApiService
import com.example.data.remote.VtObjectResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.security.MessageDigest
import kotlin.math.min
import kotlin.math.roundToInt

sealed class ThreatScanOutcome {
    data class Success(val report: ThreatReport) : ThreatScanOutcome()
    data object MissingApiKey : ThreatScanOutcome()
    data class Error(val message: String, val isAuthError: Boolean = false) : ThreatScanOutcome()
}

class VirusTotalRepository(
    private val context: Context,
    private val apiService: VirusTotalApiService,
    private val cacheDao: VirusTotalCacheDao,
    private val trafficDao: TrafficDao,
    private val preferencesRepository: PreferencesRepository,
    private val moshi: Moshi = VirusTotalApiService.createMoshi()
) {
    private val memoryCache = LruCache<String, VirusTotalCacheEntity>(256)

    private val engineListType = Types.newParameterizedType(List::class.java, EngineDetectionItem::class.java)
    private val engineListAdapter = moshi.adapter<List<EngineDetectionItem>>(engineListType)

    private val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val stringListAdapter = moshi.adapter<List<String>>(stringListType)

    fun observeAllCachedReports(): Flow<List<ThreatReport>> =
        cacheDao.observeAllCached().map { list -> list.map { it.toReport(fromCache = true) } }

    fun observeReportByKey(cacheKey: String): Flow<ThreatReport?> =
        cacheDao.observeByKey(cacheKey).map { it?.toReport(fromCache = true) }

    suspend fun scanDomain(domain: String, forceRefresh: Boolean = false): ThreatScanOutcome {
        val cleanDomain = domain.trim().lowercase()
        if (cleanDomain.isBlank()) return ThreatScanOutcome.Error("Domain cannot be empty.")
        return lookupOrFetch(
            cacheKey = "domain:$cleanDomain",
            targetValue = cleanDomain,
            targetType = ThreatTargetType.DOMAIN,
            forceRefresh = forceRefresh
        ) { apiKey ->
            apiService.getDomainReport(apiKey, cleanDomain)
        }
    }

    suspend fun scanIp(ip: String, forceRefresh: Boolean = false): ThreatScanOutcome {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank()) return ThreatScanOutcome.Error("IP address cannot be empty.")
        return lookupOrFetch(
            cacheKey = "ip:$cleanIp",
            targetValue = cleanIp,
            targetType = ThreatTargetType.IP,
            forceRefresh = forceRefresh
        ) { apiKey ->
            apiService.getIpReport(apiKey, cleanIp)
        }
    }

    suspend fun scanFileHash(sha256: String, forceRefresh: Boolean = false): ThreatScanOutcome {
        val cleanHash = sha256.trim().lowercase()
        if (cleanHash.length < 32) {
            return ThreatScanOutcome.Error("Enter a valid MD5, SHA-1, or SHA-256 hash.")
        }
        return lookupOrFetch(
            cacheKey = "file:$cleanHash",
            targetValue = cleanHash,
            targetType = ThreatTargetType.FILE,
            forceRefresh = forceRefresh
        ) { apiKey ->
            apiService.getFileReport(apiKey, cleanHash)
        }
    }

    suspend fun scanFileUri(uri: Uri, displayName: String): ThreatScanOutcome = withContext(Dispatchers.IO) {
        val apiKey = preferencesRepository.getVirusTotalApiKey()
        if (apiKey.isBlank()) return@withContext ThreatScanOutcome.MissingApiKey

        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext ThreatScanOutcome.Error("Unable to read selected file.")
        } catch (e: Exception) {
            return@withContext ThreatScanOutcome.Error("Failed reading file: ${e.localizedMessage ?: "unknown error"}")
        }

        if (bytes.isEmpty()) {
            return@withContext ThreatScanOutcome.Error("Selected file is empty.")
        }
        if (bytes.size > 32 * 1024 * 1024) {
            return@withContext ThreatScanOutcome.Error("File exceeds VirusTotal 32 MB direct upload limit.")
        }

        val sha256 = sha256Hex(bytes)
        val cacheKey = "file:$sha256"
        val ttlMs = preferencesRepository.getCacheTtlHours() * 3_600_000L
        val cached = getFreshCachedEntry(cacheKey, ttlMs)
        if (cached != null) {
            preferencesRepository.incrementCacheHit()
            return@withContext ThreatScanOutcome.Success(cached.toReport(fromCache = true))
        }

        // First try hash lookup so we don't upload already-indexed files
        val hashResponse = try {
            preferencesRepository.incrementApiCall()
            apiService.getFileReport(apiKey, sha256)
        } catch (e: Exception) {
            return@withContext ThreatScanOutcome.Error("Network error contacting VirusTotal: ${e.localizedMessage}")
        }

        if (hashResponse.isSuccessful && hashResponse.body()?.data != null) {
            val entity = mapResponseToEntity(
                cacheKey = cacheKey,
                targetValue = "$displayName (${sha256.take(12)}…)",
                targetType = ThreatTargetType.FILE,
                body = hashResponse.body()!!
            )
            persistCacheEntry(entity)
            return@withContext ThreatScanOutcome.Success(entity.toReport(fromCache = false))
        }

        if (hashResponse.code() == 401 || hashResponse.code() == 403) {
            return@withContext ThreatScanOutcome.Error(
                "VirusTotal rejected your API key (HTTP ${hashResponse.code()}).",
                isAuthError = true
            )
        }
        if (hashResponse.code() == 429) {
            return@withContext ThreatScanOutcome.Error("VirusTotal API rate limit reached. Try again shortly.")
        }

        // Hash unknown (404) -> upload file for scanning
        val requestBody = bytes.toRequestBody("application/octet-stream".toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("file", displayName, requestBody)
        val uploadResp = try {
            preferencesRepository.incrementApiCall()
            apiService.uploadFile(apiKey, part)
        } catch (e: Exception) {
            return@withContext ThreatScanOutcome.Error("File upload failed: ${e.localizedMessage}")
        }

        if (!uploadResp.isSuccessful) {
            return@withContext ThreatScanOutcome.Error("VirusTotal upload failed (HTTP ${uploadResp.code()}).")
        }

        val analysisId = uploadResp.body()?.data?.id
            ?: return@withContext ThreatScanOutcome.Error("VirusTotal did not return an analysis ID.")

        // Poll analysis completion briefly
        repeat(6) {
            delay(2500)
            val statusResp = runCatching {
                preferencesRepository.incrementApiCall()
                apiService.getAnalysisStatus(apiKey, analysisId)
            }.getOrNull()
            val status = statusResp?.body()?.data?.attributes?.status
            if (status == "completed") {
                val finalResp = runCatching { apiService.getFileReport(apiKey, sha256) }.getOrNull()
                val body = finalResp?.body()
                if (finalResp?.isSuccessful == true && body?.data != null) {
                    val entity = mapResponseToEntity(
                        cacheKey = cacheKey,
                        targetValue = "$displayName (${sha256.take(12)}…)",
                        targetType = ThreatTargetType.FILE,
                        body = body
                    )
                    persistCacheEntry(entity)
                    return@withContext ThreatScanOutcome.Success(entity.toReport(fromCache = false))
                }
            }
        }

        ThreatScanOutcome.Error("File uploaded (SHA-256: ${sha256.take(16)}…). VirusTotal analysis is still queued; check the hash again in a moment.")
    }

    private suspend fun lookupOrFetch(
        cacheKey: String,
        targetValue: String,
        targetType: ThreatTargetType,
        forceRefresh: Boolean,
        networkCall: suspend (String) -> Response<VtObjectResponse>
    ): ThreatScanOutcome = withContext(Dispatchers.IO) {
        val ttlMs = preferencesRepository.getCacheTtlHours() * 3_600_000L
        if (!forceRefresh) {
            val cached = getFreshCachedEntry(cacheKey, ttlMs)
            if (cached != null) {
                preferencesRepository.incrementCacheHit()
                return@withContext ThreatScanOutcome.Success(cached.toReport(fromCache = true))
            }
        }

        val apiKey = preferencesRepository.getVirusTotalApiKey()
        if (apiKey.isBlank()) {
            return@withContext ThreatScanOutcome.MissingApiKey
        }

        val response = try {
            preferencesRepository.incrementApiCall()
            networkCall(apiKey)
        } catch (e: Exception) {
            return@withContext ThreatScanOutcome.Error(
                "Network error reaching VirusTotal: ${e.localizedMessage ?: "Check internet connection"}"
            )
        }

        when {
            response.isSuccessful && response.body()?.data != null -> {
                val entity = mapResponseToEntity(
                    cacheKey = cacheKey,
                    targetValue = targetValue,
                    targetType = targetType,
                    body = response.body()!!
                )
                persistCacheEntry(entity)
                if (entity.riskLevel != RiskLevel.CLEAN.name) {
                    trafficDao.recordThreatInCurrentBucket(
                        isSuspicious = entity.riskLevel == RiskLevel.SUSPICIOUS.name,
                        isMalicious = entity.riskLevel == RiskLevel.HIGH_RISK.name
                    )
                }
                ThreatScanOutcome.Success(entity.toReport(fromCache = false))
            }
            response.code() == 401 || response.code() == 403 -> {
                ThreatScanOutcome.Error(
                    "Invalid or unauthorized VirusTotal API key (HTTP ${response.code()}).",
                    isAuthError = true
                )
            }
            response.code() == 429 -> {
                ThreatScanOutcome.Error("VirusTotal API quota / rate limit exceeded. Cached entries remain available.")
            }
            response.code() == 404 -> {
                ThreatScanOutcome.Error("Target '$targetValue' was not found in VirusTotal's dataset.")
            }
            else -> {
                ThreatScanOutcome.Error("VirusTotal returned HTTP ${response.code()}.")
            }
        }
    }

    private suspend fun getFreshCachedEntry(cacheKey: String, ttlMs: Long): VirusTotalCacheEntity? {
        val now = System.currentTimeMillis()
        val mem = memoryCache.get(cacheKey)
        if (mem != null && (now - mem.cachedAtTimestamp) < ttlMs) {
            return mem
        }
        val db = cacheDao.getByKey(cacheKey)
        if (db != null && (now - db.cachedAtTimestamp) < ttlMs) {
            memoryCache.put(cacheKey, db)
            return db
        }
        return null
    }

    private suspend fun persistCacheEntry(entity: VirusTotalCacheEntity) {
        memoryCache.put(entity.cacheKey, entity)
        cacheDao.upsertCache(entity)
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        memoryCache.evictAll()
        cacheDao.clearAllCache()
    }

    private fun mapResponseToEntity(
        cacheKey: String,
        targetValue: String,
        targetType: ThreatTargetType,
        body: VtObjectResponse
    ): VirusTotalCacheEntity {
        val attrs = body.data?.attributes
        val stats = attrs?.lastAnalysisStats
        val malicious = stats?.malicious ?: 0
        val suspicious = stats?.suspicious ?: 0
        val harmless = stats?.harmless ?: 0
        val undetected = stats?.undetected ?: 0
        val timeout = stats?.timeout ?: 0
        val reputation = attrs?.reputation ?: 0

        val severityScore = computeSeverityScore(
            malicious = malicious,
            suspicious = suspicious,
            harmless = harmless,
            undetected = undetected,
            reputation = reputation
        )

        val riskLevel = when {
            malicious >= 3 || severityScore >= 60 -> RiskLevel.HIGH_RISK
            malicious >= 1 || suspicious >= 2 || severityScore >= 20 -> RiskLevel.SUSPICIOUS
            else -> RiskLevel.CLEAN
        }

        val detections = attrs?.lastAnalysisResults.orEmpty().values
            .map { result ->
                EngineDetectionItem(
                    vendor = result.engineName ?: "Unknown Engine",
                    category = result.category ?: "undetected",
                    result = result.result ?: result.category ?: "clean"
                )
            }
            .sortedWith(
                compareBy<EngineDetectionItem> {
                    when (it.category) {
                        "malicious" -> 0
                        "suspicious" -> 1
                        "harmless" -> 2
                        else -> 3
                    }
                }.thenBy { it.vendor }
            )
            .take(50)

        val categories = attrs?.categories?.values?.distinct().orEmpty()

        return VirusTotalCacheEntity(
            cacheKey = cacheKey,
            targetValue = targetValue,
            targetType = targetType.name,
            maliciousCount = malicious,
            suspiciousCount = suspicious,
            harmlessCount = harmless,
            undetectedCount = undetected,
            timeoutCount = timeout,
            reputation = reputation,
            severityScore = severityScore,
            riskLevel = riskLevel.name,
            asOwner = attrs?.asOwner,
            country = attrs?.country,
            registrar = attrs?.registrar,
            categoriesJson = stringListAdapter.toJson(categories),
            engineDetectionsJson = engineListAdapter.toJson(detections),
            cachedAtTimestamp = System.currentTimeMillis()
        )
    }

    private fun VirusTotalCacheEntity.toReport(fromCache: Boolean): ThreatReport {
        val categories = runCatching { stringListAdapter.fromJson(categoriesJson).orEmpty() }.getOrDefault(emptyList())
        val engines = runCatching { engineListAdapter.fromJson(engineDetectionsJson).orEmpty() }.getOrDefault(emptyList())
        return ThreatReport(
            cacheKey = cacheKey,
            targetValue = targetValue,
            targetType = runCatching { ThreatTargetType.valueOf(targetType) }.getOrDefault(ThreatTargetType.DOMAIN),
            maliciousCount = maliciousCount,
            suspiciousCount = suspiciousCount,
            harmlessCount = harmlessCount,
            undetectedCount = undetectedCount,
            timeoutCount = timeoutCount,
            reputation = reputation,
            severityScore = severityScore,
            riskLevel = runCatching { RiskLevel.valueOf(riskLevel) }.getOrDefault(RiskLevel.CLEAN),
            asOwner = asOwner,
            country = country,
            registrar = registrar,
            categories = categories,
            engineDetections = engines,
            cachedAtTimestamp = cachedAtTimestamp,
            fromCache = fromCache
        )
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        fun computeSeverityScore(
            malicious: Int,
            suspicious: Int,
            harmless: Int,
            undetected: Int,
            reputation: Int
        ): Int {
            val total = (malicious + suspicious + harmless + undetected).coerceAtLeast(1)
            val ratioScore = ((malicious * 100.0) + (suspicious * 45.0)) / total.toDouble()
            val absoluteBoost = (malicious * 9.0) + (suspicious * 3.5)
            val repPenalty = if (reputation < 0) min(20.0, (-reputation) * 0.4) else 0.0
            return (ratioScore + absoluteBoost + repPenalty).roundToInt().coerceIn(0, 100)
        }
    }
}

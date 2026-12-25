package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class VtObjectResponse(
    @Json(name = "data") val data: VtObjectData? = null
)

@JsonClass(generateAdapter = true)
data class VtObjectData(
    @Json(name = "id") val id: String? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "attributes") val attributes: VtAttributes? = null
)

@JsonClass(generateAdapter = true)
data class VtAttributes(
    @Json(name = "last_analysis_stats") val lastAnalysisStats: VtAnalysisStats? = null,
    @Json(name = "last_analysis_results") val lastAnalysisResults: Map<String, VtEngineResult>? = null,
    @Json(name = "reputation") val reputation: Int? = null,
    @Json(name = "as_owner") val asOwner: String? = null,
    @Json(name = "country") val country: String? = null,
    @Json(name = "registrar") val registrar: String? = null,
    @Json(name = "categories") val categories: Map<String, String>? = null,
    @Json(name = "meaningful_name") val meaningfulName: String? = null
)

@JsonClass(generateAdapter = true)
data class VtAnalysisStats(
    @Json(name = "malicious") val malicious: Int = 0,
    @Json(name = "suspicious") val suspicious: Int = 0,
    @Json(name = "harmless") val harmless: Int = 0,
    @Json(name = "undetected") val undetected: Int = 0,
    @Json(name = "timeout") val timeout: Int = 0
)

@JsonClass(generateAdapter = true)
data class VtEngineResult(
    @Json(name = "engine_name") val engineName: String? = null,
    @Json(name = "category") val category: String? = null,
    @Json(name = "result") val result: String? = null,
    @Json(name = "method") val method: String? = null
)

@JsonClass(generateAdapter = true)
data class VtAnalysisSubmitResponse(
    @Json(name = "data") val data: VtAnalysisSubmitData? = null
)

@JsonClass(generateAdapter = true)
data class VtAnalysisSubmitData(
    @Json(name = "id") val id: String? = null,
    @Json(name = "type") val type: String? = null
)

@JsonClass(generateAdapter = true)
data class VtAnalysisStatusResponse(
    @Json(name = "data") val data: VtAnalysisStatusData? = null
)

@JsonClass(generateAdapter = true)
data class VtAnalysisStatusData(
    @Json(name = "id") val id: String? = null,
    @Json(name = "attributes") val attributes: VtAnalysisStatusAttributes? = null
)

@JsonClass(generateAdapter = true)
data class VtAnalysisStatusAttributes(
    @Json(name = "status") val status: String? = null,
    @Json(name = "stats") val stats: VtAnalysisStats? = null,
    @Json(name = "results") val results: Map<String, VtEngineResult>? = null
)

@JsonClass(generateAdapter = true)
data class EngineDetectionItem(
    val vendor: String,
    val category: String,
    val result: String
)

enum class ThreatTargetType {
    DOMAIN, IP, FILE
}

enum class RiskLevel {
    CLEAN, SUSPICIOUS, HIGH_RISK
}

data class ThreatReport(
    val cacheKey: String,
    val targetValue: String,
    val targetType: ThreatTargetType,
    val maliciousCount: Int,
    val suspiciousCount: Int,
    val harmlessCount: Int,
    val undetectedCount: Int,
    val timeoutCount: Int,
    val reputation: Int,
    val severityScore: Int,
    val riskLevel: RiskLevel,
    val asOwner: String?,
    val country: String?,
    val registrar: String?,
    val categories: List<String>,
    val engineDetections: List<EngineDetectionItem>,
    val cachedAtTimestamp: Long,
    val fromCache: Boolean
)

package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.TrafficSpyderApplication
import com.example.data.local.AppTrafficSummaryRow
import com.example.data.local.DomainWithThreatStatus
import com.example.data.local.FirewallRuleEntity
import com.example.data.local.HourlyTrafficBucketEntity
import com.example.data.local.IpWithThreatStatus
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrafficDao
import com.example.data.local.TrafficLogEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.ThreatReport
import com.example.data.remote.VirusTotalApiService
import com.example.data.repository.ThreatScanOutcome
import com.example.data.repository.VirusTotalRepository
import com.example.firewall.FirewallPolicyManager
import com.example.firewall.FirewallPreset
import com.example.pentest.RemoteEndpoint
import com.example.telemetry.AppNetworkInventoryItem
import com.example.telemetry.PermissionAuditStatus
import com.example.telemetry.SystemTelemetryScanner
import com.example.ui.screens.TrafficSubTab
import com.example.vpn.TrafficSpyderVpnService
import com.example.vpn.VpnInspectorState
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TrendWindow(val label: String, val hours: Int) {
    HOURS_24("24h", 24),
    DAYS_7("7d", 24 * 7),
    DAYS_30("30d", 24 * 30)
}

sealed class UiNavEvent {
    data object OpenThreatDashboard : UiNavEvent()
}

class MainViewModel(
    private val trafficDao: TrafficDao,
    private val preferencesRepository: PreferencesRepository,
    private val virusTotalRepository: VirusTotalRepository,
    private val firewallPolicyManager: FirewallPolicyManager,
    private val telemetryScanner: SystemTelemetryScanner,
    private val onPolicyChanged: () -> Unit = {}
) : ViewModel() {

    private val _permissions = MutableStateFlow(telemetryScanner.checkPermissionStatus())
    val permissions: StateFlow<PermissionAuditStatus> = _permissions.asStateFlow()

    val vpnState: StateFlow<VpnInspectorState> = TrafficSpyderVpnService.state

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val topDomains: StateFlow<List<DomainWithThreatStatus>> = trafficDao.getTop100Domains()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val topIps: StateFlow<List<IpWithThreatStatus>> = trafficDao.getTop100Ips()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentLogs: StateFlow<List<TrafficLogEntity>> = trafficDao.getRecentLogs(120)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalPackets: StateFlow<Long> = trafficDao.observeTotalPacketCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val uniqueDomainCount: StateFlow<Int> = trafficDao.observeUniqueDomainCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val uniqueIpCount: StateFlow<Int> = trafficDao.observeUniqueIpCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val appTrafficSummaries: StateFlow<List<AppTrafficSummaryRow>> = trafficDao.observeAppTrafficSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _trendWindow = MutableStateFlow(TrendWindow.HOURS_24)
    val trendWindow: StateFlow<TrendWindow> = _trendWindow.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val hourlyTrends: StateFlow<List<HourlyTrafficBucketEntity>> = _trendWindow
        .flatMapLatest { window ->
            val sinceMs = System.currentTimeMillis() - (window.hours * 3_600_000L)
            trafficDao.observeHourlyTrends(sinceMs)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cachedThreats: StateFlow<List<ThreatReport>> = virusTotalRepository.observeAllCachedReports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val firewallRules: StateFlow<List<FirewallRuleEntity>> = firewallPolicyManager.rulesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedThreat = MutableStateFlow<ThreatReport?>(null)
    val selectedThreat: StateFlow<ThreatReport?> = _selectedThreat.asStateFlow()

    private val _scanningTarget = MutableStateFlow<String?>(null)
    val scanningTarget: StateFlow<String?> = _scanningTarget.asStateFlow()

    private val _showApiKeyDialog = MutableStateFlow(false)
    val showApiKeyDialog: StateFlow<Boolean> = _showApiKeyDialog.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _installedApps = MutableStateFlow<List<AppNetworkInventoryItem>>(emptyList())
    val installedApps: StateFlow<List<AppNetworkInventoryItem>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _exportedConfigJson = MutableStateFlow<String?>(null)
    val exportedConfigJson: StateFlow<String?> = _exportedConfigJson.asStateFlow()

    private val remoteEndpointsAdapter = VirusTotalApiService.createMoshi().adapter<List<RemoteEndpoint>>(
        Types.newParameterizedType(List::class.java, RemoteEndpoint::class.java)
    )

    val remoteEndpoints: StateFlow<List<RemoteEndpoint>> = preferences
        .map { prefs ->
            runCatching { remoteEndpointsAdapter.fromJson(prefs.remoteEndpointsJson).orEmpty() }
                .getOrDefault(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _trafficSubTab = MutableStateFlow(TrafficSubTab.DOMAINS)
    val trafficSubTab: StateFlow<TrafficSubTab> = _trafficSubTab.asStateFlow()

    private val _pentestPrefillHost = MutableStateFlow<String?>(null)
    val pentestPrefillHost: StateFlow<String?> = _pentestPrefillHost.asStateFlow()

    private val _navEvents = MutableSharedFlow<UiNavEvent>()
    val navEvents: SharedFlow<UiNavEvent> = _navEvents.asSharedFlow()

    // Keep selectedThreat reactive if cached reports update
    val activeThreatDashboardReport: StateFlow<ThreatReport?> = combine(
        _selectedThreat,
        cachedThreats
    ) { selected, all ->
        if (selected != null) {
            all.find { it.cacheKey == selected.cacheKey } ?: selected
        } else {
            all.firstOrNull()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        refreshPermissions()
        refreshInstalledApps()
    }

    fun refreshPermissions() {
        _permissions.value = telemetryScanner.checkPermissionStatus()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            _installedApps.value = telemetryScanner.collectInstalledAppsAndNetworkStats()
            _isLoadingApps.value = false
        }
    }

    fun setTrendWindow(window: TrendWindow) {
        _trendWindow.value = window
    }

    fun runDiagnosticAudit(probeDomain: String?) {
        viewModelScope.launch {
            val count = telemetryScanner.runLiveNetworkDiagnosticAudit(probeDomain)
            _bannerMessage.value = if (count > 0) {
                "Logged $count live network resolution record(s)."
            } else {
                "No active DNS resolvers or host records returned."
            }
        }
    }

    fun scanDomainWithVirusTotal(domain: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _scanningTarget.value = domain
            handleScanOutcome(
                virusTotalRepository.scanDomain(domain, forceRefresh),
                openDashboard = true
            )
            _scanningTarget.value = null
        }
    }

    fun scanIpWithVirusTotal(ip: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _scanningTarget.value = ip
            handleScanOutcome(
                virusTotalRepository.scanIp(ip, forceRefresh),
                openDashboard = true
            )
            _scanningTarget.value = null
        }
    }

    fun scanFileHashWithVirusTotal(hash: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _scanningTarget.value = hash
            handleScanOutcome(
                virusTotalRepository.scanFileHash(hash, forceRefresh),
                openDashboard = true
            )
            _scanningTarget.value = null
        }
    }

    fun scanFileUriWithVirusTotal(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _scanningTarget.value = displayName
            handleScanOutcome(
                virusTotalRepository.scanFileUri(uri, displayName),
                openDashboard = true
            )
            _scanningTarget.value = null
        }
    }

    fun selectThreatReport(report: ThreatReport) {
        _selectedThreat.value = report
    }

    private suspend fun handleScanOutcome(outcome: ThreatScanOutcome, openDashboard: Boolean) {
        when (outcome) {
            is ThreatScanOutcome.Success -> {
                _selectedThreat.value = outcome.report
                if (openDashboard) {
                    _trafficSubTab.value = TrafficSubTab.THREATS
                    _navEvents.emit(UiNavEvent.OpenThreatDashboard)
                }
            }
            ThreatScanOutcome.MissingApiKey -> {
                _showApiKeyDialog.value = true
                _bannerMessage.value = "Enter your VirusTotal API key to run threat intelligence scans."
            }
            is ThreatScanOutcome.Error -> {
                if (outcome.isAuthError) {
                    _showApiKeyDialog.value = true
                }
                _bannerMessage.value = outcome.message
            }
        }
    }

    fun openApiKeyDialog() {
        _showApiKeyDialog.value = true
    }

    fun dismissApiKeyDialog() {
        _showApiKeyDialog.value = false
    }

    fun saveVirusTotalApiKey(key: String) {
        viewModelScope.launch {
            preferencesRepository.setVirusTotalApiKey(key)
            _showApiKeyDialog.value = false
            _bannerMessage.value = if (key.isBlank()) {
                "VirusTotal API key cleared."
            } else {
                "VirusTotal API key saved."
            }
        }
    }

    fun setCacheTtlHours(hours: Int) {
        viewModelScope.launch {
            preferencesRepository.setCacheTtlHours(hours)
        }
    }

    fun clearVirusTotalCache() {
        viewModelScope.launch {
            virusTotalRepository.clearCache()
            _selectedThreat.value = null
            _bannerMessage.value = "VirusTotal response cache cleared."
        }
    }

    fun clearTrafficHistory() {
        viewModelScope.launch {
            trafficDao.clearAllTrafficHistory()
            _bannerMessage.value = "Traffic inspection history cleared."
        }
    }

    fun stageFirewallBlock(target: String, targetType: String, reason: String) {
        viewModelScope.launch {
            val source = if (targetType.uppercase() == "PORT") "MANUAL" else "FIREWALL"
            firewallPolicyManager.stageBlockRule(target, targetType, reason, source)
            onPolicyChanged()
            _bannerMessage.value = "Blocked $targetType rule: $target."
        }
    }

    fun toggleBlockDomain(domain: String) {
        viewModelScope.launch {
            val nowBlocked = firewallPolicyManager.toggleTargetBlock(
                target = domain,
                targetType = "DOMAIN",
                reason = "Blocked from Your Traffic"
            )
            onPolicyChanged()
            _bannerMessage.value = if (nowBlocked) {
                "Blocked domain: $domain"
            } else {
                "Unblocked domain: $domain"
            }
        }
    }

    fun toggleBlockIp(ip: String) {
        viewModelScope.launch {
            val nowBlocked = firewallPolicyManager.toggleTargetBlock(
                target = ip,
                targetType = "IP",
                reason = "Blocked from Your Traffic"
            )
            onPolicyChanged()
            _bannerMessage.value = if (nowBlocked) {
                "Blocked IP: $ip"
            } else {
                "Unblocked IP: $ip"
            }
        }
    }

    fun toggleFirewallPreset(preset: FirewallPreset, enable: Boolean) {
        viewModelScope.launch {
            firewallPolicyManager.togglePreset(preset, enable)
            onPolicyChanged()
            _bannerMessage.value = if (enable) {
                "Enabled preset block: ${preset.title}"
            } else {
                "Removed preset block: ${preset.title}"
            }
        }
    }

    fun toggleFirewallRule(ruleId: Long, enabled: Boolean) {
        viewModelScope.launch {
            firewallPolicyManager.toggleRule(ruleId, enabled)
            onPolicyChanged()
        }
    }

    fun deleteFirewallRule(ruleId: Long) {
        viewModelScope.launch {
            firewallPolicyManager.deleteRule(ruleId)
            onPolicyChanged()
        }
    }

    fun setFirewallEnforcement(enabled: Boolean) {
        viewModelScope.launch {
            firewallPolicyManager.setEnforcementMode(enabled)
            onPolicyChanged()
            _bannerMessage.value = if (enabled) {
                "Firewall enforcement ENABLED for blocked domains, IPs & ports."
            } else {
                "Firewall switched to Audit-Only mode."
            }
        }
    }

    fun exportFirewallConfig() {
        viewModelScope.launch {
            _exportedConfigJson.value = firewallPolicyManager.exportConfigJson()
        }
    }

    fun dismissExportedConfig() {
        _exportedConfigJson.value = null
    }

    fun importFirewallConfig(rawJson: String) {
        viewModelScope.launch {
            val res = firewallPolicyManager.importConfigJson(rawJson)
            onPolicyChanged()
            _bannerMessage.value = res.fold(
                onSuccess = { count -> "Imported $count firewall rule(s) via Config API." },
                onFailure = { err -> "Config import failed: ${err.localizedMessage}" }
            )
        }
    }

    fun selectTrafficSubTab(tab: TrafficSubTab) {
        _trafficSubTab.value = tab
    }

    fun sendHostToPentest(host: String) {
        _pentestPrefillHost.value = host
    }

    fun consumePentestPrefillHost() {
        _pentestPrefillHost.value = null
    }

    fun saveRemoteEndpoints(endpoints: List<RemoteEndpoint>) {
        viewModelScope.launch {
            val json = runCatching { remoteEndpointsAdapter.toJson(endpoints) }.getOrDefault("[]")
            preferencesRepository.setRemoteEndpointsJson(json)
        }
    }

    fun clearBannerMessage() {
        _bannerMessage.value = null
    }

    class Factory(private val app: TrafficSpyderApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                trafficDao = app.database.trafficDao(),
                preferencesRepository = app.preferencesRepository,
                virusTotalRepository = app.virusTotalRepository,
                firewallPolicyManager = app.firewallPolicyManager,
                telemetryScanner = app.systemTelemetryScanner,
                onPolicyChanged = { TrafficSpyderVpnService.reloadIfRunning(app) }
            ) as T
        }
    }
}

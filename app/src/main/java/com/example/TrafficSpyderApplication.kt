package com.example

import android.app.Application
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrafficSpyderDatabase
import com.example.data.remote.VirusTotalApiService
import com.example.data.repository.VirusTotalRepository
import com.example.firewall.FirewallPolicyManager
import com.example.telemetry.SystemTelemetryScanner

class TrafficSpyderApplication : Application() {

    val database: TrafficSpyderDatabase by lazy {
        TrafficSpyderDatabase.getInstance(this)
    }

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepository(this)
    }

    val virusTotalApiService: VirusTotalApiService by lazy {
        VirusTotalApiService.create()
    }

    val virusTotalRepository: VirusTotalRepository by lazy {
        VirusTotalRepository(
            context = this,
            apiService = virusTotalApiService,
            cacheDao = database.virusTotalCacheDao(),
            trafficDao = database.trafficDao(),
            preferencesRepository = preferencesRepository
        )
    }

    val firewallPolicyManager: FirewallPolicyManager by lazy {
        FirewallPolicyManager(
            firewallRuleDao = database.firewallRuleDao(),
            preferencesRepository = preferencesRepository
        )
    }

    val systemTelemetryScanner: SystemTelemetryScanner by lazy {
        SystemTelemetryScanner(
            context = this,
            trafficDao = database.trafficDao()
        )
    }
}

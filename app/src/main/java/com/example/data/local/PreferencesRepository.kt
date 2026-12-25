package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "trafficspyder_prefs")

data class UserPreferences(
    val virusTotalApiKey: String = "",
    val cacheTtlHours: Int = 24,
    val cacheHitsCount: Int = 0,
    val apiCallsCount: Int = 0,
    val firewallEnforceMode: Boolean = false,
    val remoteEndpointsJson: String = "[]"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val VT_API_KEY = stringPreferencesKey("vt_api_key")
        val CACHE_TTL_HOURS = intPreferencesKey("cache_ttl_hours")
        val CACHE_HITS_COUNT = intPreferencesKey("cache_hits_count")
        val API_CALLS_COUNT = intPreferencesKey("api_calls_count")
        val FIREWALL_ENFORCE_MODE = booleanPreferencesKey("firewall_enforce_mode")
        val REMOTE_ENDPOINTS_JSON = stringPreferencesKey("remote_endpoints_json")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            virusTotalApiKey = prefs[Keys.VT_API_KEY].orEmpty(),
            cacheTtlHours = prefs[Keys.CACHE_TTL_HOURS] ?: 24,
            cacheHitsCount = prefs[Keys.CACHE_HITS_COUNT] ?: 0,
            apiCallsCount = prefs[Keys.API_CALLS_COUNT] ?: 0,
            firewallEnforceMode = prefs[Keys.FIREWALL_ENFORCE_MODE] ?: false,
            remoteEndpointsJson = prefs[Keys.REMOTE_ENDPOINTS_JSON] ?: "[]"
        )
    }

    suspend fun getVirusTotalApiKey(): String =
        context.dataStore.data.first()[Keys.VT_API_KEY].orEmpty().trim()

    suspend fun setVirusTotalApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VT_API_KEY] = apiKey.trim()
        }
    }

    suspend fun getCacheTtlHours(): Int =
        context.dataStore.data.first()[Keys.CACHE_TTL_HOURS] ?: 24

    suspend fun setCacheTtlHours(hours: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CACHE_TTL_HOURS] = hours.coerceIn(1, 168)
        }
    }

    suspend fun incrementCacheHit() {
        context.dataStore.edit { prefs ->
            prefs[Keys.CACHE_HITS_COUNT] = (prefs[Keys.CACHE_HITS_COUNT] ?: 0) + 1
        }
    }

    suspend fun incrementApiCall() {
        context.dataStore.edit { prefs ->
            prefs[Keys.API_CALLS_COUNT] = (prefs[Keys.API_CALLS_COUNT] ?: 0) + 1
        }
    }

    suspend fun setFirewallEnforceMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FIREWALL_ENFORCE_MODE] = enabled
        }
    }

    suspend fun getFirewallEnforceMode(): Boolean =
        context.dataStore.data.first()[Keys.FIREWALL_ENFORCE_MODE] ?: false

    suspend fun setRemoteEndpointsJson(json: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REMOTE_ENDPOINTS_JSON] = json
        }
    }
}

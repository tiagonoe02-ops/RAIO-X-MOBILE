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
import kotlinx.coroutines.flow.map

private val Context.raioXDataStore: DataStore<Preferences> by preferencesDataStore(name = "raiox_prefs")

data class RaioXSettings(
    val darkTheme: Boolean = true,
    val defaultTimeoutMs: Int = 3000,
    val preferredDnsProvider: String = "Cloudflare DoH",
    val monitoringEnabled: Boolean = false,
    val monitoringIntervalMinutes: Int = 60,
    val payloadLimitKb: Int = 64,
    val publicIpConsentGranted: Boolean = false,
    val demoModeEnabled: Boolean = false,
    val lastKnownTransport: String = "",
    val lastKnownDns: String = "",
    val lastKnownLocalIp: String = "",
)

class RaioXPreferences(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DEFAULT_TIMEOUT_MS = intPreferencesKey("default_timeout_ms")
        val PREFERRED_DNS = stringPreferencesKey("preferred_dns")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val MONITORING_INTERVAL_MIN = intPreferencesKey("monitoring_interval_min")
        val PAYLOAD_LIMIT_KB = intPreferencesKey("payload_limit_kb")
        val PUBLIC_IP_CONSENT = booleanPreferencesKey("public_ip_consent")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val LAST_TRANSPORT = stringPreferencesKey("last_transport")
        val LAST_DNS = stringPreferencesKey("last_dns")
        val LAST_LOCAL_IP = stringPreferencesKey("last_local_ip")
    }

    val settingsFlow: Flow<RaioXSettings> = context.raioXDataStore.data.map { prefs ->
        RaioXSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            defaultTimeoutMs = (prefs[Keys.DEFAULT_TIMEOUT_MS] ?: 3000).coerceIn(500, 10000),
            preferredDnsProvider = prefs[Keys.PREFERRED_DNS] ?: "Cloudflare DoH",
            monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: false,
            monitoringIntervalMinutes = (prefs[Keys.MONITORING_INTERVAL_MIN] ?: 60).coerceIn(15, 720),
            payloadLimitKb = (prefs[Keys.PAYLOAD_LIMIT_KB] ?: 64).coerceIn(1, 256),
            publicIpConsentGranted = prefs[Keys.PUBLIC_IP_CONSENT] ?: false,
            demoModeEnabled = prefs[Keys.DEMO_MODE] ?: false,
            lastKnownTransport = prefs[Keys.LAST_TRANSPORT] ?: "",
            lastKnownDns = prefs[Keys.LAST_DNS] ?: "",
            lastKnownLocalIp = prefs[Keys.LAST_LOCAL_IP] ?: "",
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.raioXDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setDefaultTimeoutMs(timeoutMs: Int) {
        context.raioXDataStore.edit { it[Keys.DEFAULT_TIMEOUT_MS] = timeoutMs.coerceIn(500, 10000) }
    }

    suspend fun setPreferredDnsProvider(provider: String) {
        context.raioXDataStore.edit { it[Keys.PREFERRED_DNS] = provider }
    }

    suspend fun setMonitoring(enabled: Boolean, intervalMinutes: Int) {
        context.raioXDataStore.edit {
            it[Keys.MONITORING_ENABLED] = enabled
            it[Keys.MONITORING_INTERVAL_MIN] = intervalMinutes.coerceIn(15, 720)
        }
    }

    suspend fun setPayloadLimitKb(limitKb: Int) {
        context.raioXDataStore.edit { it[Keys.PAYLOAD_LIMIT_KB] = limitKb.coerceIn(1, 256) }
    }

    suspend fun setPublicIpConsent(granted: Boolean) {
        context.raioXDataStore.edit { it[Keys.PUBLIC_IP_CONSENT] = granted }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.raioXDataStore.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun updateLastNetworkSignature(transport: String, dns: String, localIp: String) {
        context.raioXDataStore.edit {
            it[Keys.LAST_TRANSPORT] = transport
            it[Keys.LAST_DNS] = dns
            it[Keys.LAST_LOCAL_IP] = localIp
        }
    }
}

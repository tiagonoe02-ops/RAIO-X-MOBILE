package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.RaioXSettings
import com.example.di.AppContainer
import com.example.domain.model.MonitoringEvent
import com.example.monitoring.MonitorScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val container: AppContainer,
    private val appContext: Context,
) : ViewModel() {

    val settings: StateFlow<RaioXSettings> = container.preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RaioXSettings())

    val monitoringEvents: StateFlow<List<MonitoringEvent>> = container.monitoringRepository.events
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setDarkTheme(enabled) }
    }

    fun setDefaultTimeoutMs(timeoutMs: Int) {
        viewModelScope.launch { container.preferences.setDefaultTimeoutMs(timeoutMs) }
    }

    fun setPreferredDnsProvider(provider: String) {
        viewModelScope.launch { container.preferences.setPreferredDnsProvider(provider) }
    }

    fun setPayloadLimitKb(limitKb: Int) {
        viewModelScope.launch { container.preferences.setPayloadLimitKb(limitKb) }
    }

    fun setPublicIpConsent(granted: Boolean) {
        viewModelScope.launch { container.preferences.setPublicIpConsent(granted) }
    }

    fun setDemoMode(enabled: Boolean) {
        viewModelScope.launch {
            container.preferences.setDemoMode(enabled)
            _feedback.value = if (enabled) {
                "Modo DEMO activado (dados simulados claramente assinalados)."
            } else {
                "Modo REAL activado (apenas medições verdadeiras)."
            }
        }
    }

    fun setMonitoring(enabled: Boolean, intervalMinutes: Int) {
        viewModelScope.launch {
            container.preferences.setMonitoring(enabled, intervalMinutes)
            if (enabled) {
                MonitorScheduler.schedule(appContext, intervalMinutes)
                _feedback.value = "Monitorização agendada via WorkManager ($intervalMinutes min)."
            } else {
                MonitorScheduler.cancel(appContext)
                _feedback.value = "Monitorização periódica desactivada."
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            container.historyRepository.clearAll()
            container.reportRepository.clearAll()
            container.carrierRepository.clearAll()
            container.monitoringRepository.clearAll()
            _feedback.value = "Histórico, relatórios, benchmarks e eventos removidos."
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    class Factory(private val container: AppContainer, private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(container, context.applicationContext) as T
    }
}

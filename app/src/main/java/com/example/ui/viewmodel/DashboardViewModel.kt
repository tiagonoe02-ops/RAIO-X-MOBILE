package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.RaioXSettings
import com.example.di.AppContainer
import com.example.diagnostics.DemoDataProvider
import com.example.domain.model.NetworkSnapshot
import com.example.domain.model.RadiografiaReport
import com.example.domain.model.SeverityLevel
import com.example.domain.model.TerminalEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardUiState(
    val snapshot: NetworkSnapshot = NetworkSnapshot(),
    val isScanning: Boolean = false,
    val scanProgress: Float = 0f,
    val scanStageLabel: String = "",
    val latestReport: RadiografiaReport? = null,
    val latencyHistoryMs: List<Double> = emptyList(),
    val terminalEvents: List<TerminalEvent> = emptyList(),
    val isLoadingSnapshot: Boolean = false,
    val showPublicIpConsentDialog: Boolean = false,
    val errorMessage: String? = null,
)

class DashboardViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    val settings: StateFlow<RaioXSettings> = container.preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RaioXSettings())

    val recentReports: StateFlow<List<RadiografiaReport>> = container.reportRepository.allReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var scanJob: Job? = null

    init {
        refreshSnapshot()
        viewModelScope.launch {
            container.preferences.settingsFlow.collect { s ->
                if (s.demoModeEnabled) {
                    _uiState.update {
                        it.copy(
                            snapshot = DemoDataProvider.demoSnapshot(),
                            latestReport = DemoDataProvider.demoReport(),
                            latencyHistoryMs = listOf(42.0, 48.0, 44.5, 51.0, 45.2),
                        )
                    }
                    pushEvent("DEMO", "Modo DEMO activo — exibindo dados simulados.", SeverityLevel.WARNING)
                } else {
                    refreshSnapshot()
                }
            }
        }
    }

    fun refreshSnapshot() {
        viewModelScope.launch {
            val s = container.preferences.settingsFlow.first()
            if (s.demoModeEnabled) {
                _uiState.update { it.copy(snapshot = DemoDataProvider.demoSnapshot()) }
                return@launch
            }
            _uiState.update { it.copy(isLoadingSnapshot = true, errorMessage = null) }
            val currentPublic = if (s.publicIpConsentGranted) _uiState.value.snapshot.publicIp else null
            val snap = container.networkInfoProvider.captureSnapshot(
                publicIpConsentGranted = s.publicIpConsentGranted,
                knownPublicIp = currentPublic,
            )
            _uiState.update { it.copy(snapshot = snap, isLoadingSnapshot = false) }
            pushEvent(
                "REDE",
                "Snapshot: ${snap.transportType.label} | DNS=${snap.activeDnsServers.firstOrNull() ?: "N/D"} | MTU=${snap.linkMtu ?: "N/D"}",
                if (snap.isConnected) SeverityLevel.OK else SeverityLevel.WARNING,
            )
        }
    }

    fun requestPublicIpLookup() {
        viewModelScope.launch {
            val s = container.preferences.settingsFlow.first()
            if (s.demoModeEnabled) return@launch
            if (!s.publicIpConsentGranted) {
                _uiState.update { it.copy(showPublicIpConsentDialog = true) }
            } else {
                performPublicIpLookup()
            }
        }
    }

    fun dismissPublicIpDialog() {
        _uiState.update { it.copy(showPublicIpConsentDialog = false) }
    }

    fun grantPublicIpConsentAndLookup() {
        viewModelScope.launch {
            container.preferences.setPublicIpConsent(true)
            _uiState.update { it.copy(showPublicIpConsentDialog = false) }
            performPublicIpLookup()
        }
    }

    private suspend fun performPublicIpLookup() {
        pushEvent("IP", "A consultar IP público autorizado (api.ipify.org)...", SeverityLevel.INFO)
        val ip = container.speedLatencyEngine.fetchPublicIpIfConsented(true)
        if (ip != null) {
            _uiState.update { it.copy(snapshot = it.snapshot.copy(publicIp = ip, publicIpConsentGranted = true)) }
            pushEvent("IP", "IP público detectado: $ip", SeverityLevel.OK)
        } else {
            pushEvent("IP", "Não foi possível obter IP público.", SeverityLevel.WARNING)
        }
    }

    fun startRadiografia() {
        if (_uiState.value.isScanning) {
            cancelRadiografia()
            return
        }
        scanJob = viewModelScope.launch {
            val s = container.preferences.settingsFlow.first()
            if (s.demoModeEnabled) {
                val demo = DemoDataProvider.demoReport()
                _uiState.update {
                    it.copy(
                        latestReport = demo,
                        snapshot = demo.snapshot,
                        scanProgress = 1f,
                        scanStageLabel = "DEMO concluído",
                    )
                }
                pushEvent("DEMO", "Relatório DEMO simulado carregado (não guardado como real).", SeverityLevel.WARNING)
                return@launch
            }

            _uiState.update {
                it.copy(
                    isScanning = true,
                    scanProgress = 0.02f,
                    scanStageLabel = "A preparar sensores...",
                    errorMessage = null,
                )
            }
            try {
                val report = container.fullRadiografiaRunner.runFullScan(
                    timeoutMs = s.defaultTimeoutMs,
                    publicIpConsent = s.publicIpConsentGranted,
                    includeSpeedTest = true,
                    onProgress = { progress, label ->
                        _uiState.update { it.copy(scanProgress = progress, scanStageLabel = label) }
                    },
                    onEvent = { ev -> pushEvent(ev.module, ev.message, ev.severity) },
                )
                val savedId = container.reportRepository.saveReport(report)
                container.historyRepository.record(
                    testType = "RADIOGRAFIA",
                    target = report.snapshot.transportType.label,
                    protocol = "FULL",
                    resultSummary = "Pontuação ${report.totalScore}/100",
                    latencyMs = report.snapshot.latencyMs?.toLong(),
                    status = if (report.totalScore >= 70) "OK" else "ATENÇÃO",
                    notes = report.summary,
                    isDemo = false,
                )
                val newLatency = report.snapshot.latencyMs
                _uiState.update { state ->
                    state.copy(
                        isScanning = false,
                        scanProgress = 1f,
                        scanStageLabel = "Concluído",
                        snapshot = report.snapshot,
                        latestReport = report.copy(id = savedId),
                        latencyHistoryMs = if (newLatency != null) {
                            (state.latencyHistoryMs + newLatency).takeLast(12)
                        } else {
                            state.latencyHistoryMs
                        },
                    )
                }
            } catch (_: CancellationException) {
                pushEvent("SISTEMA", "Radiografia cancelada pelo utilizador.", SeverityLevel.WARNING)
                _uiState.update { it.copy(isScanning = false, scanProgress = 0f, scanStageLabel = "Cancelado") }
            } catch (e: Exception) {
                pushEvent("ERRO", "Falha na radiografia: ${e.message}", SeverityLevel.ERROR)
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanProgress = 0f,
                        scanStageLabel = "Erro",
                        errorMessage = e.message ?: "Erro desconhecido.",
                    )
                }
            }
        }
    }

    fun cancelRadiografia() {
        scanJob?.cancel()
        scanJob = null
    }

    private fun pushEvent(module: String, message: String, severity: SeverityLevel) {
        _uiState.update { state ->
            state.copy(
                terminalEvents = (state.terminalEvents + TerminalEvent(module = module, message = message, severity = severity))
                    .takeLast(40),
            )
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DashboardViewModel(container) as T
    }
}

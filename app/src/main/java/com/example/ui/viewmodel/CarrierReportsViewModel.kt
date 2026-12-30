package com.example.ui.viewmodel

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.catalog.CarrierCatalog
import com.example.data.local.CarrierBenchmarkEntity
import com.example.data.local.DiagnosticHistoryEntity
import com.example.di.AppContainer
import com.example.domain.model.DnsRecordType
import com.example.domain.model.RadiografiaReport
import com.example.reports.ExportFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CarrierReportsUiState(
    val isTestingCarrier: Boolean = false,
    val detectedCarrierName: String? = null,
    val detectedMccMnc: String? = null,
    val matchedCarrierId: String? = null,
    val transportLabel: String = "",
    val historyFilter: String = "TODOS",
    val statusMessage: String? = null,
    val exportError: String? = null,
)

class CarrierReportsViewModel(
    private val container: AppContainer,
) : ViewModel() {

    val benchmarks: StateFlow<List<CarrierBenchmarkEntity>> = container.carrierRepository.benchmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reports: StateFlow<List<RadiografiaReport>> = container.reportRepository.allReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<DiagnosticHistoryEntity>> = container.historyRepository.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(CarrierReportsUiState())
    val uiState: StateFlow<CarrierReportsUiState> = _uiState.asStateFlow()

    init {
        refreshActiveCarrier()
    }

    fun refreshActiveCarrier() {
        val snap = container.networkInfoProvider.captureSnapshot()
        val matched = CarrierCatalog.matchCarrierId(snap.carrierName, snap.simOperatorMccMnc)
        _uiState.update {
            it.copy(
                detectedCarrierName = snap.carrierName,
                detectedMccMnc = snap.simOperatorMccMnc,
                matchedCarrierId = matched,
                transportLabel = snap.transportType.label,
            )
        }
    }

    fun runCarrierBenchmark() {
        viewModelScope.launch {
            val s = container.preferences.settingsFlow.first()
            if (s.demoModeEnabled) {
                _uiState.update {
                    it.copy(statusMessage = "Desactive o Modo DEMO para registar medições reais da sua operadora.")
                }
                return@launch
            }
            val snap = container.networkInfoProvider.captureSnapshot()
            if (!snap.isConnected) {
                _uiState.update { it.copy(statusMessage = "Sem ligação de rede activa.") }
                return@launch
            }
            val matchedId = CarrierCatalog.matchCarrierId(snap.carrierName, snap.simOperatorMccMnc)
            val matchedProfile = CarrierCatalog.mozambiqueCarriers.firstOrNull { it.id == matchedId }
            val carrierLabel = matchedProfile?.name ?: (snap.carrierName ?: "Operadora / Rede não identificada")

            _uiState.update { it.copy(isTestingCarrier = true, statusMessage = "A medir ${carrierLabel}...") }

            val lat = container.speedLatencyEngine.measureLatencyAndJitter("1.1.1.1", 443, samples = 5, timeoutMs = s.defaultTimeoutMs)
            val speed = container.speedLatencyEngine.measureConservativeThroughput()
            val dns = container.dnsEngine.compare("cloudflare.com", DnsRecordType.A, s.defaultTimeoutMs)
            val dnsLat = dns.results.minOfOrNull { it.latencyMs }

            val stability = when {
                lat.packetLossPct == 0.0 && (lat.jitterMs ?: 999.0) < 15.0 -> "Estável"
                lat.packetLossPct <= 10.0 -> "Moderada"
                else -> "Instável"
            }

            container.carrierRepository.saveBenchmark(
                CarrierBenchmarkEntity(
                    carrierId = matchedId ?: "other",
                    carrierName = carrierLabel,
                    detectedOperator = snap.carrierName ?: "Desconhecida",
                    transportType = snap.transportType.label,
                    downloadMbps = speed.downloadMbps,
                    uploadMbps = speed.uploadMbps,
                    pingMs = lat.avgMs,
                    jitterMs = lat.jitterMs,
                    packetLossPct = lat.packetLossPct,
                    dnsLatencyMs = dnsLat,
                    stabilityLabel = stability,
                    isDemo = false,
                )
            )
            refreshActiveCarrier()
            _uiState.update {
                it.copy(
                    isTestingCarrier = false,
                    statusMessage = "Medição real guardada para $carrierLabel (${snap.transportType.label}).",
                )
            }
        }
    }

    fun setHistoryFilter(filter: String) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { container.historyRepository.deleteById(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            container.historyRepository.clearAll()
            _uiState.update { it.copy(statusMessage = "Histórico de diagnósticos limpo.") }
        }
    }

    fun deleteReport(id: Long) {
        viewModelScope.launch { container.reportRepository.deleteById(id) }
    }

    fun prepareExportIntent(report: RadiografiaReport, format: ExportFormat): Intent? {
        val result = container.reportExporter.exportAndShare(report, format)
        return result.onFailure { err ->
            _uiState.update { it.copy(exportError = "Erro ao exportar ${format.label}: ${err.message}") }
        }.getOrNull()
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, exportError = null) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CarrierReportsViewModel(container) as T
    }
}

package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.di.AppContainer
import com.example.domain.model.DnsComparisonReport
import com.example.domain.model.DnsRecordType
import com.example.domain.model.MtuAnalysisResult
import com.example.domain.model.PayloadLabResult
import com.example.domain.model.PayloadPattern
import com.example.domain.model.TcpTestResult
import com.example.domain.model.TlsAnalysisResult
import com.example.domain.model.UdpTestResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiagnosticsUiState(
    val isRunningTcp: Boolean = false,
    val isRunningUdp: Boolean = false,
    val tcpResult: TcpTestResult? = null,
    val udpResult: UdpTestResult? = null,
    val tcpHost: String = "cloudflare.com",
    val tcpPort: String = "443",
    val udpHost: String = "1.1.1.1",
    val udpPort: String = "53",
    val timeoutMs: String = "3000",

    val isRunningPayload: Boolean = false,
    val payloadEndpoint: String = "https://cloudflare.com/cdn-cgi/trace",
    val payloadPattern: PayloadPattern = PayloadPattern.UTF8_TEXT,
    val payloadSizeBytes: Int = 2048,
    val payloadResult: PayloadLabResult? = null,

    val isRunningDns: Boolean = false,
    val dnsDomain: String = "cloudflare.com",
    val dnsRecordType: DnsRecordType = DnsRecordType.A,
    val dnsReport: DnsComparisonReport? = null,

    val isRunningTls: Boolean = false,
    val tlsHost: String = "cloudflare.com",
    val tlsPort: String = "443",
    val tlsResult: TlsAnalysisResult? = null,

    val isRunningMtu: Boolean = false,
    val mtuHost: String = "cloudflare.com",
    val mtuResult: MtuAnalysisResult? = null,

    val statusBanner: String? = null,
)

class DiagnosticsViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiagnosticsUiState())
    val uiState: StateFlow<DiagnosticsUiState> = _uiState.asStateFlow()

    private var payloadJob: Job? = null

    fun updateTcpTarget(host: String, port: String) {
        _uiState.update { it.copy(tcpHost = host, tcpPort = port) }
    }

    fun updateUdpTarget(host: String, port: String) {
        _uiState.update { it.copy(udpHost = host, udpPort = port) }
    }

    fun updateTimeout(timeout: String) {
        _uiState.update { it.copy(timeoutMs = timeout) }
    }

    fun runTcpProbe(overrideHost: String? = null, overridePort: Int? = null) {
        val state = _uiState.value
        val host = overrideHost ?: state.tcpHost
        val port = overridePort ?: state.tcpPort.toIntOrNull() ?: 443
        val timeout = state.timeoutMs.toIntOrNull() ?: 3000

        if (overrideHost != null && overridePort != null) {
            _uiState.update { it.copy(tcpHost = overrideHost, tcpPort = overridePort.toString()) }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isRunningTcp = true, statusBanner = null) }
            val result = container.tcpEngine.probe(host, port, timeout)
            container.historyRepository.record(
                testType = "TCP",
                target = "${result.host}:${result.port}",
                protocol = "TCP",
                resultSummary = result.status.label,
                latencyMs = result.connectTimeMs,
                status = result.status.name,
                notes = result.errorDetail ?: "DNS=${result.dnsTimeMs ?: "-"}ms",
            )
            _uiState.update { it.copy(isRunningTcp = false, tcpResult = result) }
        }
    }

    fun runUdpProbe(overrideHost: String? = null, overridePort: Int? = null) {
        val state = _uiState.value
        val host = overrideHost ?: state.udpHost
        val port = overridePort ?: state.udpPort.toIntOrNull() ?: 53
        val timeout = state.timeoutMs.toIntOrNull() ?: 2500

        if (overrideHost != null && overridePort != null) {
            _uiState.update { it.copy(udpHost = overrideHost, udpPort = overridePort.toString()) }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isRunningUdp = true, statusBanner = null) }
            val result = container.udpEngine.probe(host, port, timeout, attempts = 3, compareTcp = true)
            container.historyRepository.record(
                testType = "UDP",
                target = "${result.host}:${result.port}",
                protocol = "UDP",
                resultSummary = "${result.status.label} (${result.receivedCount}/${result.sentCount})",
                latencyMs = result.avgRttMs?.toLong(),
                status = result.status.name,
                notes = result.limitationNote,
            )
            _uiState.update { it.copy(isRunningUdp = false, udpResult = result) }
        }
    }

    fun updatePayloadInputs(endpoint: String, pattern: PayloadPattern, sizeBytes: Int) {
        _uiState.update {
            it.copy(payloadEndpoint = endpoint, payloadPattern = pattern, payloadSizeBytes = sizeBytes)
        }
    }

    fun runPayloadLab() {
        val state = _uiState.value
        payloadJob?.cancel()
        payloadJob = viewModelScope.launch {
            val settings = container.preferences.settingsFlow.first()
            _uiState.update { it.copy(isRunningPayload = true, statusBanner = null) }
            try {
                val res = container.payloadLabEngine.runLabTest(
                    endpointUrl = state.payloadEndpoint,
                    pattern = state.payloadPattern,
                    requestedSizeBytes = state.payloadSizeBytes,
                    maxLimitKb = settings.payloadLimitKb,
                    compareSmallVsLarge = true,
                )
                container.historyRepository.record(
                    testType = "PAYLOAD",
                    target = res.endpoint,
                    protocol = res.protocol,
                    resultSummary = "${res.payloadSizeBytes} B | HTTP ${res.httpStatusCode ?: "-"}",
                    latencyMs = res.transmitTimeMs,
                    status = if (res.serverEchoSupported) "ECO_OK" else "LIMITADO",
                    notes = "SHA-256: ${res.sha256Sent.take(16)}...",
                )
                _uiState.update { it.copy(isRunningPayload = false, payloadResult = res) }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(isRunningPayload = false, statusBanner = "Teste de payload cancelado.") }
            }
        }
    }

    fun cancelPayloadLab() {
        payloadJob?.cancel()
        payloadJob = null
    }

    fun updateDnsInputs(domain: String, recordType: DnsRecordType) {
        _uiState.update { it.copy(dnsDomain = domain, dnsRecordType = recordType) }
    }

    fun runDnsComparison() {
        val state = _uiState.value
        viewModelScope.launch {
            val settings = container.preferences.settingsFlow.first()
            _uiState.update { it.copy(isRunningDns = true, statusBanner = null) }
            val report = container.dnsEngine.compare(state.dnsDomain, state.dnsRecordType, settings.defaultTimeoutMs)
            container.historyRepository.record(
                testType = "DNS",
                target = "${report.domain} (${report.recordType.code})",
                protocol = "DNS/DoH",
                resultSummary = if (report.hasDifferences) "Diferenças observadas" else "Consistente",
                latencyMs = report.results.minOfOrNull { it.latencyMs },
                status = if (report.hasDifferences) "DIFF" else "OK",
                notes = report.analysisNote,
            )
            _uiState.update { it.copy(isRunningDns = false, dnsReport = report) }
        }
    }

    fun updateTlsInputs(host: String, port: String) {
        _uiState.update { it.copy(tlsHost = host, tlsPort = port) }
    }

    fun runTlsAnalysis() {
        val state = _uiState.value
        val port = state.tlsPort.toIntOrNull() ?: 443
        viewModelScope.launch {
            val settings = container.preferences.settingsFlow.first()
            _uiState.update { it.copy(isRunningTls = true, statusBanner = null) }
            val res = container.tlsEngine.analyze(state.tlsHost, port, settings.defaultTimeoutMs)
            container.historyRepository.record(
                testType = "TLS",
                target = "${res.host}:${res.port}",
                protocol = res.protocolNegotiated ?: "TLS",
                resultSummary = res.trustIndicator,
                latencyMs = res.handshakeTimeMs,
                status = if (res.chainTrusted) "TRUSTED" else "FAIL",
                notes = res.cipherSuite ?: res.errorDetail.orEmpty(),
            )
            _uiState.update { it.copy(isRunningTls = false, tlsResult = res) }
        }
    }

    fun updateMtuHost(host: String) {
        _uiState.update { it.copy(mtuHost = host) }
    }

    fun runMtuAnalysis() {
        val host = _uiState.value.mtuHost
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningMtu = true, statusBanner = null) }
            val res = container.mtuEngine.analyze(host)
            container.historyRepository.record(
                testType = "MTU",
                target = host,
                protocol = "TCP/UDP",
                resultSummary = "Sistema=${res.systemReportedMtu?.let { "$it B" } ?: "N/D"}",
                latencyMs = res.steps.firstOrNull { it.latencyMs != null }?.latencyMs,
                status = if (res.systemReportedMtu != null) "OK" else "INCONCLUSIVO",
                notes = res.pmtudNote,
            )
            _uiState.update { it.copy(isRunningMtu = false, mtuResult = res) }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DiagnosticsViewModel(container) as T
    }
}

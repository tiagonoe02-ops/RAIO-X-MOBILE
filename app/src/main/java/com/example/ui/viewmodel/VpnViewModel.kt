package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.security.TargetValidator
import com.example.data.security.VpnConfigParser
import com.example.di.AppContainer
import com.example.domain.model.VpnProfile
import com.example.domain.model.VpnProtocolType
import com.example.domain.model.VpnTunnelState
import com.example.vpn.RaioXVpnService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VpnUiState(
    val isProbingId: Long? = null,
    val message: String? = null,
    val errorMessage: String? = null,
    val qrBitmap: Bitmap? = null,
    val qrProfileName: String = "",
    val qrPayloadText: String = "",
)

class VpnViewModel(
    private val container: AppContainer,
) : ViewModel() {

    val profiles: StateFlow<List<VpnProfile>> = container.vpnRepository.profiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tunnelState: StateFlow<VpnTunnelState> = RaioXVpnService.tunnelState
    val tunnelStatusMessage: StateFlow<String> = RaioXVpnService.statusMessage

    private val _uiState = MutableStateFlow(VpnUiState())
    val uiState: StateFlow<VpnUiState> = _uiState.asStateFlow()

    fun importConfigText(content: String, fallbackName: String) {
        viewModelScope.launch {
            val parsed = VpnConfigParser.parse(content, fallbackName)
            parsed.onSuccess { cfg ->
                container.vpnRepository.saveParsedProfile(cfg)
                val warnText = if (cfg.warnings.isNotEmpty()) " Avisos: ${cfg.warnings.joinToString("; ")}" else ""
                _uiState.update {
                    it.copy(
                        message = "Perfil '${cfg.suggestedName}' (${cfg.protocol.label}) guardado com cifragem Android Keystore.$warnText",
                        errorMessage = null,
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Erro ao importar perfil.", message = null) }
            }
        }
    }

    fun addManualProfile(
        name: String,
        protocol: VpnProtocolType,
        host: String,
        portText: String,
        addressCidr: String,
        dns: String,
        allowedIps: String,
        publicKey: String,
    ) {
        val hostCheck = TargetValidator.validateHost(host)
        val port = portText.toIntOrNull() ?: if (protocol == VpnProtocolType.WIREGUARD) 51820 else 1194
        if (!hostCheck.isValid || !TargetValidator.validatePort(port)) {
            _uiState.update {
                it.copy(errorMessage = hostCheck.errorMessage ?: "Porta inválida (1–65535).", message = null)
            }
            return
        }
        viewModelScope.launch {
            container.vpnRepository.saveManualProfile(
                name = name,
                protocol = protocol,
                endpointHost = hostCheck.normalizedHost,
                endpointPort = port,
                addressCidr = addressCidr,
                dnsServers = dns,
                allowedIps = allowedIps,
                publicKey = publicKey,
            )
            _uiState.update {
                it.copy(message = "Perfil VPN registado com sucesso.", errorMessage = null)
            }
        }
    }

    fun probeEndpoint(profile: VpnProfile) {
        viewModelScope.launch {
            val settings = container.preferences.settingsFlow.first()
            _uiState.update { it.copy(isProbingId = profile.id, errorMessage = null, message = null) }
            val result = container.vpnEndpointProbe.probe(profile, settings.defaultTimeoutMs)
            container.vpnRepository.updateProbe(
                id = profile.id,
                latencyMs = result.latencyMs,
                reachable = result.reachable,
                note = result.note,
            )
            container.historyRepository.record(
                testType = "VPN",
                target = "${profile.endpointHost}:${profile.endpointPort}",
                protocol = profile.protocol.label,
                resultSummary = when (result.reachable) {
                    true -> "Endpoint acessível"
                    false -> "Inacessível / Recusado"
                    null -> "Inconclusivo"
                },
                latencyMs = result.latencyMs,
                status = if (result.reachable == true) "OK" else "INFO",
                notes = result.note,
            )
            _uiState.update { it.copy(isProbingId = null, message = result.note) }
        }
    }

    fun deleteProfile(id: Long) {
        viewModelScope.launch {
            container.vpnRepository.deleteProfile(id)
            _uiState.update { it.copy(message = "Perfil removido.") }
        }
    }

    fun showQrForProfile(profile: VpnProfile) {
        val text = VpnConfigParser.buildSafeWireGuardExportTemplate(
            endpointHost = profile.endpointHost,
            endpointPort = profile.endpointPort,
            addressCidr = profile.addressCidr,
            dnsServers = profile.dnsServers,
            allowedIps = profile.allowedIps,
            publicKeyPreview = profile.publicKeyRedacted,
        )
        val bmp = VpnConfigParser.generateQrBitmap(text, 512)
        _uiState.update {
            it.copy(
                qrBitmap = bmp,
                qrProfileName = profile.name,
                qrPayloadText = text,
            )
        }
    }

    fun dismissQr() {
        _uiState.update { it.copy(qrBitmap = null, qrProfileName = "", qrPayloadText = "") }
    }

    fun clearMessages() {
        _uiState.update { it.copy(message = null, errorMessage = null) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            VpnViewModel(container) as T
    }
}

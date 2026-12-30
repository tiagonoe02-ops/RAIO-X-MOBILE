package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class VpnProtocolType(val label: String) {
    WIREGUARD("WireGuard"),
    OPENVPN_UDP("OpenVPN (UDP)"),
    OPENVPN_TCP("OpenVPN (TCP)"),
}

@Serializable
enum class VpnTunnelState(val label: String) {
    DISCONNECTED("Desligado"),
    PROBING("A verificar endpoint"),
    PERMISSION_REQUIRED("Permissão Android necessária"),
    PREPARED_NO_ENGINE("Perfil validado (motor nativo requerido)"),
    CONNECTING("A estabelecer sessão"),
    ACTIVE("Túnel activo"),
    ERROR("Erro"),
}

@Serializable
data class VpnProfile(
    val id: Long = 0,
    val name: String,
    val protocol: VpnProtocolType,
    val endpointHost: String,
    val endpointPort: Int,
    val addressCidr: String = "",
    val dnsServers: String = "",
    val allowedIps: String = "",
    val publicKeyRedacted: String = "",
    val hasEncryptedSecret: Boolean = false,
    val lastProbeLatencyMs: Long? = null,
    val lastProbeReachable: Boolean? = null,
    val lastProbeNote: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class ParsedVpnConfig(
    val suggestedName: String,
    val protocol: VpnProtocolType,
    val endpointHost: String,
    val endpointPort: Int,
    val addressCidr: String,
    val dnsServers: String,
    val allowedIps: String,
    val publicKey: String,
    val sensitiveContent: String,
    val warnings: List<String>,
)

@Serializable
data class MonitoringEvent(
    val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val eventType: String,
    val previousValue: String,
    val currentValue: String,
    val detail: String,
)

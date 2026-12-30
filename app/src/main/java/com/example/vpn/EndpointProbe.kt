package com.example.vpn

import com.example.diagnostics.TcpDiagnosticsEngine
import com.example.diagnostics.UdpDiagnosticsEngine
import com.example.domain.model.TcpProbeStatus
import com.example.domain.model.UdpProbeStatus
import com.example.domain.model.VpnProfile
import com.example.domain.model.VpnProtocolType

data class VpnEndpointProbeResult(
    val reachable: Boolean?,
    val latencyMs: Long?,
    val note: String,
)

/**
 * Verifies real endpoint reachability for legitimate WireGuard / OpenVPN profiles.
 * Remember: UDP timeout is always inconclusive, never labeled as "closed" or "tunnel up".
 */
class EndpointProbe(
    private val tcpEngine: TcpDiagnosticsEngine,
    private val udpEngine: UdpDiagnosticsEngine,
) {
    suspend fun probe(profile: VpnProfile, timeoutMs: Int = 3000): VpnEndpointProbeResult {
        return when (profile.protocol) {
            VpnProtocolType.OPENVPN_TCP -> {
                val res = tcpEngine.probe(profile.endpointHost, profile.endpointPort, timeoutMs)
                when (res.status) {
                    TcpProbeStatus.ACCESSIBLE -> VpnEndpointProbeResult(
                        reachable = true,
                        latencyMs = res.connectTimeMs,
                        note = "Endpoint TCP acessível (${res.connectTimeMs} ms). Handshake OpenVPN requer motor nativo.",
                    )
                    TcpProbeStatus.REFUSED -> VpnEndpointProbeResult(
                        reachable = false,
                        latencyMs = null,
                        note = "Ligação recusada (TCP RST) em ${profile.endpointHost}:${profile.endpointPort}.",
                    )
                    TcpProbeStatus.TIMEOUT -> VpnEndpointProbeResult(
                        reachable = null,
                        latencyMs = null,
                        note = "Timeout TCP — inconclusivo (possível firewall ou perda de pacote).",
                    )
                    TcpProbeStatus.DNS_ERROR -> VpnEndpointProbeResult(
                        reachable = false,
                        latencyMs = null,
                        note = "Erro DNS ao resolver ${profile.endpointHost}.",
                    )
                    TcpProbeStatus.INCONCLUSIVE -> VpnEndpointProbeResult(
                        reachable = null,
                        latencyMs = null,
                        note = res.errorDetail ?: "Resultado inconclusivo.",
                    )
                }
            }
            VpnProtocolType.WIREGUARD, VpnProtocolType.OPENVPN_UDP -> {
                val res = udpEngine.probe(
                    rawHost = profile.endpointHost,
                    port = profile.endpointPort,
                    timeoutMs = timeoutMs.coerceAtMost(2500),
                    attempts = 1,
                    compareTcp = false,
                )
                if (res.status == UdpProbeStatus.RESPONSE_RECEIVED) {
                    VpnEndpointProbeResult(
                        reachable = true,
                        latencyMs = res.avgRttMs?.toLong(),
                        note = "Resposta UDP recebida (${res.avgRttMs?.toLong()} ms).",
                    )
                } else {
                    VpnEndpointProbeResult(
                        reachable = null,
                        latencyMs = null,
                        note = "Sem resposta UDP (esperado em WireGuard/OpenVPN que silenciosamente ignoram pacotes sem chave/handshake válido). Estado: inconclusivo.",
                    )
                }
            }
        }
    }
}

package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TransportType(val label: String) {
    WIFI("Wi-Fi"),
    CELLULAR("Dados Móveis"),
    ETHERNET("Ethernet"),
    NONE("Sem Ligação"),
    OTHER("Outro"),
}

@Serializable
enum class SeverityLevel {
    OK,
    INFO,
    WARNING,
    ERROR,
}

@Serializable
data class TerminalEvent(
    val id: Long = System.nanoTime(),
    val timestampMs: Long = System.currentTimeMillis(),
    val module: String,
    val message: String,
    val severity: SeverityLevel = SeverityLevel.INFO,
)

@Serializable
data class NetworkSnapshot(
    val timestampMs: Long = System.currentTimeMillis(),
    val isConnected: Boolean = false,
    val hasInternetCapability: Boolean = false,
    val isValidated: Boolean = false,
    val transportType: TransportType = TransportType.NONE,
    val localIpv4: String? = null,
    val localIpv6: String? = null,
    val publicIp: String? = null,
    val publicIpConsentGranted: Boolean = false,
    val activeDnsServers: List<String> = emptyList(),
    val isVpnActive: Boolean = false,
    val isMetered: Boolean = false,
    val carrierName: String? = null,
    val simOperatorMccMnc: String? = null,
    val interfaceName: String? = null,
    val linkMtu: Int? = null,
    val downstreamBandwidthKbps: Int? = null,
    val upstreamBandwidthKbps: Int? = null,
    val latencyMs: Double? = null,
    val jitterMs: Double? = null,
    val packetLossPct: Double? = null,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val privateDnsActive: Boolean = false,
    val privateDnsServer: String? = null,
    val isDemo: Boolean = false,
)

@Serializable
enum class TcpProbeStatus(val label: String, val explanation: String) {
    ACCESSIBLE("Porta acessível", "Handshake TCP estabelecido com sucesso."),
    REFUSED("Ligação recusada", "O host respondeu com RST — porta fechada ou serviço inactivo."),
    TIMEOUT("Timeout", "Sem resposta dentro do tempo limite. Não se pode concluir que está fechada."),
    DNS_ERROR("Erro DNS", "Falha ao resolver o nome de domínio antes da ligação."),
    INCONCLUSIVE("Inconclusivo", "Condição de rede ou erro indeterminado impediu a conclusão."),
}

@Serializable
data class TcpTestResult(
    val host: String,
    val resolvedIp: String? = null,
    val port: Int,
    val serviceHint: String,
    val status: TcpProbeStatus,
    val connectTimeMs: Long? = null,
    val dnsTimeMs: Long? = null,
    val timeoutMs: Int,
    val errorDetail: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val isDemo: Boolean = false,
)

@Serializable
enum class UdpProbeStatus(val label: String) {
    RESPONSE_RECEIVED("Resposta UDP recebida"),
    TIMEOUT_INCONCLUSIVE("Sem resposta (inconclusivo)"),
    ERROR("Erro de socket"),
}

@Serializable
data class UdpTestResult(
    val host: String,
    val resolvedIp: String? = null,
    val port: Int,
    val probeType: String,
    val sentCount: Int,
    val receivedCount: Int,
    val lossPct: Double?,
    val avgRttMs: Double?,
    val minRttMs: Double?,
    val maxRttMs: Double?,
    val status: UdpProbeStatus,
    val tcpComparisonMs: Long? = null,
    val limitationNote: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isDemo: Boolean = false,
)

@Serializable
enum class PayloadPattern(val label: String, val description: String) {
    ZERO_BYTES("Zero Bytes (0x00)", "Sequência uniforme de bytes nulos para análise de compressão."),
    FF_BYTES("Bytes FF (0xFF)", "Padrão máximo de bits para verificação de integridade."),
    UTF8_TEXT("Texto UTF-8", "Texto estruturado com caracteres acentuados em português."),
    JSON_DATA("JSON", "Objecto JSON técnico com metadados de diagnóstico."),
    COMPRESSED_GZIP("GZIP Comprimido", "Dados previamente comprimidos com GZIP."),
    RANDOM_BINARY("Binário Aleatório", "Bytes gerados por SecureRandom (baixa compressibilidade)."),
}

@Serializable
data class PayloadLabResult(
    val endpoint: String,
    val protocol: String,
    val pattern: PayloadPattern,
    val payloadSizeBytes: Int,
    val compressedSizeBytes: Int,
    val compressionRatio: Double,
    val sha256Sent: String,
    val sha256Received: String?,
    val integrityVerified: Boolean?,
    val contentModified: Boolean?,
    val transmitTimeMs: Long,
    val httpStatusCode: Int? = null,
    val httpHeaders: Map<String, String> = emptyMap(),
    val hexPreview: String,
    val smallVsLargeNote: String,
    val serverEchoSupported: Boolean,
    val limitationNote: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isDemo: Boolean = false,
)

@Serializable
enum class DnsRecordType(val code: String) {
    A("A"),
    AAAA("AAAA"),
    CNAME("CNAME"),
    MX("MX"),
    TXT("TXT"),
    NS("NS"),
    SOA("SOA"),
    SRV("SRV"),
    CAA("CAA"),
    SPF("SPF"),
    DMARC("DMARC"),
}

@Serializable
data class DnsResolverResult(
    val resolverName: String,
    val resolverEndpoint: String,
    val domain: String,
    val recordType: DnsRecordType,
    val answers: List<String>,
    val latencyMs: Long,
    val ttlSeconds: Int? = null,
    val statusCode: String,
    val error: String? = null,
    val cacheObserved: Boolean = false,
)

@Serializable
data class DnsComparisonReport(
    val domain: String,
    val recordType: DnsRecordType,
    val results: List<DnsResolverResult>,
    val hasDifferences: Boolean,
    val analysisNote: String,
    val hypotheses: List<String>,
    val timestampMs: Long = System.currentTimeMillis(),
    val isDemo: Boolean = false,
)

@Serializable
data class TlsCertificateInfo(
    val subject: String,
    val issuer: String,
    val sans: List<String>,
    val validFrom: String,
    val validUntil: String,
    val daysUntilExpiry: Long,
    val serialHex: String,
    val signatureAlgorithm: String,
    val isExpired: Boolean,
    val isSelfSigned: Boolean,
)

@Serializable
data class TlsAnalysisResult(
    val host: String,
    val port: Int,
    val protocolNegotiated: String?,
    val tls12Supported: Boolean,
    val tls13Supported: Boolean,
    val cipherSuite: String?,
    val alpnProtocol: String?,
    val httpsCompatible: Boolean,
    val chainTrusted: Boolean,
    val certificates: List<TlsCertificateInfo>,
    val handshakeTimeMs: Long,
    val trustIndicator: String,
    val warnings: List<String>,
    val errorDetail: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val isDemo: Boolean = false,
)

@Serializable
data class MtuProbeStep(
    val payloadBytes: Int,
    val protocol: String,
    val succeeded: Boolean?,
    val latencyMs: Long?,
    val note: String,
)

@Serializable
data class MtuAnalysisResult(
    val interfaceName: String?,
    val systemReportedMtu: Int?,
    val estimatedPathMtu: Int?,
    val fragmentationObserved: Boolean?,
    val steps: List<MtuProbeStep>,
    val pmtudNote: String,
    val limitationNote: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isDemo: Boolean = false,
)

@Serializable
data class PortInfo(
    val port: Int,
    val protocol: String,
    val service: String,
    val category: String,
    val description: String,
    val defaultSafeTestable: Boolean = true,
)

@Serializable
data class ProtocolInfo(
    val id: String,
    val name: String,
    val layer: String,
    val transport: String,
    val description: String,
    val commonUse: String,
    val androidSupportStatus: String,
    val diagnosticMethod: String,
    val knownLimitations: String,
    val isSupportedForActiveTest: Boolean,
)

@Serializable
data class CarrierProfile(
    val id: String,
    val name: String,
    val country: String,
    val mccMncHints: List<String>,
)

@Serializable
data class ScoreCriterion(
    val name: String,
    val weight: Int,
    val score: Int,
    val maxScore: Int,
    val explanation: String,
)

@Serializable
data class RadiografiaReport(
    val id: Long = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val summary: String,
    val totalScore: Int,
    val criteria: List<ScoreCriterion>,
    val snapshot: NetworkSnapshot,
    val tcpResults: List<TcpTestResult>,
    val udpResults: List<UdpTestResult>,
    val dnsReport: DnsComparisonReport?,
    val tlsResult: TlsAnalysisResult?,
    val mtuResult: MtuAnalysisResult?,
    val anomalies: List<String>,
    val recommendations: List<String>,
    val isDemo: Boolean = false,
)

package com.example.diagnostics

import com.example.domain.model.DnsComparisonReport
import com.example.domain.model.DnsRecordType
import com.example.domain.model.DnsResolverResult
import com.example.domain.model.MtuAnalysisResult
import com.example.domain.model.MtuProbeStep
import com.example.domain.model.NetworkSnapshot
import com.example.domain.model.RadiografiaReport
import com.example.domain.model.ScoreCriterion
import com.example.domain.model.TcpProbeStatus
import com.example.domain.model.TcpTestResult
import com.example.domain.model.TlsAnalysisResult
import com.example.domain.model.TlsCertificateInfo
import com.example.domain.model.TransportType
import com.example.domain.model.UdpProbeStatus
import com.example.domain.model.UdpTestResult

/**
 * Strictly isolated DEMO mode dataset.
 * ALWAYS tagged with isDemo = true and NEVER mixed with real network measurements.
 */
object DemoDataProvider {

    fun demoSnapshot(): NetworkSnapshot = NetworkSnapshot(
        isConnected = true,
        hasInternetCapability = true,
        isValidated = true,
        transportType = TransportType.CELLULAR,
        localIpv4 = "10.204.12.88",
        localIpv6 = "2001:db8:42::10",
        publicIp = "197.249.0.10 (DEMO)",
        publicIpConsentGranted = true,
        activeDnsServers = listOf("1.1.1.1", "8.8.8.8"),
        isVpnActive = false,
        isMetered = true,
        carrierName = "Vodacom Moçambique [DEMO]",
        simOperatorMccMnc = "64304",
        interfaceName = "rmnet_data0",
        linkMtu = 1500,
        latencyMs = 46.2,
        jitterMs = 7.4,
        packetLossPct = 0.0,
        downloadMbps = 38.5,
        uploadMbps = 14.2,
        privateDnsActive = true,
        privateDnsServer = "one.one.one.one",
        isDemo = true,
    )

    fun demoReport(): RadiografiaReport = RadiografiaReport(
        summary = "[MODO DEMO — SIMULADO] Ligação 4G estável com DNS consistente e TLS 1.3 válido.",
        totalScore = 92,
        criteria = listOf(
            ScoreCriterion("Conectividade & Validação", 20, 20, 20, "Simulação: ligação validada."),
            ScoreCriterion("Latência TCP", 20, 18, 20, "Simulação: 46.2 ms médios."),
            ScoreCriterion("Estabilidade (Perda)", 20, 20, 20, "Simulação: 0% de perda."),
            ScoreCriterion("Acesso TCP", 15, 15, 15, "Simulação: 2/2 portas acessíveis."),
            ScoreCriterion("Resposta UDP", 10, 9, 10, "Simulação: resposta DNS recebida."),
            ScoreCriterion("TLS & Consistência DNS", 15, 10, 15, "Simulação: TLS 1.3 válido."),
        ),
        snapshot = demoSnapshot(),
        tcpResults = listOf(
            TcpTestResult("cloudflare.com", "104.16.132.229", 443, "HTTPS", TcpProbeStatus.ACCESSIBLE, 44, 18, 3000, isDemo = true),
            TcpTestResult("dns.google", "8.8.8.8", 443, "HTTPS", TcpProbeStatus.ACCESSIBLE, 51, 14, 3000, isDemo = true),
        ),
        udpResults = listOf(
            UdpTestResult("1.1.1.1", "1.1.1.1", 53, "DNS Wire Query (RFC 1035)", 2, 2, 0.0, 39.5, 37.0, 42.0, UdpProbeStatus.RESPONSE_RECEIVED, 44, "Dados simulados para demonstração.", isDemo = true),
        ),
        dnsReport = DnsComparisonReport(
            domain = "cloudflare.com",
            recordType = DnsRecordType.A,
            results = listOf(
                DnsResolverResult("Cloudflare DoH", "https://cloudflare-dns.com/dns-query", "cloudflare.com", DnsRecordType.A, listOf("104.16.132.229", "104.16.133.229"), 41, 300, "NOERROR"),
                DnsResolverResult("Quad9 DoH", "https://dns.quad9.net:5053/dns-query", "cloudflare.com", DnsRecordType.A, listOf("104.16.132.229", "104.16.133.229"), 58, 290, "NOERROR"),
            ),
            hasDifferences = false,
            analysisNote = "[DEMO] Respostas simuladas consistentes.",
            hypotheses = listOf("Dados simulados exclusivamente para visualização do modo DEMO."),
            isDemo = true,
        ),
        tlsResult = TlsAnalysisResult(
            host = "cloudflare.com",
            port = 443,
            protocolNegotiated = "TLSv1.3",
            tls12Supported = true,
            tls13Supported = true,
            cipherSuite = "TLS_AES_256_GCM_SHA384",
            alpnProtocol = "h2",
            httpsCompatible = true,
            chainTrusted = true,
            certificates = listOf(
                TlsCertificateInfo(
                    subject = "CN=cloudflare.com",
                    issuer = "CN=DEMO CA",
                    sans = listOf("cloudflare.com", "*.cloudflare.com"),
                    validFrom = "2026-01-01 00:00",
                    validUntil = "2027-01-01 00:00",
                    daysUntilExpiry = 365,
                    serialHex = "00DEMO1234",
                    signatureAlgorithm = "SHA256withECDSA",
                    isExpired = false,
                    isSelfSigned = false,
                )
            ),
            handshakeTimeMs = 62,
            trustIndicator = "[DEMO] Confiança forte simulada",
            warnings = listOf("Este registo pertence ao modo DEMO e não reflecte uma medição real."),
            isDemo = true,
        ),
        mtuResult = MtuAnalysisResult(
            interfaceName = "rmnet_data0",
            systemReportedMtu = 1500,
            estimatedPathMtu = 1500,
            fragmentationObserved = false,
            steps = listOf(
                MtuProbeStep(512, "TCP/HTTPS", true, 48, "[DEMO] OK"),
                MtuProbeStep(1400, "TCP/HTTPS", true, 54, "[DEMO] OK"),
            ),
            pmtudNote = "[DEMO] MTU simulado de 1500 bytes.",
            limitationNote = "Dados simulados para demonstração.",
            isDemo = true,
        ),
        anomalies = emptyList(),
        recommendations = listOf("[DEMO] Active medições reais para auditar a sua ligação actual."),
        isDemo = true,
    )
}

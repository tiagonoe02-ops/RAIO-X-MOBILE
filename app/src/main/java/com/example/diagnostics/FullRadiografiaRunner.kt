package com.example.diagnostics

import com.example.domain.model.DnsRecordType
import com.example.domain.model.RadiografiaReport
import com.example.domain.model.ScoreCriterion
import com.example.domain.model.SeverityLevel
import com.example.domain.model.TcpProbeStatus
import com.example.domain.model.TerminalEvent
import com.example.domain.model.UdpProbeStatus
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.Locale

/**
 * Orchestrates a complete multi-stage "RADIOGRAFIA" diagnostic scan with live progress,
 * terminal event streaming, transparent explainable scoring, and defensive recommendations.
 */
class FullRadiografiaRunner(
    private val networkInfoProvider: NetworkInfoProvider,
    private val speedLatencyEngine: SpeedLatencyEngine,
    private val tcpEngine: TcpDiagnosticsEngine,
    private val udpEngine: UdpDiagnosticsEngine,
    private val dnsEngine: DnsDensityEngine,
    private val tlsEngine: TlsContrastEngine,
    private val mtuEngine: MtuAnalyzerEngine,
) {
    suspend fun runFullScan(
        timeoutMs: Int,
        publicIpConsent: Boolean,
        includeSpeedTest: Boolean = true,
        onProgress: (Float, String) -> Unit,
        onEvent: (TerminalEvent) -> Unit,
    ): RadiografiaReport {
        onProgress(0.05f, "A recolher estado da interface...")
        onEvent(TerminalEvent(module = "SISTEMA", message = "Início da RADIOGRAFIA completa de rede.", severity = SeverityLevel.INFO))

        val baseSnapshot = networkInfoProvider.captureSnapshot(publicIpConsentGranted = publicIpConsent)
        onEvent(
            TerminalEvent(
                module = "REDE",
                message = "Ligação: ${baseSnapshot.transportType.label} | Internet=${baseSnapshot.hasInternetCapability} | Validada=${baseSnapshot.isValidated} | VPN=${baseSnapshot.isVpnActive}",
                severity = if (baseSnapshot.isConnected) SeverityLevel.OK else SeverityLevel.WARNING,
            )
        )

        val publicIp = if (publicIpConsent && baseSnapshot.isConnected) {
            onEvent(TerminalEvent(module = "IP", message = "A consultar IP público autorizado...", severity = SeverityLevel.INFO))
            speedLatencyEngine.fetchPublicIpIfConsented(true)
        } else {
            null
        }

        currentCoroutineContext().ensureActive()
        onProgress(0.18f, "A medir latência, jitter e perda...")
        val latSummary = if (baseSnapshot.isConnected) {
            speedLatencyEngine.measureLatencyAndJitter("1.1.1.1", 443, samples = 5, timeoutMs = timeoutMs)
        } else {
            LatencySummary(null, null, 100.0, emptyList())
        }
        onEvent(
            TerminalEvent(
                module = "LATÊNCIA",
                message = "Média=${latSummary.avgMs?.let { "%.1f ms".format(Locale.US, it) } ?: "N/D"} | Jitter=${latSummary.jitterMs?.let { "%.1f ms".format(Locale.US, it) } ?: "N/D"} | Perda=${"%.0f%%".format(Locale.US, latSummary.packetLossPct)}",
                severity = when {
                    latSummary.packetLossPct > 20 -> SeverityLevel.ERROR
                    latSummary.avgMs != null && latSummary.avgMs < 100 -> SeverityLevel.OK
                    else -> SeverityLevel.WARNING
                },
            )
        )

        currentCoroutineContext().ensureActive()
        onProgress(0.32f, "FEIXE: A testar TCP 443 / 80...")
        val tcpResults = if (baseSnapshot.isConnected) {
            listOf(
                tcpEngine.probe("cloudflare.com", 443, timeoutMs),
                tcpEngine.probe("dns.google", 443, timeoutMs),
            )
        } else {
            emptyList()
        }
        tcpResults.forEach { res ->
            onEvent(
                TerminalEvent(
                    module = "FEIXE.TCP",
                    message = "${res.host}:${res.port} -> ${res.status.label} (${res.connectTimeMs?.let { "${it}ms" } ?: "-"})",
                    severity = if (res.status == TcpProbeStatus.ACCESSIBLE) SeverityLevel.OK else SeverityLevel.WARNING,
                )
            )
        }

        currentCoroutineContext().ensureActive()
        onProgress(0.46f, "FEIXE: A testar UDP DNS/NTP...")
        val udpResults = if (baseSnapshot.isConnected) {
            listOf(
                udpEngine.probe("1.1.1.1", 53, timeoutMs = timeoutMs.coerceAtMost(2500), attempts = 2, compareTcp = false),
                udpEngine.probe("time.google.com", 123, timeoutMs = timeoutMs.coerceAtMost(2500), attempts = 1, compareTcp = false),
            )
        } else {
            emptyList()
        }
        udpResults.forEach { res ->
            onEvent(
                TerminalEvent(
                    module = "FEIXE.UDP",
                    message = "${res.host}:${res.port} -> ${res.status.label} (${res.receivedCount}/${res.sentCount})",
                    severity = if (res.status == UdpProbeStatus.RESPONSE_RECEIVED) SeverityLevel.OK else SeverityLevel.INFO,
                )
            )
        }

        currentCoroutineContext().ensureActive()
        onProgress(0.60f, "DENSIDADE DNS: A comparar resolvedores...")
        val dnsReport = if (baseSnapshot.isConnected) {
            dnsEngine.compare("cloudflare.com", DnsRecordType.A, timeoutMs)
        } else {
            null
        }
        dnsReport?.let {
            onEvent(
                TerminalEvent(
                    module = "DNS",
                    message = it.analysisNote,
                    severity = if (it.hasDifferences) SeverityLevel.WARNING else SeverityLevel.OK,
                )
            )
        }

        currentCoroutineContext().ensureActive()
        onProgress(0.74f, "CONTRASTE TLS: A validar cadeia X.509...")
        val tlsResult = if (baseSnapshot.isConnected) {
            tlsEngine.analyze("cloudflare.com", 443, timeoutMs)
        } else {
            null
        }
        tlsResult?.let {
            onEvent(
                TerminalEvent(
                    module = "TLS",
                    message = "${it.protocolNegotiated ?: "N/D"} | ALPN=${it.alpnProtocol ?: "N/D"} | ${it.trustIndicator}",
                    severity = if (it.chainTrusted) SeverityLevel.OK else SeverityLevel.ERROR,
                )
            )
        }

        currentCoroutineContext().ensureActive()
        onProgress(0.86f, "MTU: A verificar interface e payloads...")
        val mtuResult = mtuEngine.analyze("cloudflare.com")
        onEvent(
            TerminalEvent(
                module = "MTU",
                message = "Sistema=${mtuResult.systemReportedMtu?.let { "$it B" } ?: "não exposto"}",
                severity = SeverityLevel.INFO,
            )
        )

        currentCoroutineContext().ensureActive()
        val speedSummary = if (includeSpeedTest && baseSnapshot.isConnected) {
            onProgress(0.93f, "A medir throughput conservador...")
            speedLatencyEngine.measureConservativeThroughput()
        } else {
            SpeedSummary(null, null, "Teste de velocidade omitido.")
        }

        val finalSnapshot = baseSnapshot.copy(
            publicIp = publicIp,
            latencyMs = latSummary.avgMs,
            jitterMs = latSummary.jitterMs,
            packetLossPct = latSummary.packetLossPct,
            downloadMbps = speedSummary.downloadMbps,
            uploadMbps = speedSummary.uploadMbps,
        )

        val (criteria, totalScore) = computeExplainableScore(
            isConnected = finalSnapshot.isConnected,
            isValidated = finalSnapshot.isValidated,
            avgLatencyMs = latSummary.avgMs,
            packetLossPct = latSummary.packetLossPct,
            tcpResults = tcpResults,
            udpResults = udpResults,
            dnsDiff = dnsReport?.hasDifferences ?: false,
            tlsTrusted = tlsResult?.chainTrusted == true,
            tls13 = tlsResult?.tls13Supported == true,
        )

        val anomalies = mutableListOf<String>()
        val recommendations = mutableListOf<String>()

        if (!finalSnapshot.isConnected) {
            anomalies += "Dispositivo sem ligação de rede activa."
            recommendations += "Active Wi-Fi ou Dados Móveis e repita a radiografia."
        }
        if (latSummary.packetLossPct > 10.0) {
            anomalies += "Perda de pacotes TCP elevada (${"%.0f%%".format(Locale.US, latSummary.packetLossPct)})."
            recommendations += "Verifique força do sinal móvel/Wi-Fi ou teste noutra operadora/AP."
        }
        if (latSummary.avgMs != null && latSummary.avgMs > 180.0) {
            anomalies += "Latência média alta (${"%.1f ms".format(Locale.US, latSummary.avgMs)})."
        }
        if (!finalSnapshot.privateDnsActive) {
            recommendations += "Considere activar o DNS Privado (DoT) nas definições do Android para maior privacidade."
        }
        if (dnsReport?.hasDifferences == true) {
            anomalies += "Diferenças observadas entre resolvedores DNS (pode ser CDN/GeoDNS legítimo)."
            recommendations += "Compare os registos A/AAAA/TXT no módulo Densidade DNS antes de tirar conclusões."
        }
        if (tlsResult != null && !tlsResult.chainTrusted) {
            anomalies += "Falha de validação estrita TLS em cloudflare.com:443."
            recommendations += "Confirme a data/hora do sistema e verifique se existe portal cativo."
        }
        if (anomalies.isEmpty() && finalSnapshot.isConnected) {
            recommendations += "Conectividade, DNS e TLS apresentam comportamento estável nesta amostra."
        }

        val summary = if (!finalSnapshot.isConnected) {
            "Sem ligação de rede activa para diagnóstico externo."
        } else {
            "Radiografia concluída: pontuação $totalScore/100 via ${finalSnapshot.transportType.label}."
        }

        onProgress(1.0f, "Radiografia concluída")
        onEvent(TerminalEvent(module = "RELATÓRIO", message = summary, severity = SeverityLevel.OK))

        return RadiografiaReport(
            summary = summary,
            totalScore = totalScore,
            criteria = criteria,
            snapshot = finalSnapshot,
            tcpResults = tcpResults,
            udpResults = udpResults,
            dnsReport = dnsReport,
            tlsResult = tlsResult,
            mtuResult = mtuResult,
            anomalies = anomalies,
            recommendations = recommendations,
            isDemo = false,
        )
    }

    fun computeExplainableScore(
        isConnected: Boolean,
        isValidated: Boolean,
        avgLatencyMs: Double?,
        packetLossPct: Double,
        tcpResults: List<com.example.domain.model.TcpTestResult>,
        udpResults: List<com.example.domain.model.UdpTestResult>,
        dnsDiff: Boolean,
        tlsTrusted: Boolean,
        tls13: Boolean,
    ): Pair<List<ScoreCriterion>, Int> {
        val connScore = when {
            isConnected && isValidated -> 20
            isConnected -> 12
            else -> 0
        }
        val latencyScore = when {
            avgLatencyMs == null -> 0
            avgLatencyMs <= 50 -> 20
            avgLatencyMs <= 100 -> 16
            avgLatencyMs <= 180 -> 11
            else -> 6
        }
        val stabilityScore = when {
            !isConnected -> 0
            packetLossPct == 0.0 -> 20
            packetLossPct <= 10.0 -> 14
            packetLossPct <= 25.0 -> 8
            else -> 2
        }
        val tcpOkCount = tcpResults.count { it.status == TcpProbeStatus.ACCESSIBLE }
        val tcpScore = if (tcpResults.isEmpty()) 0 else ((tcpOkCount.toFloat() / tcpResults.size) * 15).toInt()
        val udpOk = udpResults.any { it.status == UdpProbeStatus.RESPONSE_RECEIVED }
        val udpScore = if (udpOk) 10 else if (udpResults.isEmpty()) 0 else 4
        val securityScore = when {
            tlsTrusted && tls13 && !dnsDiff -> 15
            tlsTrusted && !dnsDiff -> 12
            tlsTrusted -> 10
            else -> 0
        }

        val criteria = listOf(
            ScoreCriterion(
                name = "Conectividade & Validação",
                weight = 20,
                score = connScore,
                maxScore = 20,
                explanation = if (isValidated) "Ligação validada pelo Android." else if (isConnected) "Ligado, mas validação pendente." else "Offline.",
            ),
            ScoreCriterion(
                name = "Latência TCP",
                weight = 20,
                score = latencyScore,
                maxScore = 20,
                explanation = avgLatencyMs?.let { "Média de ${"%.1f".format(Locale.US, it)} ms (≤50 ms = pontuação máxima)." } ?: "Sem amostra.",
            ),
            ScoreCriterion(
                name = "Estabilidade (Perda)",
                weight = 20,
                score = stabilityScore,
                maxScore = 20,
                explanation = "Perda observada: ${"%.0f%%".format(Locale.US, packetLossPct)}.",
            ),
            ScoreCriterion(
                name = "Acesso TCP",
                weight = 15,
                score = tcpScore,
                maxScore = 15,
                explanation = "$tcpOkCount/${tcpResults.size} endpoints TCP acessíveis.",
            ),
            ScoreCriterion(
                name = "Resposta UDP",
                weight = 10,
                score = udpScore,
                maxScore = 10,
                explanation = if (udpOk) "Pelo menos uma resposta UDP real recebida (DNS/NTP)." else "Sem resposta UDP confirmada (inconclusivo).",
            ),
            ScoreCriterion(
                name = "TLS & Consistência DNS",
                weight = 15,
                score = securityScore,
                maxScore = 15,
                explanation = when {
                    !tlsTrusted -> "Cadeia TLS não validada."
                    dnsDiff -> "TLS válido; pequenas diferenças entre resolvedores DNS."
                    tls13 -> "TLS 1.3 negociado e DNS consistente."
                    else -> "TLS 1.2 válido e DNS consistente."
                },
            ),
        )
        return criteria to criteria.sumOf { it.score }
    }
}

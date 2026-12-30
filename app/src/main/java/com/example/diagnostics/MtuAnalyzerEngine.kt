package com.example.diagnostics

import com.example.data.security.TargetValidator
import com.example.domain.model.MtuAnalysisResult
import com.example.domain.model.MtuProbeStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Honest MTU analyzer reading OS-exposed LinkProperties/NetworkInterface MTU
 * and running progressive controlled TCP/UDP payload probes.
 */
class MtuAnalyzerEngine(
    private val networkInfoProvider: NetworkInfoProvider,
    private val httpClient: OkHttpClient,
    private val udpEngine: UdpDiagnosticsEngine,
) {
    suspend fun analyze(targetHost: String = "cloudflare.com"): MtuAnalysisResult = withContext(Dispatchers.IO) {
        val snapshot = networkInfoProvider.captureSnapshot()
        val reportedMtu = snapshot.linkMtu
        val hostCheck = TargetValidator.validateHost(targetHost)
        val steps = mutableListOf<MtuProbeStep>()

        if (!snapshot.isConnected || !hostCheck.isValid) {
            return@withContext MtuAnalysisResult(
                interfaceName = snapshot.interfaceName,
                systemReportedMtu = reportedMtu,
                estimatedPathMtu = null,
                fragmentationObserved = null,
                steps = steps,
                pmtudNote = "Sem ligação ou host inválido — não foi possível testar PMTUD.",
                limitationNote = "No Android não-root não é possível enviar pacotes ICMP com bit DF (Don't Fragment) directo. Valores não expostos pelo SO nunca são inventados.",
            )
        }

        val host = hostCheck.normalizedHost
        val sizes = listOf(512, 1200, 1400, 1472)
        var highestTcpOk: Int? = null
        var anyTcpFail = false

        for (size in sizes) {
            currentCoroutineContext().ensureActive()
            val payload = ByteArray(size) { 0x41 }
            val startNs = System.nanoTime()
            val tcpOk = runCatching {
                val req = Request.Builder()
                    .url("https://$host/")
                    .post(payload.toRequestBody("application/octet-stream".toMediaType()))
                    .header("X-RaioX-MTU-Test", "$size")
                    .build()
                httpClient.newCall(req).execute().use { it.code in 200..499 }
            }.getOrDefault(false)
            val elapsed = (System.nanoTime() - startNs) / 1_000_000L
            if (tcpOk) highestTcpOk = size else anyTcpFail = true
            steps += MtuProbeStep(
                payloadBytes = size,
                protocol = "TCP/HTTPS",
                succeeded = tcpOk,
                latencyMs = elapsed,
                note = if (tcpOk) "Resposta recebida (${elapsed} ms)" else "Falha ou bloqueio neste tamanho",
            )
        }

        // Single safe UDP DNS query to observe small datagram response
        val dnsIp = snapshot.activeDnsServers.firstOrNull() ?: "1.1.1.1"
        val udpRes = runCatching {
            val socket = DatagramSocket().apply { soTimeout = 2000 }
            socket.use { s ->
                val pkt = udpEngine.buildDnsQueryPacket("example.com", 1)
                val startNs = System.nanoTime()
                s.send(DatagramPacket(pkt, pkt.size, InetAddress.getByName(dnsIp), 53))
                val recv = ByteArray(1500)
                val resp = DatagramPacket(recv, recv.size)
                s.receive(resp)
                val elapsed = (System.nanoTime() - startNs) / 1_000_000L
                MtuProbeStep(
                    payloadBytes = resp.length,
                    protocol = "UDP/DNS",
                    succeeded = true,
                    latencyMs = elapsed,
                    note = "Datagrama DNS padrão (${resp.length} B) recebido sem erro.",
                )
            }
        }.getOrElse {
            MtuProbeStep(
                payloadBytes = 64,
                protocol = "UDP/DNS",
                succeeded = null,
                latencyMs = null,
                note = "Inconclusivo: sem resposta UDP do resolvedor $dnsIp.",
            )
        }
        steps += udpRes

        val pmtudNote = when {
            reportedMtu != null ->
                "O sistema Android reportou MTU = $reportedMtu bytes na interface ${snapshot.interfaceName ?: "activa"}."
            highestTcpOk != null ->
                "O SO não expôs o MTU da interface; probes TCP responderam até $highestTcpOk B de payload (TCP segmenta automaticamente via MSS)."
            else ->
                "Inconclusivo: o sistema Android não disponibilizou o MTU e as sondas não confirmaram o limite do caminho."
        }

        MtuAnalysisResult(
            interfaceName = snapshot.interfaceName,
            systemReportedMtu = reportedMtu,
            estimatedPathMtu = reportedMtu,
            fragmentationObserved = if (anyTcpFail && highestTcpOk != null) null else false,
            steps = steps,
            pmtudNote = pmtudNote,
            limitationNote = "Limitação Android: sem permissões root (raw sockets / IP_MTU_DISCOVER=DO), o RAIO-X não pode garantir detecção de fragmentação IPv4/PMTUD ICMP tipo 3 código 4.",
        )
    }
}

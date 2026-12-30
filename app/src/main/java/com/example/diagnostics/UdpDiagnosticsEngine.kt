package com.example.diagnostics

import com.example.data.security.TargetValidator
import com.example.domain.model.UdpProbeStatus
import com.example.domain.model.UdpTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import kotlin.random.Random

/**
 * Controlled UDP diagnostics using real protocol-aware probes (DNS wire query on 53,
 * SNTP query on 123, or small diagnostic datagram on authorized endpoints).
 * Never declares a UDP port "open" merely because sending succeeded.
 */
class UdpDiagnosticsEngine(
    private val tcpEngine: TcpDiagnosticsEngine,
) {

    suspend fun probe(
        rawHost: String,
        port: Int,
        timeoutMs: Int = 2500,
        attempts: Int = 3,
        compareTcp: Boolean = true,
    ): UdpTestResult = withContext(Dispatchers.IO) {
        val safeTimeout = timeoutMs.coerceIn(500, 6000)
        val safeAttempts = attempts.coerceIn(1, 5)
        val validation = TargetValidator.validateHost(rawHost)
        if (!validation.isValid || !TargetValidator.validatePort(port)) {
            return@withContext UdpTestResult(
                host = rawHost,
                port = port,
                probeType = "Inválido",
                sentCount = 0,
                receivedCount = 0,
                lossPct = null,
                avgRttMs = null,
                minRttMs = null,
                maxRttMs = null,
                status = UdpProbeStatus.ERROR,
                limitationNote = validation.errorMessage ?: "Porta UDP inválida.",
            )
        }

        val host = validation.normalizedHost
        val address = runCatching { InetAddress.getByName(host) }.getOrElse { error ->
            return@withContext UdpTestResult(
                host = host,
                port = port,
                probeType = "DNS/SNTP/Datagrama",
                sentCount = 0,
                receivedCount = 0,
                lossPct = null,
                avgRttMs = null,
                minRttMs = null,
                maxRttMs = null,
                status = UdpProbeStatus.ERROR,
                limitationNote = "Falha DNS antes da sondagem UDP: ${error.message}",
            )
        }

        val probeType = when (port) {
            53 -> "DNS Wire Query (RFC 1035)"
            123 -> "SNTP Time Request (RFC 4330)"
            else -> "Datagrama de teste controlado"
        }

        val rtts = mutableListOf<Double>()
        var sent = 0
        var lastError: String? = null

        val socket = runCatching { DatagramSocket().apply { soTimeout = safeTimeout } }.getOrElse { e ->
            return@withContext UdpTestResult(
                host = host,
                resolvedIp = address.hostAddress,
                port = port,
                probeType = probeType,
                sentCount = 0,
                receivedCount = 0,
                lossPct = null,
                avgRttMs = null,
                minRttMs = null,
                maxRttMs = null,
                status = UdpProbeStatus.ERROR,
                limitationNote = "Erro ao abrir DatagramSocket: ${e.message}",
            )
        }

        try {
            val recvBuf = ByteArray(2048)
            repeat(safeAttempts) {
                currentCoroutineContext().ensureActive()
                val payload = when (port) {
                    53 -> buildDnsQueryPacket("example.com")
                    123 -> buildSntpPacket()
                    else -> "RAIOX-UDP-DIAG".toByteArray(Charsets.UTF_8)
                }
                val startNs = System.nanoTime()
                try {
                    socket.send(DatagramPacket(payload, payload.size, address, port))
                    sent++
                    val response = DatagramPacket(recvBuf, recvBuf.size)
                    socket.receive(response)
                    val rttMs = (System.nanoTime() - startNs) / 1_000_000.0
                    rtts.add(rttMs)
                } catch (_: SocketTimeoutException) {
                    // Timeout is inconclusive in UDP
                } catch (e: Exception) {
                    lastError = e.message ?: e::class.java.simpleName
                }
            }
        } finally {
            runCatching { socket.close() }
        }

        val tcpCompareMs = if (compareTcp) {
            val tcpRes = tcpEngine.probe(host, if (port == 123) 443 else port, safeTimeout)
            tcpRes.connectTimeMs
        } else {
            null
        }

        val received = rtts.size
        val lossPct = if (sent > 0) ((sent - received).toDouble() / sent.toDouble()) * 100.0 else null
        val status = when {
            received > 0 -> UdpProbeStatus.RESPONSE_RECEIVED
            lastError != null -> UdpProbeStatus.ERROR
            else -> UdpProbeStatus.TIMEOUT_INCONCLUSIVE
        }

        val limitation = when (status) {
            UdpProbeStatus.RESPONSE_RECEIVED ->
                "Resposta recebida via $probeType. Confirma conectividade bidireccional apenas para este protocolo/endpoint."
            UdpProbeStatus.TIMEOUT_INCONCLUSIVE ->
                "Sem resposta UDP ($sent enviados). Em UDP, ausência de resposta é INCONCLUSIVA: o serviço pode ignorar pacotes não autenticados, a rede pode filtrar UDP ou não suportar echo."
            UdpProbeStatus.ERROR ->
                "Erro de rede/socket: ${lastError ?: "desconhecido"}. Redes móveis ou firewalls podem restringir UDP."
        }

        UdpTestResult(
            host = host,
            resolvedIp = address.hostAddress,
            port = port,
            probeType = probeType,
            sentCount = sent,
            receivedCount = received,
            lossPct = lossPct,
            avgRttMs = if (rtts.isNotEmpty()) rtts.average() else null,
            minRttMs = rtts.minOrNull(),
            maxRttMs = rtts.maxOrNull(),
            status = status,
            tcpComparisonMs = tcpCompareMs,
            limitationNote = limitation,
        )
    }

    fun buildDnsQueryPacket(domain: String, qType: Int = 1): ByteArray {
        val out = ByteArrayOutputStream()
        val txId = Random.nextInt(1, 65535)
        out.write((txId shr 8) and 0xFF)
        out.write(txId and 0xFF)
        // Flags: RD (recursion desired) = 0x0100
        out.write(byteArrayOf(0x01, 0x00))
        // QDCOUNT = 1, ANCOUNT = 0, NSCOUNT = 0, ARCOUNT = 0
        out.write(byteArrayOf(0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        domain.trim().trimEnd('.').split(".").filter { it.isNotEmpty() }.forEach { label ->
            val bytes = label.toByteArray(Charsets.US_ASCII)
            out.write(bytes.size and 0x3F)
            out.write(bytes)
        }
        out.write(0x00) // End of QNAME
        out.write((qType shr 8) and 0xFF)
        out.write(qType and 0xFF)
        out.write(byteArrayOf(0x00, 0x01)) // QCLASS = IN
        return out.toByteArray()
    }

    private fun buildSntpPacket(): ByteArray {
        val buffer = ByteArray(48)
        // LI = 0, VN = 3, Mode = 3 (Client) -> 0b00_011_011 = 0x1B
        buffer[0] = 0x1B
        val bb = ByteBuffer.wrap(buffer)
        val seconds = (System.currentTimeMillis() / 1000L) + 2208988800L
        bb.putInt(40, seconds.toInt())
        return buffer
    }
}

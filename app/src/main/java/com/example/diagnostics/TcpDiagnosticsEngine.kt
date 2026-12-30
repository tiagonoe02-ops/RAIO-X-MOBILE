package com.example.diagnostics

import com.example.data.catalog.PortCatalog
import com.example.data.security.TargetValidator
import com.example.domain.model.TcpProbeStatus
import com.example.domain.model.TcpTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Defensive single-target TCP Connect diagnostics engine.
 * Classifies DNS errors, Connection Refused (RST), Timeouts, and Inconclusive states accurately.
 */
class TcpDiagnosticsEngine {

    suspend fun probe(
        rawHost: String,
        port: Int,
        timeoutMs: Int = 3000,
    ): TcpTestResult = withContext(Dispatchers.IO) {
        val safeTimeout = timeoutMs.coerceIn(500, 10000)
        val serviceHint = PortCatalog.hintForPort(port, "TCP")

        val validation = TargetValidator.validateHost(rawHost)
        if (!validation.isValid || !TargetValidator.validatePort(port)) {
            return@withContext TcpTestResult(
                host = rawHost.trim(),
                port = port,
                serviceHint = serviceHint,
                status = TcpProbeStatus.INCONCLUSIVE,
                timeoutMs = safeTimeout,
                errorDetail = validation.errorMessage ?: "Porta inválida (use 1–65535).",
            )
        }

        val host = validation.normalizedHost
        val dnsStart = System.nanoTime()
        val resolvedAddress: InetAddress = try {
            InetAddress.getByName(host)
        } catch (e: UnknownHostException) {
            return@withContext TcpTestResult(
                host = host,
                port = port,
                serviceHint = serviceHint,
                status = TcpProbeStatus.DNS_ERROR,
                dnsTimeMs = (System.nanoTime() - dnsStart) / 1_000_000L,
                timeoutMs = safeTimeout,
                errorDetail = "Host não resolvido: ${e.message ?: "UnknownHostException"}",
            )
        } catch (e: Exception) {
            return@withContext TcpTestResult(
                host = host,
                port = port,
                serviceHint = serviceHint,
                status = TcpProbeStatus.INCONCLUSIVE,
                dnsTimeMs = (System.nanoTime() - dnsStart) / 1_000_000L,
                timeoutMs = safeTimeout,
                errorDetail = e.message ?: e::class.java.simpleName,
            )
        }
        val dnsTimeMs = (System.nanoTime() - dnsStart) / 1_000_000L

        val connectStart = System.nanoTime()
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(resolvedAddress, port), safeTimeout)
            val connectTimeMs = (System.nanoTime() - connectStart) / 1_000_000L
            TcpTestResult(
                host = host,
                resolvedIp = resolvedAddress.hostAddress,
                port = port,
                serviceHint = serviceHint,
                status = TcpProbeStatus.ACCESSIBLE,
                connectTimeMs = connectTimeMs,
                dnsTimeMs = dnsTimeMs,
                timeoutMs = safeTimeout,
            )
        } catch (e: SocketTimeoutException) {
            TcpTestResult(
                host = host,
                resolvedIp = resolvedAddress.hostAddress,
                port = port,
                serviceHint = serviceHint,
                status = TcpProbeStatus.TIMEOUT,
                dnsTimeMs = dnsTimeMs,
                timeoutMs = safeTimeout,
                errorDetail = "Tempo limite atingido (${safeTimeout} ms). O pacote pode ter sido filtrado ou perdido.",
            )
        } catch (e: ConnectException) {
            val msg = e.message.orEmpty()
            val isRefused = msg.contains("refused", ignoreCase = true) || msg.contains("ECONNREFUSED", ignoreCase = true)
            TcpTestResult(
                host = host,
                resolvedIp = resolvedAddress.hostAddress,
                port = port,
                serviceHint = serviceHint,
                status = if (isRefused) TcpProbeStatus.REFUSED else TcpProbeStatus.INCONCLUSIVE,
                dnsTimeMs = dnsTimeMs,
                timeoutMs = safeTimeout,
                errorDetail = if (isRefused) {
                    "Ligação recusada (TCP RST recebido)."
                } else {
                    "Erro de ligação: $msg"
                },
            )
        } catch (e: Exception) {
            TcpTestResult(
                host = host,
                resolvedIp = resolvedAddress.hostAddress,
                port = port,
                serviceHint = serviceHint,
                status = TcpProbeStatus.INCONCLUSIVE,
                dnsTimeMs = dnsTimeMs,
                timeoutMs = safeTimeout,
                errorDetail = "${e::class.java.simpleName}: ${e.message.orEmpty()}",
            )
        } finally {
            runCatching { socket.close() }
        }
    }
}

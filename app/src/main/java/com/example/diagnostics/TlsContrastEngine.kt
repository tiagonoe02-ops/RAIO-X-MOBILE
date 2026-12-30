package com.example.diagnostics

import com.example.data.security.TargetValidator
import com.example.domain.model.TlsAnalysisResult
import com.example.domain.model.TlsCertificateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Defensive TLS & X.509 certificate inspector (CONTRASTE TLS).
 * STRICTLY uses Android's default certificate verification — never disables validation!
 */
class TlsContrastEngine(
    private val httpClient: OkHttpClient,
) {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    suspend fun analyze(
        rawHost: String,
        port: Int = 443,
        timeoutMs: Int = 4500,
    ): TlsAnalysisResult = withContext(Dispatchers.IO) {
        val validation = TargetValidator.validateHost(rawHost)
        if (!validation.isValid || !TargetValidator.validatePort(port)) {
            return@withContext TlsAnalysisResult(
                host = rawHost,
                port = port,
                protocolNegotiated = null,
                tls12Supported = false,
                tls13Supported = false,
                cipherSuite = null,
                alpnProtocol = null,
                httpsCompatible = false,
                chainTrusted = false,
                certificates = emptyList(),
                handshakeTimeMs = 0L,
                trustIndicator = "Alvo inválido",
                warnings = listOf(validation.errorMessage ?: "Porta inválida."),
            )
        }

        val host = validation.normalizedHost
        val warnings = mutableListOf<String>()
        val startNs = System.nanoTime()

        val tls13Supported = probeSingleProtocol(host, port, "TLSv1.3", timeoutMs)
        val tls12Supported = probeSingleProtocol(host, port, "TLSv1.2", timeoutMs)

        var negotiatedProto: String? = null
        var cipherSuite: String? = null
        var chainTrusted = false
        var certInfos: List<TlsCertificateInfo> = emptyList()
        var errorDetail: String? = null

        try {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val rawSocket = factory.createSocket() as SSLSocket
            rawSocket.use { socket ->
                val params = socket.sslParameters
                params.serverNames = listOf(SNIHostName(host))
                params.endpointIdentificationAlgorithm = "HTTPS"
                socket.sslParameters = params
                socket.soTimeout = timeoutMs.coerceIn(1000, 10000)
                socket.connect(InetSocketAddress(host, port), timeoutMs.coerceIn(1000, 10000))
                socket.startHandshake()

                negotiatedProto = socket.session.protocol
                cipherSuite = socket.session.cipherSuite
                chainTrusted = true

                val nowMs = System.currentTimeMillis()
                certInfos = socket.session.peerCertificates
                    .filterIsInstance<X509Certificate>()
                    .map { cert ->
                        val sans = runCatching {
                            cert.subjectAlternativeNames?.mapNotNull { entry ->
                                val type = entry.firstOrNull() as? Int
                                val value = entry.getOrNull(1)?.toString()
                                if (type == 2 || type == 7) value else null
                            } ?: emptyList()
                        }.getOrDefault(emptyList())

                        val daysLeft = TimeUnit.MILLISECONDS.toDays(cert.notAfter.time - nowMs)
                        val isExpired = cert.notAfter.time < nowMs || cert.notBefore.time > nowMs
                        val isSelfSigned = cert.subjectX500Principal == cert.issuerX500Principal
                        if (isExpired) warnings += "Certificado expirado ou ainda não válido: ${cert.subjectX500Principal.name}"
                        if (daysLeft in 0..21) warnings += "Certificado expira em menos de 21 dias ($daysLeft d)."
                        if (isSelfSigned) warnings += "Certificado auto-assinado detectado."

                        TlsCertificateInfo(
                            subject = cert.subjectX500Principal.name,
                            issuer = cert.issuerX500Principal.name,
                            sans = sans.take(12),
                            validFrom = dateFormat.format(cert.notBefore),
                            validUntil = dateFormat.format(cert.notAfter),
                            daysUntilExpiry = daysLeft,
                            serialHex = cert.serialNumber.toString(16).uppercase(Locale.US),
                            signatureAlgorithm = cert.sigAlgName,
                            isExpired = isExpired,
                            isSelfSigned = isSelfSigned,
                        )
                    }
            }
        } catch (e: Exception) {
            chainTrusted = false
            errorDetail = "${e::class.java.simpleName}: ${e.message.orEmpty()}"
            warnings += "Handshake TLS falhou sob validação estrita. Não assuma MITM sem verificar relógio do dispositivo, DNS e cadeia CA."
        }

        val alpnAndHttps = if (port == 443) {
            runCatching {
                val req = Request.Builder().url("https://$host/").head().build()
                httpClient.newCall(req).execute().use { resp ->
                    true to resp.protocol.toString()
                }
            }.getOrDefault(false to null)
        } else {
            false to null
        }

        val handshakeTimeMs = (System.nanoTime() - startNs) / 1_000_000L
        if (negotiatedProto == "TLSv1.2" && !tls13Supported) {
            warnings += "Servidor/dispositivo negociou TLS 1.2 (TLS 1.3 não disponível neste handshake)."
        }

        val trustIndicator = when {
            !chainTrusted -> "Não validado / Falha TLS"
            certInfos.any { it.isExpired } -> "Atenção: Certificado expirado"
            negotiatedProto == "TLSv1.3" && warnings.isEmpty() -> "Confiança forte (TLS 1.3 + cadeia válida)"
            chainTrusted && warnings.isEmpty() -> "Confiança válida ($negotiatedProto)"
            else -> "Válido com avisos"
        }

        TlsAnalysisResult(
            host = host,
            port = port,
            protocolNegotiated = negotiatedProto,
            tls12Supported = tls12Supported,
            tls13Supported = tls13Supported,
            cipherSuite = cipherSuite,
            alpnProtocol = alpnAndHttps.second,
            httpsCompatible = alpnAndHttps.first || (chainTrusted && port == 443),
            chainTrusted = chainTrusted,
            certificates = certInfos,
            handshakeTimeMs = handshakeTimeMs,
            trustIndicator = trustIndicator,
            warnings = warnings,
            errorDetail = errorDetail,
        )
    }

    private fun probeSingleProtocol(host: String, port: Int, protocol: String, timeoutMs: Int): Boolean {
        return runCatching {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val socket = factory.createSocket() as SSLSocket
            socket.use { s ->
                if (!s.supportedProtocols.contains(protocol)) return false
                s.enabledProtocols = arrayOf(protocol)
                val params = s.sslParameters
                params.serverNames = listOf(SNIHostName(host))
                params.endpointIdentificationAlgorithm = "HTTPS"
                s.sslParameters = params
                s.soTimeout = timeoutMs.coerceIn(1000, 5000)
                s.connect(InetSocketAddress(host, port), timeoutMs.coerceIn(1000, 5000))
                s.startHandshake()
                s.session.protocol == protocol
            }
        }.getOrDefault(false)
    }
}

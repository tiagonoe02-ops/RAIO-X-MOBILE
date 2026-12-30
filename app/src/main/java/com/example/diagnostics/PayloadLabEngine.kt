package com.example.diagnostics

import com.example.data.security.TargetValidator
import com.example.domain.model.PayloadLabResult
import com.example.domain.model.PayloadPattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.GZIPOutputStream
import kotlin.math.min

/**
 * Controlled transport & payload integrity laboratory (FEIXE.PAYLOAD).
 * Enforces conservative size limits, SHA-256 verification, hex dump preview,
 * compression ratio measurement, and honest echo-support detection.
 */
class PayloadLabEngine(
    private val httpClient: OkHttpClient,
) {
    private val secureRandom = SecureRandom()

    fun generatePayload(pattern: PayloadPattern, sizeBytes: Int): ByteArray {
        val safeSize = sizeBytes.coerceIn(16, 262_144)
        return when (pattern) {
            PayloadPattern.ZERO_BYTES -> ByteArray(safeSize) { 0x00 }
            PayloadPattern.FF_BYTES -> ByteArray(safeSize) { 0xFF.toByte() }
            PayloadPattern.UTF8_TEXT -> {
                val sample = "RAIO-X Diagnóstico de Integridade • Análise de transporte móvel em português. "
                val bytes = sample.toByteArray(Charsets.UTF_8)
                ByteArray(safeSize) { i -> bytes[i % bytes.size] }
            }
            PayloadPattern.JSON_DATA -> {
                val sb = StringBuilder("{\"app\":\"RAIO-X\",\"mode\":\"integrity\",\"seq\":[")
                var i = 0
                while (sb.length < safeSize - 10) {
                    if (i > 0) sb.append(',')
                    sb.append(i)
                    i++
                }
                sb.append("]}")
                val raw = sb.toString().toByteArray(Charsets.UTF_8)
                raw.copyOf(safeSize)
            }
            PayloadPattern.COMPRESSED_GZIP -> {
                val base = ByteArray(safeSize) { idx -> ('A'.code + (idx % 26)).toByte() }
                val compressed = gzipCompress(base)
                compressed
            }
            PayloadPattern.RANDOM_BINARY -> ByteArray(safeSize).also { secureRandom.nextBytes(it) }
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun gzipCompress(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    fun formatHexDump(bytes: ByteArray, maxBytes: Int = 128): String {
        val slice = bytes.copyOf(min(bytes.size, maxBytes))
        val sb = StringBuilder()
        var offset = 0
        while (offset < slice.size) {
            val lineEnd = min(offset + 16, slice.size)
            sb.append("%04X  ".format(offset))
            for (i in offset until offset + 16) {
                if (i < lineEnd) {
                    sb.append("%02X ".format(slice[i]))
                } else {
                    sb.append("   ")
                }
            }
            sb.append(" ")
            for (i in offset until lineEnd) {
                val c = slice[i].toInt() and 0xFF
                sb.append(if (c in 32..126) c.toChar() else '.')
            }
            if (lineEnd < slice.size) sb.append('\n')
            offset += 16
        }
        if (bytes.size > maxBytes) {
            sb.append("\n... (${bytes.size - maxBytes} bytes adicionais omitidos)")
        }
        return sb.toString()
    }

    suspend fun runLabTest(
        endpointUrl: String,
        pattern: PayloadPattern,
        requestedSizeBytes: Int,
        maxLimitKb: Int = 64,
        compareSmallVsLarge: Boolean = true,
    ): PayloadLabResult = withContext(Dispatchers.IO) {
        val safeMaxBytes = (maxLimitKb.coerceIn(1, 256)) * 1024
        val clampedSize = requestedSizeBytes.coerceIn(64, safeMaxBytes)
        val payload = generatePayload(pattern, clampedSize)
        val compressed = gzipCompress(payload)
        val ratio = if (payload.isNotEmpty()) compressed.size.toDouble() / payload.size.toDouble() else 1.0
        val shaSent = sha256Hex(payload)
        val hexPreview = formatHexDump(payload, 128)

        val validation = TargetValidator.validateHttpsUrl(endpointUrl)
        if (!validation.isValid) {
            return@withContext PayloadLabResult(
                endpoint = endpointUrl,
                protocol = "HTTPS/TCP",
                pattern = pattern,
                payloadSizeBytes = payload.size,
                compressedSizeBytes = compressed.size,
                compressionRatio = ratio,
                sha256Sent = shaSent,
                sha256Received = null,
                integrityVerified = null,
                contentModified = null,
                transmitTimeMs = 0L,
                hexPreview = hexPreview,
                smallVsLargeNote = "URL inválida — teste local concluído.",
                serverEchoSupported = false,
                limitationNote = validation.errorMessage ?: "Endpoint HTTPS inválido.",
            )
        }

        val url = validation.normalizedHost
        currentCoroutineContext().ensureActive()

        val smallTimeMs = if (compareSmallVsLarge) {
            runCatching {
                val smallBody = generatePayload(pattern, 256)
                val req = Request.Builder()
                    .url(url)
                    .post(smallBody.toRequestBody("application/octet-stream".toMediaType()))
                    .header("X-RaioX-Mode", "integrity-small")
                    .build()
                val s = System.nanoTime()
                httpClient.newCall(req).execute().use { it.body?.bytes() }
                (System.nanoTime() - s) / 1_000_000L
            }.getOrNull()
        } else {
            null
        }

        currentCoroutineContext().ensureActive()
        val request = Request.Builder()
            .url(url)
            .post(payload.toRequestBody("application/octet-stream".toMediaType()))
            .header("X-RaioX-Mode", "integrity-check")
            .header("X-RaioX-SHA256", shaSent)
            .build()

        val startNs = System.nanoTime()
        return@withContext try {
            httpClient.newCall(request).execute().use { response ->
                val bodyBytes = response.body?.bytes() ?: ByteArray(0)
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                val headersMap = response.headers.names()
                    .take(12)
                    .associateWith { name -> TargetValidator.redactSecrets(response.header(name).orEmpty()) }

                val bodyString = runCatching { String(bodyBytes, Charsets.UTF_8) }.getOrDefault("")
                val echoMatches = bodyBytes.contentEquals(payload) ||
                    (bodyString.contains(shaSent, ignoreCase = true) && bodyBytes.isNotEmpty())
                val shaReceived = if (bodyBytes.isNotEmpty()) sha256Hex(bodyBytes) else null

                val smallVsLargeNote = if (smallTimeMs != null) {
                    "Payload pequeno (256 B): ${smallTimeMs} ms vs. principal (${payload.size} B): ${elapsedMs} ms."
                } else {
                    "Comparação pequeno/grande desactivada."
                }

                val limitation = when {
                    echoMatches ->
                        "Eco/integridade confirmado pelo servidor (${response.protocol})."
                    response.isSuccessful ->
                        "O servidor respondeu HTTP ${response.code}, mas não devolveu o payload em eco binário exacto (normal em endpoints públicos como Cloudflare). Para verificação byte-a-byte, utilize um endpoint de echo próprio."
                    else ->
                        "Resposta HTTP ${response.code}: o endpoint pode recusar POST binário."
                }

                PayloadLabResult(
                    endpoint = url,
                    protocol = "HTTPS (${response.protocol.name})",
                    pattern = pattern,
                    payloadSizeBytes = payload.size,
                    compressedSizeBytes = compressed.size,
                    compressionRatio = ratio,
                    sha256Sent = shaSent,
                    sha256Received = shaReceived,
                    integrityVerified = if (echoMatches) true else null,
                    contentModified = if (bodyBytes.contentEquals(payload)) false else null,
                    transmitTimeMs = elapsedMs,
                    httpStatusCode = response.code,
                    httpHeaders = headersMap,
                    hexPreview = hexPreview,
                    smallVsLargeNote = smallVsLargeNote,
                    serverEchoSupported = echoMatches,
                    limitationNote = limitation,
                )
            }
        } catch (e: Exception) {
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            PayloadLabResult(
                endpoint = url,
                protocol = "HTTPS/TCP",
                pattern = pattern,
                payloadSizeBytes = payload.size,
                compressedSizeBytes = compressed.size,
                compressionRatio = ratio,
                sha256Sent = shaSent,
                sha256Received = null,
                integrityVerified = null,
                contentModified = null,
                transmitTimeMs = elapsedMs,
                hexPreview = hexPreview,
                smallVsLargeNote = "Falha durante transmissão.",
                serverEchoSupported = false,
                limitationNote = "Erro ao contactar endpoint: ${e::class.java.simpleName}: ${e.message.orEmpty()}",
            )
        }
    }
}

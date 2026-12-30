package com.example.diagnostics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

data class LatencySummary(
    val avgMs: Double?,
    val jitterMs: Double?,
    val packetLossPct: Double,
    val samplesMs: List<Double>,
)

data class SpeedSummary(
    val downloadMbps: Double?,
    val uploadMbps: Double?,
    val note: String,
)

/**
 * Real latency, jitter, packet loss (via TCP RTT series),
 * user-consented public IP lookup, and conservative throughput test.
 */
class SpeedLatencyEngine(
    private val httpClient: OkHttpClient,
    private val json: Json,
) {
    suspend fun measureLatencyAndJitter(
        host: String = "1.1.1.1",
        port: Int = 443,
        samples: Int = 5,
        timeoutMs: Int = 2500,
    ): LatencySummary = withContext(Dispatchers.IO) {
        val rtts = mutableListOf<Double>()
        var attempts = 0
        repeat(samples.coerceIn(2, 10)) { idx ->
            currentCoroutineContext().ensureActive()
            attempts++
            val socket = Socket()
            val startNs = System.nanoTime()
            val ok = runCatching {
                socket.connect(InetSocketAddress(host, port), timeoutMs.coerceIn(500, 5000))
                true
            }.getOrDefault(false)
            runCatching { socket.close() }
            if (ok) {
                rtts += (System.nanoTime() - startNs) / 1_000_000.0
            }
            if (idx < samples - 1) delay(80)
        }
        val avg = if (rtts.isNotEmpty()) rtts.average() else null
        val jitter = if (rtts.size >= 2) {
            rtts.zipWithNext { a, b -> abs(b - a) }.average()
        } else {
            null
        }
        val loss = if (attempts > 0) ((attempts - rtts.size).toDouble() / attempts.toDouble()) * 100.0 else 100.0
        LatencySummary(avgMs = avg, jitterMs = jitter, packetLossPct = loss, samplesMs = rtts)
    }

    suspend fun fetchPublicIpIfConsented(consentGranted: Boolean): String? = withContext(Dispatchers.IO) {
        if (!consentGranted) return@withContext null
        runCatching {
            val req = Request.Builder().url("https://api.ipify.org?format=json").get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                json.parseToJsonElement(body).jsonObject["ip"]?.jsonPrimitive?.content
            }
        }.getOrNull()
    }

    /**
     * Conservative throughput test using capped transfers (2 MB download / 256 KB upload)
     * so modest devices and metered mobile plans are never flooded.
     */
    suspend fun measureConservativeThroughput(): SpeedSummary = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val downloadMbps = runCatching {
            val req = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=2000000")
                .get()
                .build()
            val startNs = System.nanoTime()
            var totalBytes = 0L
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val input = resp.body?.byteStream() ?: return@use null
                val buf = ByteArray(16 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buf)
                    if (n <= 0) break
                    totalBytes += n
                }
                val sec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                (totalBytes * 8.0) / (sec * 1_000_000.0)
            }
        }.getOrNull()

        currentCoroutineContext().ensureActive()
        val uploadMbps = runCatching {
            val uploadData = ByteArray(262_144) { 0x5A } // 256 KB conservative cap
            val req = Request.Builder()
                .url("https://speed.cloudflare.com/__up")
                .post(uploadData.toRequestBody("application/octet-stream".toMediaType()))
                .build()
            val startNs = System.nanoTime()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val sec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                (uploadData.size * 8.0) / (sec * 1_000_000.0)
            }
        }.getOrNull()

        val note = when {
            downloadMbps != null && uploadMbps != null -> "Medição conservadora (2 MB DL / 256 KB UL) concluída."
            downloadMbps != null -> "Download medido; upload indisponível no endpoint."
            else -> "Não foi possível medir velocidade externa neste momento."
        }
        SpeedSummary(downloadMbps, uploadMbps, note)
    }
}

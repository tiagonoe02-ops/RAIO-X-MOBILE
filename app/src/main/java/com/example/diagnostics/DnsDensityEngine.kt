package com.example.diagnostics

import com.example.data.security.TargetValidator
import com.example.domain.model.DnsComparisonReport
import com.example.domain.model.DnsRecordType
import com.example.domain.model.DnsResolverResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URLEncoder

/**
 * Multi-resolver DNS analysis engine (DENSIDADE DNS).
 * Compares Android system DNS, network-provided DNS server, Cloudflare DoH,
 * Quad9 DoH, and Google DoH without falsely asserting DNS spoofing when answers differ.
 */
class DnsDensityEngine(
    private val httpClient: OkHttpClient,
    private val networkInfoProvider: NetworkInfoProvider,
    private val udpEngine: UdpDiagnosticsEngine,
    private val json: Json,
) {
    private val dohProviders = listOf(
        "Cloudflare DoH" to "https://cloudflare-dns.com/dns-query",
        "Quad9 DoH" to "https://dns.quad9.net:5053/dns-query",
        "Google DoH" to "https://dns.google/resolve",
    )

    suspend fun compare(
        rawDomain: String,
        recordType: DnsRecordType,
        timeoutMs: Int = 3500,
    ): DnsComparisonReport = withContext(Dispatchers.IO) {
        val validation = TargetValidator.validateHost(rawDomain)
        if (!validation.isValid) {
            return@withContext DnsComparisonReport(
                domain = rawDomain,
                recordType = recordType,
                results = emptyList(),
                hasDifferences = false,
                analysisNote = validation.errorMessage ?: "Domínio inválido.",
                hypotheses = emptyList(),
            )
        }

        val domain = validation.normalizedHost
        val queryDomain = when (recordType) {
            DnsRecordType.DMARC -> if (domain.startsWith("_dmarc.")) domain else "_dmarc.$domain"
            else -> domain
        }
        val queryType = when (recordType) {
            DnsRecordType.SPF, DnsRecordType.DMARC -> "TXT"
            else -> recordType.code
        }

        val snapshot = networkInfoProvider.captureSnapshot()
        val networkDns = snapshot.activeDnsServers.firstOrNull()

        val results = coroutineScope {
            val tasks = mutableListOf(
                async { querySystemDns(domain, recordType) },
            )
            if (networkDns != null) {
                tasks += async { queryNetworkDnsUdp(networkDns, queryDomain, recordType, timeoutMs) }
            }
            dohProviders.forEach { (name, baseUrl) ->
                tasks += async { queryDohJson(name, baseUrl, queryDomain, queryType, recordType) }
            }
            tasks.awaitAll()
        }

        val successfulSets = results
            .filter { it.error == null && it.answers.isNotEmpty() }
            .map { it.answers.map { a -> a.trim().lowercase() }.toSet() }
        val hasDiff = successfulSets.distinct().size > 1

        val hypotheses = mutableListOf<String>()
        if (hasDiff) {
            hypotheses += "CDN / Anycast / GeoDNS: resolvedores diferentes podem receber IPs distintos conforme a localização de saída."
            hypotheses += "TTL e cache local: respostas em cache podem divergir momentaneamente de consultas autoritativas recentes."
            hypotheses += "Políticas de filtragem legítimas: Quad9 e redes corporativas/operadoras podem bloquear domínios classificados como risco."
            hypotheses += "Não há evidência suficiente apenas pela diferença de IPs para concluir manipulação DNS maliciosa."
        } else if (successfulSets.isNotEmpty()) {
            hypotheses += "Consistência observada entre os resolvedores que devolveram resposta para ${recordType.code}."
        } else {
            hypotheses += "Nenhum resolvedor devolveu registos ${recordType.code} válidos (o domínio pode não possuir este tipo de registo ou a rede está sem acesso)."
        }

        val note = when {
            hasDiff -> "Foram detectadas diferenças entre resolvedores. Consulte as hipóteses técnicas abaixo."
            successfulSets.isNotEmpty() -> "Respostas consistentes entre resolvedores activos."
            else -> "Sem registos retornados para $queryDomain ($queryType)."
        }

        DnsComparisonReport(
            domain = domain,
            recordType = recordType,
            results = results,
            hasDifferences = hasDiff,
            analysisNote = note,
            hypotheses = hypotheses,
        )
    }

    private fun querySystemDns(domain: String, recordType: DnsRecordType): DnsResolverResult {
        if (recordType != DnsRecordType.A && recordType != DnsRecordType.AAAA) {
            return DnsResolverResult(
                resolverName = "DNS Sistema Android",
                resolverEndpoint = "InetAddress.getAllByName",
                domain = domain,
                recordType = recordType,
                answers = emptyList(),
                latencyMs = 0L,
                statusCode = "N/A",
                error = "API padrão Android suporta apenas A/AAAA sem consulta wire/DoH.",
            )
        }
        val start = System.nanoTime()
        return try {
            val all = InetAddress.getAllByName(domain)
            val elapsed = (System.nanoTime() - start) / 1_000_000L
            val filtered = when (recordType) {
                DnsRecordType.A -> all.filter { it.address.size == 4 }
                DnsRecordType.AAAA -> all.filter { it.address.size == 16 }
                else -> emptyList()
            }.mapNotNull { it.hostAddress }.sorted()
            DnsResolverResult(
                resolverName = "DNS Sistema Android",
                resolverEndpoint = "Sistema / Cache OS",
                domain = domain,
                recordType = recordType,
                answers = filtered,
                latencyMs = elapsed,
                statusCode = if (filtered.isNotEmpty()) "NOERROR" else "EMPTY",
                cacheObserved = elapsed <= 3L && filtered.isNotEmpty(),
            )
        } catch (e: Exception) {
            DnsResolverResult(
                resolverName = "DNS Sistema Android",
                resolverEndpoint = "Sistema / Cache OS",
                domain = domain,
                recordType = recordType,
                answers = emptyList(),
                latencyMs = (System.nanoTime() - start) / 1_000_000L,
                statusCode = "ERROR",
                error = e.message ?: e::class.java.simpleName,
            )
        }
    }

    private fun queryNetworkDnsUdp(
        dnsIp: String,
        domain: String,
        recordType: DnsRecordType,
        timeoutMs: Int,
    ): DnsResolverResult {
        val qType = when (recordType) {
            DnsRecordType.A -> 1
            DnsRecordType.NS -> 2
            DnsRecordType.CNAME -> 5
            DnsRecordType.SOA -> 6
            DnsRecordType.MX -> 15
            DnsRecordType.TXT, DnsRecordType.SPF, DnsRecordType.DMARC -> 16
            DnsRecordType.AAAA -> 28
            DnsRecordType.SRV -> 33
            DnsRecordType.CAA -> 257
        }
        val start = System.nanoTime()
        val socket = runCatching { DatagramSocket().apply { soTimeout = timeoutMs.coerceIn(1000, 4000) } }.getOrElse {
            return DnsResolverResult(
                resolverName = "DNS da Rede",
                resolverEndpoint = dnsIp,
                domain = domain,
                recordType = recordType,
                answers = emptyList(),
                latencyMs = 0L,
                statusCode = "SOCKET_ERR",
                error = it.message,
            )
        }
        return try {
            val packet = udpEngine.buildDnsQueryPacket(domain, qType)
            val target = InetAddress.getByName(dnsIp)
            socket.send(DatagramPacket(packet, packet.size, target, 53))
            val recvBuf = ByteArray(1500)
            val resp = DatagramPacket(recvBuf, recvBuf.size)
            socket.receive(resp)
            val elapsed = (System.nanoTime() - start) / 1_000_000L
            val parsed = parseSimpleDnsWireAnswers(recvBuf, resp.length, qType)
            DnsResolverResult(
                resolverName = "DNS da Rede",
                resolverEndpoint = "$dnsIp:53",
                domain = domain,
                recordType = recordType,
                answers = parsed,
                latencyMs = elapsed,
                statusCode = if (parsed.isNotEmpty()) "NOERROR" else "SEM_REGISTO",
            )
        } catch (e: Exception) {
            DnsResolverResult(
                resolverName = "DNS da Rede",
                resolverEndpoint = "$dnsIp:53",
                domain = domain,
                recordType = recordType,
                answers = emptyList(),
                latencyMs = (System.nanoTime() - start) / 1_000_000L,
                statusCode = "TIMEOUT/ERR",
                error = e.message ?: e::class.java.simpleName,
            )
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun queryDohJson(
        name: String,
        baseUrl: String,
        domain: String,
        queryType: String,
        recordType: DnsRecordType,
    ): DnsResolverResult {
        val encodedName = URLEncoder.encode(domain, "UTF-8")
        val url = "$baseUrl?name=$encodedName&type=$queryType"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/dns-json")
            .get()
            .build()
        val start = System.nanoTime()
        return try {
            httpClient.newCall(request).execute().use { response ->
                val elapsed = (System.nanoTime() - start) / 1_000_000L
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return DnsResolverResult(
                        resolverName = name,
                        resolverEndpoint = baseUrl,
                        domain = domain,
                        recordType = recordType,
                        answers = emptyList(),
                        latencyMs = elapsed,
                        statusCode = "HTTP ${response.code}",
                        error = "Resposta DoH não bem-sucedida.",
                    )
                }
                val root = json.parseToJsonElement(body).jsonObject
                val statusInt = root["Status"]?.jsonPrimitive?.intOrNull ?: -1
                val statusLabel = when (statusInt) {
                    0 -> "NOERROR"
                    2 -> "SERVFAIL"
                    3 -> "NXDOMAIN"
                    5 -> "REFUSED"
                    else -> "CODE $statusInt"
                }
                val answerArr = root["Answer"]?.jsonArray
                var minTtl: Int? = null
                val answers = answerArr?.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val data = obj["data"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val ttl = obj["TTL"]?.jsonPrimitive?.intOrNull
                    if (ttl != null && (minTtl == null || ttl < minTtl!!)) minTtl = ttl
                    data
                }?.filter { data ->
                    if (recordType == DnsRecordType.SPF) {
                        data.contains("v=spf1", ignoreCase = true)
                    } else if (recordType == DnsRecordType.DMARC) {
                        data.contains("v=DMARC1", ignoreCase = true)
                    } else {
                        true
                    }
                } ?: emptyList()

                DnsResolverResult(
                    resolverName = name,
                    resolverEndpoint = baseUrl,
                    domain = domain,
                    recordType = recordType,
                    answers = answers.sorted(),
                    latencyMs = elapsed,
                    ttlSeconds = minTtl,
                    statusCode = statusLabel,
                )
            }
        } catch (e: Exception) {
            DnsResolverResult(
                resolverName = name,
                resolverEndpoint = baseUrl,
                domain = domain,
                recordType = recordType,
                answers = emptyList(),
                latencyMs = (System.nanoTime() - start) / 1_000_000L,
                statusCode = "ERROR",
                error = e.message ?: e::class.java.simpleName,
            )
        }
    }

    private fun parseSimpleDnsWireAnswers(data: ByteArray, length: Int, requestedType: Int): List<String> {
        if (length < 12) return emptyList()
        val qdCount = ((data[4].toInt() and 0xFF) shl 8) or (data[5].toInt() and 0xFF)
        val anCount = ((data[6].toInt() and 0xFF) shl 8) or (data[7].toInt() and 0xFF)
        var pos = 12
        // Skip questions
        repeat(qdCount) {
            while (pos < length) {
                val len = data[pos].toInt() and 0xFF
                if (len == 0) {
                    pos++
                    break
                }
                if ((len and 0xC0) == 0xC0) {
                    pos += 2
                    break
                }
                pos += len + 1
            }
            pos += 4 // QTYPE + QCLASS
        }
        val answers = mutableListOf<String>()
        repeat(anCount) {
            if (pos >= length) return@repeat
            // Skip NAME
            val first = data[pos].toInt() and 0xFF
            pos += if ((first and 0xC0) == 0xC0) 2 else {
                var p = pos
                while (p < length && data[p].toInt() != 0) p += (data[p].toInt() and 0xFF) + 1
                (p - pos) + 1
            }
            if (pos + 10 > length) return@repeat
            val rType = ((data[pos].toInt() and 0xFF) shl 8) or (data[pos + 1].toInt() and 0xFF)
            val rdLen = ((data[pos + 8].toInt() and 0xFF) shl 8) or (data[pos + 9].toInt() and 0xFF)
            pos += 10
            if (pos + rdLen > length) return@repeat
            if (rType == 1 && rdLen == 4 && requestedType == 1) {
                answers += (0..3).joinToString(".") { (data[pos + it].toInt() and 0xFF).toString() }
            } else if (rType == 28 && rdLen == 16 && requestedType == 28) {
                val ipBytes = data.copyOfRange(pos, pos + 16)
                runCatching { InetAddress.getByAddress(ipBytes).hostAddress }.getOrNull()?.let { answers += it }
            } else if (rType == 16 && rdLen > 1 && requestedType == 16) {
                val strLen = data[pos].toInt() and 0xFF
                if (strLen <= rdLen - 1) {
                    answers += String(data, pos + 1, strLen, Charsets.UTF_8)
                }
            }
            pos += rdLen
        }
        return answers.sorted()
    }
}

package com.example.reports

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.domain.model.RadiografiaReport
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    PDF("pdf", "application/pdf", "PDF"),
    JSON("json", "application/json", "JSON"),
    CSV("csv", "text/csv", "CSV"),
}

/**
 * Exports genuine Radiografia reports to PDF, JSON, and CSV inside the app's cache dir
 * and shares them securely through Android FileProvider (zero broad storage permissions).
 */
class ReportExporter(
    private val context: Context,
    private val json: Json,
) {
    private val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
    private val displayStamp = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())

    fun exportAndShare(report: RadiografiaReport, format: ExportFormat): Result<Intent> {
        return runCatching {
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val filename = "raiox_report_${fileStamp.format(Date(report.createdAtMs))}.${format.extension}"
            val outFile = File(reportsDir, filename)

            when (format) {
                ExportFormat.JSON -> outFile.writeText(buildJson(report), Charsets.UTF_8)
                ExportFormat.CSV -> outFile.writeText(buildCsv(report), Charsets.UTF_8)
                ExportFormat.PDF -> writePdf(report, outFile)
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile,
            )

            Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Relatório RAIO-X (${report.totalScore}/100)")
                putExtra(Intent.EXTRA_TEXT, report.summary)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun buildJson(report: RadiografiaReport): String =
        json.encodeToString(RadiografiaReport.serializer(), report)

    fun buildCsv(report: RadiografiaReport): String = buildString {
        appendLine("campo,valor")
        appendLine("data,\"${displayStamp.format(Date(report.createdAtMs))}\"")
        appendLine("modo,\"${if (report.isDemo) "DEMO_SIMULADO" else "REAL"}\"")
        appendLine("pontuacao_total,${report.totalScore}")
        appendLine("transporte,\"${report.snapshot.transportType.label}\"")
        appendLine("internet_validada,${report.snapshot.isValidated}")
        appendLine("vpn_activa,${report.snapshot.isVpnActive}")
        appendLine("dns_activos,\"${report.snapshot.activeDnsServers.joinToString("; ")}\"")
        appendLine("latencia_ms,${report.snapshot.latencyMs ?: ""}")
        appendLine("jitter_ms,${report.snapshot.jitterMs ?: ""}")
        appendLine("perda_pct,${report.snapshot.packetLossPct ?: ""}")
        appendLine("download_mbps,${report.snapshot.downloadMbps ?: ""}")
        appendLine("upload_mbps,${report.snapshot.uploadMbps ?: ""}")
        appendLine("mtu_sistema,${report.mtuResult?.systemReportedMtu ?: ""}")
        report.criteria.forEach { c ->
            appendLine("criterio_${c.name.replace(",", " ")},${c.score}/${c.maxScore}")
        }
        report.tcpResults.forEach { t ->
            appendLine("tcp_${t.host}:${t.port},\"${t.status.label} (${t.connectTimeMs ?: "-"} ms)\"")
        }
        report.udpResults.forEach { u ->
            appendLine("udp_${u.host}:${u.port},\"${u.status.label} (${u.receivedCount}/${u.sentCount})\"")
        }
    }

    private fun writePdf(report: RadiografiaReport, file: File) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawColor(Color.parseColor("#05080A"))

        val titlePaint = Paint().apply {
            color = Color.parseColor("#00FF9C")
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#00E5FF")
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#D6FFE9")
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#78909C")
            textSize = 9f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            isAntiAlias = true
        }

        var y = 48f
        val left = 36f
        canvas.drawText("RAIO-X // RELATÓRIO DE RADIOGRAFIA", left, y, titlePaint)
        y += 18f
        val tag = if (report.isDemo) "MODO DEMO — DADOS SIMULADOS" else "MEDIÇÃO REAL DO DISPOSITIVO"
        canvas.drawText("$tag | ${displayStamp.format(Date(report.createdAtMs))}", left, y, mutedPaint)
        y += 28f

        canvas.drawText("PONTUAÇÃO EXPLICÁVEL: ${report.totalScore} / 100", left, y, headingPaint)
        y += 16f
        canvas.drawText(report.summary.take(86), left, y, bodyPaint)
        y += 22f

        canvas.drawText("ESTADO DA LIGAÇÃO", left, y, headingPaint)
        y += 14f
        canvas.drawText("Transporte: ${report.snapshot.transportType.label} | Internet: ${report.snapshot.hasInternetCapability} | VPN: ${report.snapshot.isVpnActive}", left, y, bodyPaint)
        y += 13f
        canvas.drawText("IP Local: ${report.snapshot.localIpv4 ?: "N/D"} | Operadora: ${report.snapshot.carrierName ?: "N/D"}", left, y, bodyPaint)
        y += 13f
        canvas.drawText("DNS: ${report.snapshot.activeDnsServers.joinToString(", ").ifBlank { "N/D" }} | MTU: ${report.mtuResult?.systemReportedMtu ?: "N/D"}", left, y, bodyPaint)
        y += 13f
        canvas.drawText(
            "Latência: ${report.snapshot.latencyMs?.let { "%.1f ms".format(Locale.US, it) } ?: "N/D"} | Jitter: ${report.snapshot.jitterMs?.let { "%.1f ms".format(Locale.US, it) } ?: "N/D"} | Perda: ${report.snapshot.packetLossPct?.let { "%.0f%%".format(Locale.US, it) } ?: "N/D"}",
            left,
            y,
            bodyPaint,
        )
        y += 22f

        canvas.drawText("CRITÉRIOS DA PONTUAÇÃO", left, y, headingPaint)
        y += 14f
        report.criteria.forEach { c ->
            canvas.drawText("- ${c.name}: ${c.score}/${c.maxScore} (${c.explanation.take(54)})", left, y, bodyPaint)
            y += 13f
        }
        y += 12f

        canvas.drawText("TESTES TCP & UDP", left, y, headingPaint)
        y += 14f
        report.tcpResults.take(6).forEach { t ->
            canvas.drawText("[TCP] ${t.host}:${t.port} -> ${t.status.label} (${t.connectTimeMs ?: "-"} ms)", left, y, bodyPaint)
            y += 13f
        }
        report.udpResults.take(4).forEach { u ->
            canvas.drawText("[UDP] ${u.host}:${u.port} -> ${u.status.label} (${u.receivedCount}/${u.sentCount})", left, y, bodyPaint)
            y += 13f
        }
        y += 12f

        report.tlsResult?.let { tls ->
            canvas.drawText("CONTRASTE TLS", left, y, headingPaint)
            y += 14f
            canvas.drawText("${tls.host}:${tls.port} | ${tls.protocolNegotiated ?: "N/D"} | ALPN: ${tls.alpnProtocol ?: "N/D"} | ${tls.trustIndicator}", left, y, bodyPaint)
            y += 20f
        }

        if (report.anomalies.isNotEmpty()) {
            canvas.drawText("ANOMALIAS OBSERVADAS", left, y, headingPaint)
            y += 14f
            report.anomalies.take(5).forEach { a ->
                canvas.drawText("! ${a.take(86)}", left, y, bodyPaint)
                y += 13f
            }
            y += 10f
        }

        canvas.drawText("RECOMENDAÇÕES DEFENSIVAS", left, y, headingPaint)
        y += 14f
        report.recommendations.take(6).forEach { r ->
            canvas.drawText("* ${r.take(86)}", left, y, bodyPaint)
            y += 13f
        }

        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
    }
}

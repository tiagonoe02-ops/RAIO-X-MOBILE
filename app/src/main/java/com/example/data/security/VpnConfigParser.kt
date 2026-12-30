package com.example.data.security

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.model.ParsedVpnConfig
import com.example.domain.model.VpnProtocolType
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Parser for legitimate WireGuard (.conf) and OpenVPN (.ovpn) configuration files,
 * plus controlled QR code rendering via ZXing.
 */
object VpnConfigParser {

    fun parse(content: String, fallbackName: String): Result<ParsedVpnConfig> {
        val trimmed = content.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("O ficheiro de configuração está vazio."))
        }
        val isWireGuard = trimmed.contains("[Interface]", ignoreCase = true) ||
            trimmed.contains("[Peer]", ignoreCase = true)
        val isOpenVpn = trimmed.contains("remote ", ignoreCase = true) ||
            trimmed.contains("client", ignoreCase = true) ||
            trimmed.contains("proto ", ignoreCase = true)

        return when {
            isWireGuard -> parseWireGuard(trimmed, fallbackName)
            isOpenVpn -> parseOpenVpn(trimmed, fallbackName)
            else -> Result.failure(
                IllegalArgumentException("Formato não reconhecido. Importe um perfil .conf (WireGuard) ou .ovpn (OpenVPN).")
            )
        }
    }

    private fun parseWireGuard(content: String, fallbackName: String): Result<ParsedVpnConfig> {
        var address = ""
        var dns = ""
        var allowedIps = ""
        var publicKey = ""
        var endpointHost = ""
        var endpointPort = 51820
        val warnings = mutableListOf<String>()

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore("#").trim()
            if (line.isBlank() || line.startsWith("[")) return@forEach
            val idx = line.indexOf('=')
            if (idx <= 0) return@forEach
            val key = line.substring(0, idx).trim().lowercase()
            val value = line.substring(idx + 1).trim()
            when (key) {
                "address" -> address = value
                "dns" -> dns = value
                "allowedips" -> allowedIps = value
                "publickey" -> publicKey = value
                "endpoint" -> {
                    val lastColon = value.lastIndexOf(':')
                    if (lastColon > 0) {
                        endpointHost = value.substring(0, lastColon).removePrefix("[").removeSuffix("]")
                        endpointPort = value.substring(lastColon + 1).toIntOrNull() ?: 51820
                    } else {
                        endpointHost = value
                    }
                }
            }
        }

        if (endpointHost.isBlank()) {
            return Result.failure(IllegalArgumentException("Campo Endpoint ausente no perfil WireGuard."))
        }
        val hostCheck = TargetValidator.validateHost(endpointHost)
        if (!hostCheck.isValid) {
            return Result.failure(IllegalArgumentException(hostCheck.errorMessage ?: "Endpoint inválido."))
        }
        if (!TargetValidator.validatePort(endpointPort)) {
            return Result.failure(IllegalArgumentException("Porta WireGuard inválida: $endpointPort"))
        }
        if (!content.contains("PrivateKey", ignoreCase = true)) {
            warnings += "PrivateKey não detectada neste perfil (necessária para handshake real)."
        }

        return Result.success(
            ParsedVpnConfig(
                suggestedName = fallbackName.ifBlank { "WG-${hostCheck.normalizedHost}" },
                protocol = VpnProtocolType.WIREGUARD,
                endpointHost = hostCheck.normalizedHost,
                endpointPort = endpointPort,
                addressCidr = address,
                dnsServers = dns,
                allowedIps = allowedIps,
                publicKey = publicKey,
                sensitiveContent = content,
                warnings = warnings,
            )
        )
    }

    private fun parseOpenVpn(content: String, fallbackName: String): Result<ParsedVpnConfig> {
        var proto = VpnProtocolType.OPENVPN_UDP
        var endpointHost = ""
        var endpointPort = 1194
        val warnings = mutableListOf<String>()

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore("#").substringBefore(";").trim()
            if (line.isBlank()) return@forEach
            val parts = line.split(Regex("\\s+"))
            when (parts[0].lowercase()) {
                "proto" -> {
                    val p = parts.getOrNull(1)?.lowercase() ?: "udp"
                    proto = if (p.startsWith("tcp")) VpnProtocolType.OPENVPN_TCP else VpnProtocolType.OPENVPN_UDP
                }
                "remote" -> {
                    if (endpointHost.isBlank() && parts.size >= 2) {
                        endpointHost = parts[1]
                        endpointPort = parts.getOrNull(2)?.toIntOrNull() ?: 1194
                        parts.getOrNull(3)?.lowercase()?.let {
                            if (it.startsWith("tcp")) proto = VpnProtocolType.OPENVPN_TCP
                        }
                    }
                }
            }
        }

        if (endpointHost.isBlank()) {
            return Result.failure(IllegalArgumentException("Directiva 'remote' ausente no perfil OpenVPN."))
        }
        val hostCheck = TargetValidator.validateHost(endpointHost)
        if (!hostCheck.isValid) {
            return Result.failure(IllegalArgumentException(hostCheck.errorMessage ?: "Endpoint OpenVPN inválido."))
        }
        if (!TargetValidator.validatePort(endpointPort)) {
            return Result.failure(IllegalArgumentException("Porta OpenVPN inválida: $endpointPort"))
        }
        if (!content.contains("<ca>", ignoreCase = true) && !content.contains("ca ", ignoreCase = true)) {
            warnings += "Certificado CA não encontrado no ficheiro .ovpn."
        }

        return Result.success(
            ParsedVpnConfig(
                suggestedName = fallbackName.ifBlank { "OVPN-${hostCheck.normalizedHost}" },
                protocol = proto,
                endpointHost = hostCheck.normalizedHost,
                endpointPort = endpointPort,
                addressCidr = "",
                dnsServers = "",
                allowedIps = "",
                publicKey = "",
                sensitiveContent = content,
                warnings = warnings,
            )
        )
    }

    /**
     * Generates a real scannable QR code Bitmap using ZXing.
     * Note: exports only non-secret shareable template unless the caller explicitly chooses otherwise.
     */
    fun generateQrBitmap(payload: String, sizePx: Int = 512): Bitmap? {
        if (payload.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) Color.parseColor("#05080A") else Color.parseColor("#D6FFE9"))
                }
            }
            bitmap
        }.getOrNull()
    }

    fun buildSafeWireGuardExportTemplate(
        endpointHost: String,
        endpointPort: Int,
        addressCidr: String,
        dnsServers: String,
        allowedIps: String,
        publicKeyPreview: String,
    ): String = buildString {
        appendLine("[Interface]")
        appendLine("PrivateKey = <INSERIR_CHAVE_PRIVADA_NO_CLIENTE>")
        if (addressCidr.isNotBlank()) appendLine("Address = $addressCidr")
        if (dnsServers.isNotBlank()) appendLine("DNS = $dnsServers")
        appendLine()
        appendLine("[Peer]")
        appendLine("PublicKey = ${publicKeyPreview.ifBlank { "<CHAVE_PUBLICA_SERVIDOR>" }}")
        appendLine("AllowedIPs = ${allowedIps.ifBlank { "0.0.0.0/0" }}")
        appendLine("Endpoint = $endpointHost:$endpointPort")
    }
}

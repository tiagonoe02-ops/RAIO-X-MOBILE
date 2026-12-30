package com.example.data.security

import java.net.IDN
import java.net.URI

/**
 * Defensive target validator and secret redaction utility.
 * Ensures diagnostics only target valid, well-formed hosts/ports/URLs and never leak secrets in logs.
 */
object TargetValidator {

    private val hostnameRegex = Regex(
        "^(?=.{1,253}$)(?!-)[A-Za-z0-9-]{1,63}(?<!-)(\\.(?!-)[A-Za-z0-9-]{1,63}(?<!-))*$"
    )
    private val ipv4Regex = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
    )
    private val secretRedactors: List<(String) -> String> = listOf(
        { s -> Regex("(?i)(PrivateKey\\s*=\\s*)(\\S+)").replace(s) { "${it.groupValues[1]}[REDACTADO]" } },
        { s -> Regex("(?i)(PresharedKey\\s*=\\s*)(\\S+)").replace(s) { "${it.groupValues[1]}[REDACTADO]" } },
        { s -> Regex("(?i)(password|pass|token|secret|authorization)(\\s*[:=]\\s*)(\\S+)").replace(s) { "${it.groupValues[1]}${it.groupValues[2]}[REDACTADO]" } },
    )

    data class ValidationResult(
        val isValid: Boolean,
        val normalizedHost: String = "",
        val errorMessage: String? = null,
    )

    fun validateHost(rawInput: String): ValidationResult {
        val trimmed = rawInput.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore("?")
            .trim()
        if (trimmed.isBlank()) {
            return ValidationResult(false, errorMessage = "Indique um domínio ou endereço IP válido.")
        }
        val withoutPort = if (trimmed.contains(":") && !trimmed.contains("[") && trimmed.count { it == ':' } == 1) {
            trimmed.substringBefore(":")
        } else {
            trimmed.removePrefix("[").removeSuffix("]")
        }

        if (ipv4Regex.matches(withoutPort)) {
            return ValidationResult(true, normalizedHost = withoutPort)
        }
        if (withoutPort.contains(":") && withoutPort.all { it.isLetterOrDigit() || it == ':' || it == '.' }) {
            return ValidationResult(true, normalizedHost = withoutPort)
        }
        val ascii = runCatching { IDN.toASCII(withoutPort) }.getOrNull()
            ?: return ValidationResult(false, errorMessage = "Nome de host inválido.")
        if (!hostnameRegex.matches(ascii)) {
            return ValidationResult(false, errorMessage = "Formato de domínio inválido: $withoutPort")
        }
        return ValidationResult(true, normalizedHost = ascii.lowercase())
    }

    fun validatePort(port: Int): Boolean = port in 1..65535

    fun validateHttpsUrl(rawUrl: String): ValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return ValidationResult(false, errorMessage = "URL vazia.")
        }
        val candidate = if (trimmed.startsWith("https://")) trimmed else "https://$trimmed"
        val uri = runCatching { URI(candidate) }.getOrNull()
            ?: return ValidationResult(false, errorMessage = "URL malformada.")
        if (uri.scheme?.lowercase() != "https") {
            return ValidationResult(false, errorMessage = "Apenas endpoints HTTPS são permitidos por defeito.")
        }
        val hostCheck = validateHost(uri.host ?: "")
        if (!hostCheck.isValid) return hostCheck
        return ValidationResult(true, normalizedHost = candidate)
    }

    fun redactSecrets(input: String): String {
        return secretRedactors.fold(input) { acc, redactor -> redactor(acc) }
    }

    fun redactKeyPreview(key: String): String {
        val clean = key.trim()
        if (clean.length <= 8) return if (clean.isEmpty()) "" else "••••"
        return "${clean.take(4)}••••${clean.takeLast(4)}"
    }
}

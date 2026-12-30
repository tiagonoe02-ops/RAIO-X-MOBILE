package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Https
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.KeyValueRow
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalRaioXColors
import com.example.ui.viewmodel.DiagnosticsViewModel

@Composable
fun TlsContrastScreen(
    viewModel: DiagnosticsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extra = LocalRaioXColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back_button))
                }
                Column {
                    Text("CONTRASTE TLS", style = MaterialTheme.typography.headlineSmall, color = extra.statusWarn)
                    Text("Validação estrita X.509 • Nunca desactiva certificados", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            RaioXPanelCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.tlsHost,
                        onValueChange = { viewModel.updateTlsInputs(it, state.tlsPort) },
                        label = { Text("Host HTTPS / TLS") },
                        singleLine = true,
                        modifier = Modifier.weight(2f).testTag("tls_host_input"),
                    )
                    OutlinedTextField(
                        value = state.tlsPort,
                        onValueChange = { viewModel.updateTlsInputs(state.tlsHost, it.filter(Char::isDigit)) },
                        label = { Text("Porta") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = viewModel::runTlsAnalysis,
                    enabled = !state.isRunningTls,
                    modifier = Modifier.fillMaxWidth().testTag("run_tls_button"),
                ) {
                    if (state.isRunningTls) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("A inspeccionar handshake TLS...")
                    } else {
                        Icon(Icons.Filled.Https, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ANALISAR TLS & CERTIFICADOS")
                    }
                }
            }
        }

        state.tlsResult?.let { res ->
            item {
                RaioXPanelCard(
                    borderColor = if (res.chainTrusted) extra.statusGood.copy(alpha = 0.5f) else extra.statusError,
                ) {
                    StatusPill(
                        label = res.trustIndicator,
                        color = if (res.chainTrusted) extra.statusGood else extra.statusError,
                        containerColor = if (res.chainTrusted) extra.statusGoodContainer else extra.statusErrorContainer,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("Protocolo negociado", res.protocolNegotiated ?: "N/D")
                    KeyValueRow("Suporte TLS 1.3", if (res.tls13Supported) "Sim" else "Não observado")
                    KeyValueRow("Suporte TLS 1.2", if (res.tls12Supported) "Sim" else "Não observado")
                    KeyValueRow("Cipher Suite", res.cipherSuite ?: "N/D")
                    KeyValueRow("ALPN / HTTP", res.alpnProtocol ?: "N/D")
                    KeyValueRow("Compatível HTTPS", if (res.httpsCompatible) "Sim" else "Não confirmado")
                    KeyValueRow("Tempo handshake", "${res.handshakeTimeMs} ms")
                    res.errorDetail?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = extra.statusError, modifier = Modifier.padding(top = 4.dp))
                    }
                    res.warnings.forEach { w ->
                        Text("⚠ $w", style = MaterialTheme.typography.bodySmall, color = extra.statusWarn, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }

            itemsIndexed(res.certificates) { index, cert ->
                RaioXPanelCard {
                    SectionHeader(
                        title = if (index == 0) "Certificado Folha (#1)" else "Certificado Cadeia (#${index + 1})",
                        subtitle = cert.signatureAlgorithm,
                        accent = if (cert.isExpired) extra.statusError else extra.statusInfo,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueRow("Subject", cert.subject)
                    KeyValueRow("Emissor", cert.issuer)
                    KeyValueRow("Válido de", cert.validFrom)
                    KeyValueRow("Expira em", "${cert.validUntil} (${cert.daysUntilExpiry} d)")
                    KeyValueRow("Serial", cert.serialHex.take(20))
                    if (cert.sans.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("SANs: ${cert.sans.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

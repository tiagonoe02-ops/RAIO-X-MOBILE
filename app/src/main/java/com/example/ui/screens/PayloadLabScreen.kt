package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.PayloadPattern
import com.example.ui.components.HexDumpView
import com.example.ui.components.KeyValueRow
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalRaioXColors
import com.example.ui.viewmodel.DiagnosticsViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PayloadLabScreen(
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
                    Text("FEIXE.PAYLOAD", style = MaterialTheme.typography.headlineSmall, color = extra.statusInfo)
                    Text("Integridade SHA-256, compressão & Hex Dump", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            RaioXPanelCard {
                SectionHeader("Configuração do Payload", "Limites conservadores • Sem flood", extra.statusInfo)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.payloadEndpoint,
                    onValueChange = { viewModel.updatePayloadInputs(it, state.payloadPattern, state.payloadSizeBytes) },
                    label = { Text("Endpoint HTTPS de teste próprio/autorizado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payload_endpoint_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Padrão de bytes:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PayloadPattern.entries.forEach { pat ->
                        FilterChip(
                            selected = state.payloadPattern == pat,
                            onClick = { viewModel.updatePayloadInputs(state.payloadEndpoint, pat, state.payloadSizeBytes) },
                            label = { Text(pat.label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Tamanho do payload:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(256 to "256 B", 2048 to "2 KB", 8192 to "8 KB", 32768 to "32 KB").forEach { (sz, lbl) ->
                        FilterChip(
                            selected = state.payloadSizeBytes == sz,
                            onClick = { viewModel.updatePayloadInputs(state.payloadEndpoint, state.payloadPattern, sz) },
                            label = { Text(lbl) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (state.isRunningPayload) viewModel.cancelPayloadLab() else viewModel.runPayloadLab()
                    },
                    colors = if (state.isRunningPayload) {
                        ButtonDefaults.buttonColors(containerColor = extra.statusError)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("run_payload_button"),
                ) {
                    if (state.isRunningPayload) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onError)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CANCELAR")
                    } else {
                        Icon(Icons.Filled.DataObject, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("EXECUTAR TESTE DE INTEGRIDADE")
                    }
                }
            }
        }

        state.payloadResult?.let { res ->
            item {
                RaioXPanelCard(borderColor = extra.statusGood.copy(alpha = 0.4f)) {
                    SectionHeader("Resultado da Transmissão", res.protocol, extra.statusGood)
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("Tamanho enviado", "${res.payloadSizeBytes} bytes")
                    KeyValueRow("Comprimido (GZIP)", "${res.compressedSizeBytes} B (${"%.1f%%".format(Locale.US, res.compressionRatio * 100.0)})")
                    KeyValueRow("Tempo transmissão", "${res.transmitTimeMs} ms")
                    KeyValueRow("Estado HTTP", res.httpStatusCode?.toString() ?: "—")
                    KeyValueRow("Eco suportado?", if (res.serverEchoSupported) "Sim (confirmado)" else "Não / Limitado")
                    KeyValueRow("SHA-256 enviado", res.sha256Sent.take(24) + "…")
                    res.sha256Received?.let { KeyValueRow("SHA-256 recebido", it.take(24) + "…") }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(res.smallVsLargeNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(res.limitationNote, style = MaterialTheme.typography.bodySmall, color = extra.statusWarn)
                }
            }

            item {
                RaioXPanelCard {
                    SectionHeader("Visualização Hexadecimal", "Primeiros 128 bytes do payload", MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(8.dp))
                    HexDumpView(res.hexPreview)
                }
            }

            if (res.httpHeaders.isNotEmpty()) {
                item {
                    RaioXPanelCard {
                        SectionHeader("Cabeçalhos HTTP Observados", "${res.httpHeaders.size} cabeçalho(s)", extra.statusInfo)
                        Spacer(modifier = Modifier.height(6.dp))
                        res.httpHeaders.forEach { (k, v) ->
                            KeyValueRow(k, v)
                        }
                    }
                }
            }
        }
    }
}

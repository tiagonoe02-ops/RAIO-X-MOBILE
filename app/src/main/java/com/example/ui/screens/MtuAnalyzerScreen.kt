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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Straighten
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
fun MtuAnalyzerScreen(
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
                    Text("ANÁLISE DE MTU", style = MaterialTheme.typography.headlineSmall, color = extra.statusInfo)
                    Text("Interface Android + sondas progressivas TCP/UDP", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            RaioXPanelCard {
                OutlinedTextField(
                    value = state.mtuHost,
                    onValueChange = viewModel::updateMtuHost,
                    label = { Text("Destino autorizado para sonda TCP/HTTPS") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = viewModel::runMtuAnalysis,
                    enabled = !state.isRunningMtu,
                    modifier = Modifier.fillMaxWidth().testTag("run_mtu_button"),
                ) {
                    if (state.isRunningMtu) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("A analisar MTU...")
                    } else {
                        Icon(Icons.Filled.Straighten, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("MEDIR MTU DA REDE")
                    }
                }
            }
        }

        state.mtuResult?.let { res ->
            item {
                RaioXPanelCard(borderColor = extra.statusInfo.copy(alpha = 0.45f)) {
                    SectionHeader("Resumo MTU & PMTUD", res.interfaceName ?: "Interface activa", extra.statusInfo)
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("MTU exposto pelo SO", res.systemReportedMtu?.let { "$it bytes" } ?: "Não disponibilizado")
                    KeyValueRow("Interface", res.interfaceName ?: "N/D")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(res.pmtudNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(res.limitationNote, style = MaterialTheme.typography.bodySmall, color = extra.statusWarn)
                }
            }

            items(res.steps) { step ->
                RaioXPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${step.protocol} • ${step.payloadBytes} bytes", style = MaterialTheme.typography.labelLarge)
                            Text(step.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            label = when (step.succeeded) {
                                true -> "OK ${step.latencyMs ?: "-"}ms"
                                false -> "FALHA"
                                null -> "INCONCLUSIVO"
                            },
                            color = when (step.succeeded) {
                                true -> extra.statusGood
                                false -> extra.statusError
                                null -> extra.statusWarn
                            },
                            containerColor = extra.panelElevated,
                        )
                    }
                }
            }
        }
    }
}

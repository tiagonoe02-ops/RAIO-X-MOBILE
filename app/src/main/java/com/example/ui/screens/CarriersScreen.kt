package com.example.ui.screens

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
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.catalog.CarrierCatalog
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MetricBarRow
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalRaioXColors
import com.example.ui.viewmodel.CarrierReportsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CarriersScreen(
    viewModel: CarrierReportsViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val benchmarks by viewModel.benchmarks.collectAsStateWithLifecycle()
    val extra = LocalRaioXColors.current
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "TRIPLO // Comparador de Operadoras",
                subtitle = "Vodacom Moçambique • Movitel • Tmcel",
                accent = extra.statusGood,
                trailing = {
                    IconButton(onClick = viewModel::refreshActiveCarrier) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Actualizar operadora")
                    }
                },
            )
        }

        item {
            RaioXPanelCard(borderColor = extra.statusGood.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.CellTower, contentDescription = null, tint = extra.statusGood)
                    Text("Rede actualmente detectada", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                KeyValueRow("Transporte", state.transportLabel.ifBlank { "—" })
                KeyValueRow("Operadora Android", state.detectedCarrierName ?: "Não disponibilizada")
                KeyValueRow("MCC/MNC", state.detectedMccMnc ?: "—")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Regra de integridade: uma operadora só recebe medições quando o dispositivo está efectivamente ligado a ela.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = viewModel::runCarrierBenchmark,
                    enabled = !state.isTestingCarrier,
                    modifier = Modifier.fillMaxWidth().testTag("run_carrier_benchmark_button"),
                ) {
                    if (state.isTestingCarrier) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("A medir rede actual...")
                    } else {
                        Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("MEDIR REDE ACTUAL")
                    }
                }
                state.statusMessage?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = extra.statusInfo)
                }
            }
        }

        items(CarrierCatalog.mozambiqueCarriers, key = { it.id }) { carrier ->
            val carrierSamples = benchmarks.filter { it.carrierId == carrier.id && !it.isDemo }
            val isActive = state.matchedCarrierId == carrier.id
            val avgDl = carrierSamples.mapNotNull { it.downloadMbps }.takeIf { it.isNotEmpty() }?.average()
            val avgPing = carrierSamples.mapNotNull { it.pingMs }.takeIf { it.isNotEmpty() }?.average()

            RaioXPanelCard(
                borderColor = if (isActive) extra.statusGood else null,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(carrier.name, style = MaterialTheme.typography.titleMedium)
                        Text("${carrierSamples.size} medição(ões) real(is)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(
                        label = when {
                            isActive -> "LIGADA"
                            carrierSamples.isNotEmpty() -> "HISTÓRICO"
                            else -> "NÃO TESTADA"
                        },
                        color = when {
                            isActive -> extra.statusGood
                            carrierSamples.isNotEmpty() -> extra.statusInfo
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        containerColor = extra.panelElevated,
                    )
                }
                if (avgDl != null || avgPing != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    avgDl?.let { MetricBarRow("Download médio", it, 100.0, "Mbps", extra.statusInfo) }
                    Spacer(modifier = Modifier.height(4.dp))
                    avgPing?.let { MetricBarRow("Ping médio", it, 250.0, "ms", extra.statusGood) }
                }
            }
        }

        if (benchmarks.isNotEmpty()) {
            item {
                SectionHeader("Histórico de Medições", "${benchmarks.size} registo(s)", extra.statusInfo)
            }
            items(benchmarks.take(10), key = { it.id }) { b ->
                RaioXPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(b.carrierName, style = MaterialTheme.typography.labelLarge)
                        Text(dateFmt.format(Date(b.timestampMs)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    KeyValueRow("DL / UL", "${b.downloadMbps?.let { "%.1f".format(Locale.US, it) } ?: "—"} / ${b.uploadMbps?.let { "%.1f".format(Locale.US, it) } ?: "—"} Mbps")
                    KeyValueRow("Ping / Jitter / Perda", "${b.pingMs?.let { "%.1f".format(Locale.US, it) } ?: "—"}ms / ${b.jitterMs?.let { "%.1f".format(Locale.US, it) } ?: "—"}ms / ${b.packetLossPct?.let { "%.0f%%".format(Locale.US, it) } ?: "—"}")
                    KeyValueRow("DNS / Estabilidade", "${b.dnsLatencyMs ?: "—"} ms / ${b.stabilityLabel}")
                }
            }
        }
    }
}

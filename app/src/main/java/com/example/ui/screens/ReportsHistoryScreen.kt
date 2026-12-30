package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.reports.ExportFormat
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MetricBarRow
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalRaioXColors
import com.example.ui.viewmodel.CarrierReportsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsHistoryScreen(
    viewModel: CarrierReportsViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extra = LocalRaioXColors.current
    var tab by remember { mutableIntStateOf(0) }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    val filters = listOf("TODOS", "RADIOGRAFIA", "TCP", "UDP", "PAYLOAD", "DNS", "TLS", "MTU", "VPN")
    val filteredHistory = remember(history, state.historyFilter) {
        if (state.historyFilter == "TODOS") history else history.filter { it.testType == state.historyFilter }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text("Relatórios (${reports.size})") },
                icon = { Icon(Icons.Filled.Assessment, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text("Histórico (${history.size})") },
                icon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.exportError?.let { err ->
                item {
                    RaioXPanelCard(borderColor = extra.statusError) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = extra.statusError)
                    }
                }
            }

            if (tab == 0) {
                if (reports.isEmpty()) {
                    item {
                        RaioXPanelCard {
                            Text("Sem relatórios gravados.", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Execute uma radiografia no ecrã Início para gerar pontuação explicável e exportação PDF/JSON/CSV.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(reports, key = { it.id }) { report ->
                        RaioXPanelCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${report.snapshot.transportType.label} • ${dateFmt.format(Date(report.createdAtMs))}",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(report.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    label = "${report.totalScore}/100",
                                    color = when {
                                        report.totalScore >= 80 -> extra.statusGood
                                        report.totalScore >= 55 -> extra.statusWarn
                                        else -> extra.statusError
                                    },
                                    containerColor = extra.panelElevated,
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Critérios da pontuação (transparente):", style = MaterialTheme.typography.labelSmall, color = extra.statusInfo)
                            Spacer(modifier = Modifier.height(4.dp))
                            report.criteria.forEach { c ->
                                MetricBarRow(
                                    label = "${c.name} — ${c.explanation}",
                                    value = c.score.toDouble(),
                                    maxValue = c.maxScore.toDouble(),
                                    unit = "/ ${c.maxScore}",
                                    color = extra.statusGood,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }

                            if (report.anomalies.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                report.anomalies.forEach { a ->
                                    Text("⚠ $a", style = MaterialTheme.typography.bodySmall, color = extra.statusWarn)
                                }
                            }

                            if (report.recommendations.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                report.recommendations.forEach { r ->
                                    Text("• $r", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ExportFormat.entries.forEach { fmt ->
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.prepareExportIntent(report, fmt)?.let { intent ->
                                                context.startActivity(Intent.createChooser(intent, "Partilhar ${fmt.label}"))
                                            }
                                        },
                                        modifier = Modifier.weight(1f).testTag("export_${fmt.extension}_button"),
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.cd_export_report), modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(fmt.label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteReport(report.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Apagar relatório", tint = extra.statusError)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        filters.forEach { f ->
                            FilterChip(
                                selected = state.historyFilter == f,
                                onClick = { viewModel.setHistoryFilter(f) },
                                label = { Text(f, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }

                if (filteredHistory.isEmpty()) {
                    item {
                        RaioXPanelCard {
                            Text("Sem registos para o filtro seleccionado.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(filteredHistory, key = { it.id }) { item ->
                        RaioXPanelCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("[${item.testType}] ${item.target}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text(dateFmt.format(Date(item.timestampMs)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { viewModel.deleteHistoryItem(item.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Eliminar registo", tint = extra.statusError, modifier = Modifier.size(18.dp))
                                }
                            }
                            KeyValueRow("Protocolo / Estado", "${item.protocol} • ${item.status}")
                            KeyValueRow("Resultado", item.resultSummary)
                            item.latencyMs?.let { KeyValueRow("Latência", "$it ms") }
                            if (item.notes.isNotBlank()) {
                                Text(item.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

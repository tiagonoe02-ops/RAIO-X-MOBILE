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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material3.Button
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
import com.example.domain.model.DnsRecordType
import com.example.ui.components.KeyValueRow
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalRaioXColors
import com.example.ui.viewmodel.DiagnosticsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DnsDensityScreen(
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
                    Text("DENSIDADE DNS", style = MaterialTheme.typography.headlineSmall, color = extra.statusGood)
                    Text("Rede • Sistema • Cloudflare • Quad9 • Google DoH", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            RaioXPanelCard {
                OutlinedTextField(
                    value = state.dnsDomain,
                    onValueChange = { viewModel.updateDnsInputs(it, state.dnsRecordType) },
                    label = { Text("Domínio a analisar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dns_domain_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DnsRecordType.entries.forEach { rt ->
                        FilterChip(
                            selected = state.dnsRecordType == rt,
                            onClick = { viewModel.updateDnsInputs(state.dnsDomain, rt) },
                            label = { Text(rt.code, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = viewModel::runDnsComparison,
                    enabled = !state.isRunningDns,
                    modifier = Modifier.fillMaxWidth().testTag("run_dns_button"),
                ) {
                    if (state.isRunningDns) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("A consultar 5 resolvedores...")
                    } else {
                        Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("COMPARAR RESOLVEDORES")
                    }
                }
            }
        }

        state.dnsReport?.let { report ->
            item {
                RaioXPanelCard(
                    borderColor = if (report.hasDifferences) extra.statusWarn else extra.statusGood.copy(alpha = 0.45f),
                ) {
                    StatusPill(
                        label = if (report.hasDifferences) "DIFERENÇAS OBSERVADAS" else "RESPOSTAS CONSISTENTES",
                        color = if (report.hasDifferences) extra.statusWarn else extra.statusGood,
                        containerColor = if (report.hasDifferences) extra.statusWarnContainer else extra.statusGoodContainer,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(report.analysisNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.height(6.dp))
                    report.hypotheses.forEach { h ->
                        Text("• $h", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }

            items(report.results) { res ->
                RaioXPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(res.resolverName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(res.resolverEndpoint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            label = "${res.statusCode} • ${res.latencyMs}ms",
                            color = if (res.error == null) extra.statusGood else extra.statusError,
                            containerColor = extra.panelElevated,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (res.cacheObserved) {
                        Text("⚡ Possível cache DNS local observado (resposta ≤ 3 ms).", style = MaterialTheme.typography.labelSmall, color = extra.statusInfo)
                    }
                    res.ttlSeconds?.let { KeyValueRow("TTL", "$it s") }
                    if (res.answers.isNotEmpty()) {
                        res.answers.take(6).forEach { ans ->
                            Text(
                                text = ans,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else if (res.error != null) {
                        Text(res.error, style = MaterialTheme.typography.bodySmall, color = extra.statusWarn)
                    } else {
                        Text("Sem registos devolvidos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

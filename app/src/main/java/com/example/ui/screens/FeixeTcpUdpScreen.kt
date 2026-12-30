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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.TcpProbeStatus
import com.example.domain.model.UdpProbeStatus
import com.example.ui.components.KeyValueRow
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalRaioXColors
import com.example.ui.viewmodel.DiagnosticsViewModel
import java.util.Locale

@Composable
fun FeixeTcpUdpScreen(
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
                    Text("FEIXE // TCP & UDP", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text("Teste controlado a destinos autorizados", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // TCP Section
        item {
            RaioXPanelCard {
                SectionHeader("Diagnóstico TCP Connect", "Resolução DNS prévia + handshake real", extra.statusGood)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.tcpHost,
                    onValueChange = { viewModel.updateTcpTarget(it, state.tcpPort) },
                    label = { Text("Host ou IP autorizado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tcp_host_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.tcpPort,
                        onValueChange = { viewModel.updateTcpTarget(state.tcpHost, it.filter(Char::isDigit)) },
                        label = { Text("Porta") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("tcp_port_input"),
                    )
                    OutlinedTextField(
                        value = state.timeoutMs,
                        onValueChange = { viewModel.updateTimeout(it.filter(Char::isDigit)) },
                        label = { Text("Timeout (ms)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("80", "443", "53", "22").forEach { p ->
                        FilterChip(
                            selected = state.tcpPort == p,
                            onClick = { viewModel.updateTcpTarget(state.tcpHost, p) },
                            label = { Text(p) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.runTcpProbe() },
                    enabled = !state.isRunningTcp,
                    modifier = Modifier.fillMaxWidth().testTag("run_tcp_button"),
                ) {
                    if (state.isRunningTcp) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("A testar TCP...")
                    } else {
                        Icon(Icons.Filled.Cable, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("TESTAR TCP")
                    }
                }

                state.tcpResult?.let { res ->
                    Spacer(modifier = Modifier.height(10.dp))
                    val (color, bg) = when (res.status) {
                        TcpProbeStatus.ACCESSIBLE -> extra.statusGood to extra.statusGoodContainer
                        TcpProbeStatus.REFUSED -> extra.statusError to extra.statusErrorContainer
                        TcpProbeStatus.TIMEOUT -> extra.statusWarn to extra.statusWarnContainer
                        TcpProbeStatus.DNS_ERROR -> extra.statusError to extra.statusErrorContainer
                        TcpProbeStatus.INCONCLUSIVE -> extra.statusInfo to extra.statusInfoContainer
                    }
                    StatusPill(res.status.label, color, bg)
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueRow("Destino", "${res.host}:${res.port} (${res.serviceHint})")
                    KeyValueRow("IP Resolvido", res.resolvedIp ?: "—")
                    KeyValueRow("Tempo DNS", res.dnsTimeMs?.let { "$it ms" } ?: "—")
                    KeyValueRow("Tempo Ligação", res.connectTimeMs?.let { "$it ms" } ?: "—")
                    Text(
                        text = res.errorDetail ?: res.status.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        // UDP Section
        item {
            RaioXPanelCard(borderColor = extra.statusInfo.copy(alpha = 0.35f)) {
                SectionHeader("Diagnóstico UDP Controlado", "DNS (53) / SNTP (123) / Datagrama próprio", extra.statusInfo)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.udpHost,
                    onValueChange = { viewModel.updateUdpTarget(it, state.udpPort) },
                    label = { Text("Endpoint UDP autorizado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("udp_host_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.udpPort,
                        onValueChange = { viewModel.updateUdpTarget(state.udpHost, it.filter(Char::isDigit)) },
                        label = { Text("Porta UDP") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = state.udpPort == "53",
                        onClick = { viewModel.updateUdpTarget("1.1.1.1", "53") },
                        label = { Text("DNS 53") },
                    )
                    FilterChip(
                        selected = state.udpPort == "123",
                        onClick = { viewModel.updateUdpTarget("time.google.com", "123") },
                        label = { Text("NTP 123") },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.runUdpProbe() },
                    enabled = !state.isRunningUdp,
                    modifier = Modifier.fillMaxWidth().testTag("run_udp_button"),
                ) {
                    if (state.isRunningUdp) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("A enviar sondas UDP...")
                    } else {
                        Text("TESTAR UDP & COMPARAR TCP")
                    }
                }

                state.udpResult?.let { res ->
                    Spacer(modifier = Modifier.height(10.dp))
                    val color = if (res.status == UdpProbeStatus.RESPONSE_RECEIVED) extra.statusGood else extra.statusWarn
                    val bg = if (res.status == UdpProbeStatus.RESPONSE_RECEIVED) extra.statusGoodContainer else extra.statusWarnContainer
                    StatusPill(res.status.label, color, bg)
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueRow("Sonda", res.probeType)
                    KeyValueRow("Enviados / Recebidos", "${res.sentCount} / ${res.receivedCount}")
                    KeyValueRow("Perda", res.lossPct?.let { "%.0f%%".format(Locale.US, it) } ?: "—")
                    KeyValueRow("RTT Médio UDP", res.avgRttMs?.let { "%.1f ms".format(Locale.US, it) } ?: "Sem resposta")
                    KeyValueRow("Comparação TCP", res.tcpComparisonMs?.let { "$it ms" } ?: "N/D")
                    Text(
                        text = res.limitationNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = extra.statusWarn,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

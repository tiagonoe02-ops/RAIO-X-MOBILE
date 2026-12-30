package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.TransportType
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.KeyValueRow
import com.example.ui.components.LatencySparkline
import com.example.ui.components.MetricTile
import com.example.ui.components.RadarVisualizer
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalLogView
import com.example.ui.theme.LocalRaioXColors
import com.example.ui.viewmodel.DashboardViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenSettings: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenLab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val reports by viewModel.recentReports.collectAsStateWithLifecycle()
    val extra = LocalRaioXColors.current
    val snap = state.snapshot
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    if (state.showPublicIpConsentDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPublicIpDialog,
            title = { Text("Autorizar consulta de IP público") },
            text = {
                Text(
                    "Para apresentar o seu endereço IP público, o RAIO-X fará uma consulta HTTPS única ao serviço externo api.ipify.org. Nenhum dado pessoal ou identificador do dispositivo é enviado."
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::grantPublicIpConsentAndLookup,
                    modifier = Modifier.testTag("confirm_public_ip_consent"),
                ) {
                    Text("Autorizar")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPublicIpDialog) {
                    Text("Cancelar")
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RAIO-X",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = viewModel::refreshSnapshot,
                        modifier = Modifier.testTag("dashboard_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_button),
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("dashboard_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.cd_settings_button),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (settings.demoModeEnabled || snap.isDemo) {
            item { DemoModeBanner() }
        }

        // Hero Radar Card + Primary CTA
        item {
            RaioXPanelCard(
                borderColor = if (state.isScanning) {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        label = when {
                            !snap.isConnected -> "SEM LIGAÇÃO"
                            snap.isValidated -> "${snap.transportType.label.uppercase()} VALIDADO"
                            else -> "${snap.transportType.label.uppercase()} PARCIAL"
                        },
                        color = when {
                            !snap.isConnected -> extra.statusError
                            snap.isValidated -> extra.statusGood
                            else -> extra.statusWarn
                        },
                        containerColor = when {
                            !snap.isConnected -> extra.statusErrorContainer
                            snap.isValidated -> extra.statusGoodContainer
                            else -> extra.statusWarnContainer
                        },
                    )
                    StatusPill(
                        label = if (snap.isVpnActive) "VPN ACTIVA" else "VPN OFF",
                        color = if (snap.isVpnActive) extra.statusInfo else MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = if (snap.isVpnActive) extra.statusInfoContainer else extra.panelElevated,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RadarVisualizer(
                        isScanning = state.isScanning,
                        progress = state.scanProgress,
                        isConnected = snap.isConnected,
                        centerScore = state.latestReport?.totalScore,
                        centerLabel = if (state.latestReport != null) "ÍNDICE /100" else if (snap.isConnected) "ONLINE" else "OFFLINE",
                    )

                    AnimatedVisibility(visible = state.isScanning) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = state.scanStageLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { state.scanProgress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.secondary,
                                trackColor = extra.panelElevated,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = viewModel::startRadiografia,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("start_radiografia_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isScanning) extra.statusError else MaterialTheme.colorScheme.primary,
                            contentColor = if (state.isScanning) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                        ),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Icon(
                            imageVector = if (state.isScanning) Icons.Filled.Stop else Icons.Filled.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isScanning) "CANCELAR RADIOGRAFIA" else "INICIAR RADIOGRAFIA",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }

        // Core Telemetry Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile(
                    label = "Transporte",
                    value = snap.transportType.label,
                    icon = when (snap.transportType) {
                        TransportType.WIFI -> Icons.Filled.Wifi
                        TransportType.CELLULAR -> Icons.Filled.CellTower
                        TransportType.NONE -> Icons.Filled.WifiOff
                        else -> Icons.Filled.Router
                    },
                    accent = if (snap.isConnected) extra.statusGood else extra.statusError,
                    subtext = snap.carrierName ?: if (snap.isMetered) "Tarifação medida" else "Sem operadora",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Latência",
                    value = snap.latencyMs?.let { "%.1f ms".format(Locale.US, it) } ?: "—",
                    icon = Icons.Filled.Speed,
                    accent = when {
                        snap.latencyMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        snap.latencyMs < 80 -> extra.statusGood
                        snap.latencyMs < 180 -> extra.statusWarn
                        else -> extra.statusError
                    },
                    subtext = "Jitter ${snap.jitterMs?.let { "%.1f ms".format(Locale.US, it) } ?: "—"}",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile(
                    label = "Download",
                    value = snap.downloadMbps?.let { "%.1f Mbps".format(Locale.US, it) } ?: "—",
                    icon = Icons.Filled.ArrowDownward,
                    accent = extra.statusInfo,
                    subtext = "Perda ${snap.packetLossPct?.let { "%.0f%%".format(Locale.US, it) } ?: "—"}",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Upload",
                    value = snap.uploadMbps?.let { "%.1f Mbps".format(Locale.US, it) } ?: "—",
                    icon = Icons.Filled.ArrowUpward,
                    accent = extra.statusGood,
                    subtext = "MTU ${snap.linkMtu?.let { "$it B" } ?: "N/D"}",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Network Identity Panel
        item {
            RaioXPanelCard {
                SectionHeader(
                    title = "Identidade da Ligação",
                    subtitle = "Leitura directa via ConnectivityManager & LinkProperties",
                    accent = MaterialTheme.colorScheme.secondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                KeyValueRow("Internet", if (snap.hasInternetCapability) "Disponível" else "Indisponível")
                KeyValueRow("IP Local (IPv4)", snap.localIpv4 ?: "Não disponível")
                snap.localIpv6?.let { KeyValueRow("IP Local (IPv6)", it) }
                KeyValueRow(
                    "IP Público",
                    snap.publicIp ?: "Requer autorização",
                    valueColor = if (snap.publicIp != null) extra.statusInfo else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                KeyValueRow(
                    "DNS Activo",
                    snap.activeDnsServers.joinToString(", ").ifBlank { "Não exposto pelo SO" },
                )
                KeyValueRow(
                    "DNS Privado (DoT)",
                    if (snap.privateDnsActive) snap.privateDnsServer ?: "Activo (Automático)" else "Inactivo",
                    valueColor = if (snap.privateDnsActive) extra.statusGood else extra.statusWarn,
                )
                KeyValueRow("Interface / MTU", "${snap.interfaceName ?: "N/D"} / ${snap.linkMtu?.let { "$it B" } ?: "N/D"}")
                KeyValueRow("Operadora Android", snap.carrierName ?: "Não disponibilizada")

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = viewModel::requestPublicIpLookup,
                        modifier = Modifier.weight(1f).testTag("lookup_public_ip_button"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ver IP Público", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onOpenLab,
                        modifier = Modifier.weight(1f).testTag("open_lab_quick_button"),
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abrir Lab", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Real-time Latency Sparkline
        if (state.latencyHistoryMs.isNotEmpty()) {
            item {
                RaioXPanelCard {
                    SectionHeader(
                        title = "Evolução de Latência",
                        subtitle = "Amostras reais de RTT TCP (ms)",
                        accent = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LatencySparkline(values = state.latencyHistoryMs, accent = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Event Terminal
        item {
            TerminalLogView(events = state.terminalEvents, maxLines = 6)
        }

        // Recent Reports History
        item {
            SectionHeader(
                title = "Últimas Análises",
                subtitle = if (reports.isEmpty()) "Execute uma radiografia para gravar no Room" else "${reports.size} relatório(s) local(is)",
                accent = MaterialTheme.colorScheme.secondary,
                trailing = {
                    TextButton(onClick = onOpenReports) {
                        Text("Ver tudo", style = MaterialTheme.typography.labelSmall)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                },
            )
        }

        if (reports.isEmpty()) {
            item {
                RaioXPanelCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "Nenhuma radiografia registada ainda. Prima INICIAR RADIOGRAFIA para gerar o primeiro diagnóstico real.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(reports.take(3), key = { it.id }) { report ->
                RaioXPanelCard(onClick = onOpenReports) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${report.snapshot.transportType.label} • ${dateFmt.format(Date(report.createdAtMs))}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = report.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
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
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

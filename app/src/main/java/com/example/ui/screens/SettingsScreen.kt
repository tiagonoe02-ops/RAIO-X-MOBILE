package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.KeyValueRow
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalRaioXColors
import com.example.ui.viewmodel.SettingsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val events by viewModel.monitoringEvents.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val extra = LocalRaioXColors.current
    var showConfirmClear by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        viewModel.setMonitoring(true, settings.monitoringIntervalMinutes)
    }

    if (showConfirmClear) {
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            title = { Text("Limpar dados locais?") },
            text = { Text("Isto removerá todo o histórico, relatórios, benchmarks de operadoras e eventos de monitorização guardados no Room.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllData()
                        showConfirmClear = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extra.statusError),
                ) { Text("Limpar tudo") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClear = false }) { Text("Cancelar") }
            },
        )
    }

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
                    Text("DEFINIÇÕES", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text("Preferências, monitorização e privacidade", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        feedback?.let { msg ->
            item {
                RaioXPanelCard(borderColor = extra.statusInfo.copy(alpha = 0.5f)) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = extra.statusInfo)
                }
            }
        }

        item {
            RaioXPanelCard {
                SectionHeader("Aparência & Modo de Teste", "Idioma: Português", extra.statusGood)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tema escuro laboratorial", style = MaterialTheme.typography.bodyLarge)
                        Text("Desactive para tema claro clínico.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.darkTheme,
                        onCheckedChange = viewModel::setDarkTheme,
                        modifier = Modifier.testTag("theme_switch"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Modo DEMO (Simulado)", style = MaterialTheme.typography.bodyLarge)
                        Text("Nunca mistura dados simulados com medições reais.", style = MaterialTheme.typography.bodySmall, color = extra.statusWarn)
                    }
                    Switch(
                        checked = settings.demoModeEnabled,
                        onCheckedChange = viewModel::setDemoMode,
                        modifier = Modifier.testTag("demo_mode_switch"),
                    )
                }
            }
        }

        item {
            RaioXPanelCard {
                SectionHeader("Parâmetros de Rede & Segurança", "Limites conservadores defensivos", extra.statusInfo)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Timeout padrão: ${settings.defaultTimeoutMs} ms", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1500, 3000, 5000, 8000).forEach { t ->
                        FilterChip(
                            selected = settings.defaultTimeoutMs == t,
                            onClick = { viewModel.setDefaultTimeoutMs(t) },
                            label = { Text("${t}ms") },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Limite de Payload: ${settings.payloadLimitKb} KB", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(16, 64, 128, 256).forEach { kb ->
                        FilterChip(
                            selected = settings.payloadLimitKb == kb,
                            onClick = { viewModel.setPayloadLimitKb(kb) },
                            label = { Text("${kb}KB") },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("DNS preferido:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Cloudflare DoH", "Quad9 DoH", "Google DoH").forEach { dns ->
                        FilterChip(
                            selected = settings.preferredDnsProvider == dns,
                            onClick = { viewModel.setPreferredDnsProvider(dns) },
                            label = { Text(dns, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Permitir consulta de IP público", style = MaterialTheme.typography.bodyLarge)
                        Text("Consulta externa api.ipify.org apenas com consentimento.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.publicIpConsentGranted,
                        onCheckedChange = viewModel::setPublicIpConsent,
                    )
                }
            }
        }

        item {
            RaioXPanelCard {
                SectionHeader("Monitorização Periódica", "WorkManager optimizado para bateria", extra.statusGood)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Activar monitorização em segundo plano", style = MaterialTheme.typography.bodyLarge)
                        Text("Observa trocas de rede, DNS e IP local.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.monitoringEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setMonitoring(true, settings.monitoringIntervalMinutes)
                                }
                            } else {
                                viewModel.setMonitoring(enabled, settings.monitoringIntervalMinutes)
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 60, 180, 360).forEach { min ->
                        FilterChip(
                            selected = settings.monitoringIntervalMinutes == min,
                            onClick = { viewModel.setMonitoring(settings.monitoringEnabled, min) },
                            label = { Text("${min}m") },
                        )
                    }
                }
            }
        }

        if (events.isNotEmpty()) {
            item {
                SectionHeader("Eventos de Monitorização", "${events.size} registo(s)", extra.statusInfo)
            }
            items(events.take(8), key = { it.id }) { ev ->
                RaioXPanelCard {
                    Text("${ev.eventType} • ${dateFmt.format(Date(ev.timestampMs))}", style = MaterialTheme.typography.labelMedium, color = extra.statusInfo)
                    Text("${ev.previousValue} → ${ev.currentValue}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            RaioXPanelCard {
                SectionHeader("Dados & Aplicação", "RAIO-X v1.0", extra.statusError)
                Spacer(modifier = Modifier.height(8.dp))
                KeyValueRow("Identidade", "RAIO-X — Mobile Network Diagnostics")
                KeyValueRow("Uso autorizado", "Diagnóstico defensivo em redes próprias")
                KeyValueRow("Armazenamento", "Room local + Android Keystore")
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showConfirmClear = true },
                    colors = ButtonDefaults.buttonColors(containerColor = extra.statusError),
                    modifier = Modifier.fillMaxWidth().testTag("clear_all_data_button"),
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = stringResource(R.string.cd_clear_history))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Limpar Histórico e Relatórios")
                }
            }
        }
    }
}

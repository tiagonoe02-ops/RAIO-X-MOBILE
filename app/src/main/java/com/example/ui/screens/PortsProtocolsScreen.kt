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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.catalog.PortCatalog
import com.example.data.catalog.ProtocolCatalog
import com.example.ui.components.KeyValueRow
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalRaioXColors

@Composable
fun PortsProtocolsScreen(
    onTestPort: (host: String, port: Int, protocol: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var selectedTab by remember { mutableIntStateOf(0) }
    var targetHost by remember { mutableStateOf("cloudflare.com") }
    val extra = LocalRaioXColors.current

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back_button))
            }
            Column {
                Text("PORTAS & PROTOCOLOS", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                Text("Referência técnica • Sem varrimento automático", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Portas TCP/UDP") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Protocolos (14)") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (selectedTab == 0) {
                item {
                    RaioXPanelCard {
                        OutlinedTextField(
                            value = targetHost,
                            onValueChange = { targetHost = it },
                            label = { Text("Destino autorizado para teste individual") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Nota: esta lista é informativa. Não assuma que todos os serviços utilizam sempre estas portas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(PortCatalog.allPorts, key = { "${it.protocol}_${it.port}" }) { info ->
                    RaioXPanelCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${info.protocol} ${info.port} — ${info.service}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(info.category, style = MaterialTheme.typography.labelSmall, color = extra.statusInfo)
                            }
                            if (info.defaultSafeTestable) {
                                OutlinedButton(onClick = { onTestPort(targetHost, info.port, info.protocol) }) {
                                    Text("Testar", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(info.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(ProtocolCatalog.protocols, key = { it.id }) { proto ->
                    RaioXPanelCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(proto.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            StatusPill(
                                label = proto.androidSupportStatus,
                                color = if (proto.isSupportedForActiveTest) extra.statusGood else extra.statusWarn,
                                containerColor = extra.panelElevated,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        KeyValueRow("Camada", proto.layer)
                        KeyValueRow("Transporte", proto.transport)
                        Text(proto.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 4.dp))
                        Text("Uso: ${proto.commonUse}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                        Text("Diagnóstico: ${proto.diagnosticMethod}", style = MaterialTheme.typography.bodySmall, color = extra.statusInfo, modifier = Modifier.padding(top = 2.dp))
                        Text("Limitações: ${proto.knownLimitations}", style = MaterialTheme.typography.bodySmall, color = extra.statusWarn, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    }
}

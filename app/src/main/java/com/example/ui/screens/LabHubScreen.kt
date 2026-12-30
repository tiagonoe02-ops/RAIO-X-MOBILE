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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Https
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalRaioXColors

data class LabModuleEntry(
    val id: String,
    val code: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit,
)

@Composable
fun LabHubScreen(
    onOpenFeixeTcpUdp: () -> Unit,
    onOpenPayloadLab: () -> Unit,
    onOpenDnsDensity: () -> Unit,
    onOpenTlsContrast: () -> Unit,
    onOpenMtuAnalyzer: () -> Unit,
    onOpenPortsProtocols: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalRaioXColors.current
    val modules = listOf(
        LabModuleEntry(
            id = "lab_feixe",
            code = "FEIXE",
            title = "TCP & UDP",
            description = "TCP Connect com tempo DNS/RTT, classificação precisa e sondagens UDP DNS/SNTP com comparação.",
            icon = Icons.Filled.Cable,
            accent = extra.statusGood,
            onClick = onOpenFeixeTcpUdp,
        ),
        LabModuleEntry(
            id = "lab_payload",
            code = "FEIXE.PAYLOAD",
            title = "Integridade de Dados",
            description = "Payloads controlados (00, FF, UTF-8, JSON, GZIP, Aleatório), SHA-256, Hex Dump e cabeçalhos HTTP.",
            icon = Icons.Filled.DataObject,
            accent = extra.statusInfo,
            onClick = onOpenPayloadLab,
        ),
        LabModuleEntry(
            id = "lab_dns",
            code = "DENSIDADE DNS",
            title = "Comparador Multi-Resolver",
            description = "11 tipos de registo (A, AAAA, MX, TXT, DMARC...) comparando Rede, Sistema, Cloudflare, Quad9 e Google DoH.",
            icon = Icons.Filled.Dns,
            accent = extra.statusGood,
            onClick = onOpenDnsDensity,
        ),
        LabModuleEntry(
            id = "lab_tls",
            code = "CONTRASTE TLS",
            title = "Auditoria TLS & X.509",
            description = "TLS 1.2/1.3, cadeia de certificados, SANs, validade, ALPN e indicadores estritos de confiança.",
            icon = Icons.Filled.Https,
            accent = extra.statusWarn,
            onClick = onOpenTlsContrast,
        ),
        LabModuleEntry(
            id = "lab_mtu",
            code = "ESTRUTURA.MTU",
            title = "Análise de MTU & PMTUD",
            description = "Leitura do MTU do sistema e probes progressivos TCP/UDP com transparência sobre limites do Android.",
            icon = Icons.Filled.Straighten,
            accent = extra.statusInfo,
            onClick = onOpenMtuAnalyzer,
        ),
        LabModuleEntry(
            id = "lab_ports",
            code = "ESTRUTURA",
            title = "Portas & Protocolos",
            description = "Tabela de referência TCP/UDP com teste autorizado e enciclopédia de 14 protocolos.",
            icon = Icons.Filled.Lan,
            accent = extra.statusGood,
            onClick = onOpenPortsProtocols,
        ),
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Laboratório de Rede",
                subtitle = "Ferramentas defensivas para diagnóstico em destinos autorizados",
                accent = MaterialTheme.colorScheme.primary,
            )
        }
        items(modules, key = { it.id }) { mod ->
            RaioXPanelCard(
                onClick = mod.onClick,
                borderColor = mod.accent.copy(alpha = 0.3f),
                modifier = Modifier.testTag(mod.id),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = mod.icon,
                        contentDescription = mod.title,
                        tint = mod.accent,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mod.code,
                            style = MaterialTheme.typography.labelSmall,
                            color = mod.accent,
                        )
                        Text(
                            text = mod.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = mod.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

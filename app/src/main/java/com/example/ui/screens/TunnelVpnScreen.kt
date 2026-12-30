package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.VpnProtocolType
import com.example.domain.model.VpnTunnelState
import com.example.ui.components.KeyValueRow
import com.example.ui.components.RaioXPanelCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalRaioXColors
import com.example.ui.viewmodel.VpnViewModel
import com.example.vpn.RaioXVpnService

@Composable
fun TunnelVpnScreen(
    viewModel: VpnViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val tunnelState by viewModel.tunnelState.collectAsStateWithLifecycle()
    val tunnelMsg by viewModel.tunnelStatusMessage.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val extra = LocalRaioXColors.current

    var showAddDialog by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            val name = uri.lastPathSegment?.substringAfterLast("/")?.substringBeforeLast(".") ?: "Perfil Importado"
            if (!content.isNullOrBlank()) {
                viewModel.importConfigText(content, name)
            }
        }
    }

    val vpnPrepareLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val intent = Intent(context, RaioXVpnService::class.java).apply {
                action = RaioXVpnService.ACTION_CHECK_LIFECYCLE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    if (uiState.qrBitmap != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissQr,
            title = { Text("QR Code: ${uiState.qrProfileName}") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        bitmap = uiState.qrBitmap!!.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_qr_code),
                        modifier = Modifier.size(210.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Exportação segura: chaves privadas não são incluídas automaticamente neste QR Code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extra.statusWarn,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissQr) { Text("Fechar") }
            },
        )
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var proto by remember { mutableStateOf(VpnProtocolType.WIREGUARD) }
        var host by remember { mutableStateOf("") }
        var port by remember { mutableStateOf("51820") }
        var address by remember { mutableStateOf("10.0.0.2/32") }
        var dns by remember { mutableStateOf("1.1.1.1") }
        var allowedIps by remember { mutableStateOf("0.0.0.0/0") }
        var pubKey by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Novo perfil VPN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VpnProtocolType.entries.forEach { p ->
                            FilterChip(
                                selected = proto == p,
                                onClick = {
                                    proto = p
                                    port = if (p == VpnProtocolType.WIREGUARD) "51820" else "1194"
                                },
                                label = { Text(if (p == VpnProtocolType.WIREGUARD) "WG" else if (p == VpnProtocolType.OPENVPN_UDP) "OVPN-U" else "OVPN-T", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome do perfil") }, singleLine = true)
                    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Endpoint (host/IP)") }, singleLine = true)
                    OutlinedTextField(value = port, onValueChange = { port = it.filter(Char::isDigit) }, label = { Text("Porta") }, singleLine = true)
                    if (proto == VpnProtocolType.WIREGUARD) {
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address CIDR") }, singleLine = true)
                        OutlinedTextField(value = dns, onValueChange = { dns = it }, label = { Text("DNS") }, singleLine = true)
                        OutlinedTextField(value = allowedIps, onValueChange = { allowedIps = it }, label = { Text("AllowedIPs") }, singleLine = true)
                        OutlinedTextField(value = pubKey, onValueChange = { pubKey = it }, label = { Text("PublicKey do servidor (opcional)") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addManualProfile(name, proto, host, port, address, dns, allowedIps, pubKey)
                    showAddDialog = false
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancelar") }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "TÚNEL // WireGuard & OpenVPN",
                subtitle = "Gestão de perfis, verificação de endpoint e Android VpnService",
                accent = extra.statusInfo,
            )
        }

        // Honest Android VpnService status panel
        item {
            RaioXPanelCard(borderColor = extra.statusInfo.copy(alpha = 0.4f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.VpnLock, contentDescription = null, tint = extra.statusInfo)
                        Text("Estado VpnService", style = MaterialTheme.typography.titleMedium)
                    }
                    StatusPill(
                        label = tunnelState.label,
                        color = when (tunnelState) {
                            VpnTunnelState.ACTIVE -> extra.statusGood
                            VpnTunnelState.PREPARED_NO_ENGINE -> extra.statusWarn
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        containerColor = extra.panelElevated,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(tunnelMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val prepare = VpnService.prepare(context)
                            if (prepare != null) {
                                vpnPrepareLauncher.launch(prepare)
                            } else {
                                val intent = Intent(context, RaioXVpnService::class.java).apply {
                                    action = RaioXVpnService.ACTION_CHECK_LIFECYCLE
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    context.startForegroundService(intent)
                                } else {
                                    context.startService(intent)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("prepare_vpn_button"),
                    ) {
                        Text("Preparar VpnService", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(context, RaioXVpnService::class.java).apply {
                                action = RaioXVpnService.ACTION_STOP
                            }
                            context.startService(intent)
                        },
                    ) {
                        Text("Parar", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Actions: Import .ovpn/.conf or Create Manual
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f).testTag("import_vpn_file_button"),
                ) {
                    Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importar .ovpn/.conf", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.weight(1f).testTag("add_vpn_profile_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Novo Perfil", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        uiState.message?.let { msg ->
            item {
                RaioXPanelCard(borderColor = extra.statusGood.copy(alpha = 0.5f)) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = extra.statusGood)
                }
            }
        }
        uiState.errorMessage?.let { err ->
            item {
                RaioXPanelCard(borderColor = extra.statusError) {
                    Text(err, style = MaterialTheme.typography.bodySmall, color = extra.statusError)
                }
            }
        }

        if (profiles.isEmpty()) {
            item {
                RaioXPanelCard {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        Icon(Icons.Filled.VpnKey, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Nenhum perfil VPN registado.", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Importe um ficheiro legítimo .conf (WireGuard) ou .ovpn (OpenVPN). Segredos são cifrados localmente com Android Keystore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(profiles, key = { it.id }) { profile ->
                RaioXPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.name, style = MaterialTheme.typography.titleMedium)
                            Text("${profile.protocol.label} • ${profile.endpointHost}:${profile.endpointPort}", style = MaterialTheme.typography.labelSmall, color = extra.statusInfo)
                        }
                        if (profile.hasEncryptedSecret) {
                            Icon(Icons.Filled.Lock, contentDescription = "Cifrado com Android Keystore", tint = extra.statusGood, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (profile.addressCidr.isNotBlank()) KeyValueRow("Address", profile.addressCidr)
                    if (profile.dnsServers.isNotBlank()) KeyValueRow("DNS", profile.dnsServers)
                    if (profile.publicKeyRedacted.isNotBlank()) KeyValueRow("PublicKey", profile.publicKeyRedacted)
                    profile.lastProbeNote?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = extra.statusWarn, modifier = Modifier.padding(top = 4.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { viewModel.probeEndpoint(profile) },
                            enabled = uiState.isProbingId != profile.id,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (uiState.isProbingId == profile.id) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Text("Testar Endpoint", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (profile.protocol == VpnProtocolType.WIREGUARD) {
                            IconButton(onClick = { viewModel.showQrForProfile(profile) }) {
                                Icon(Icons.Filled.QrCode2, contentDescription = stringResource(R.string.cd_qr_code), tint = extra.statusInfo)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteProfile(profile.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar perfil", tint = extra.statusError)
                        }
                    }
                }
            }
        }
    }
}

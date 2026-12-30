package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.domain.model.VpnTunnelState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android VpnService lifecycle wrapper for RAIO-X.
 *
 * IMPORTANT DEFENSIVE HONESTY RULE:
 * This service NEVER fabricates an active encrypted VPN tunnel.
 * Full WireGuard/OpenVPN packet encapsulation requires integrating the audited native
 * protocol engines (wireguard-android / ics-openvpn C++ JNI backend).
 * Until a real peer handshake succeeds, tunnelState remains PREPARED_NO_ENGINE or DISCONNECTED.
 */
class RaioXVpnService : VpnService() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                _tunnelState.value = VpnTunnelState.DISCONNECTED
                _statusMessage.value = "Serviço VPN parado pelo utilizador."
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            ACTION_CHECK_LIFECYCLE -> {
                val notification = buildNotification(
                    "Permissão VpnService verificada — motor nativo WireGuard/OpenVPN necessário para túnel real."
                )
                startForeground(NOTIFICATION_ID, notification)
                _tunnelState.value = VpnTunnelState.PREPARED_NO_ENGINE
                _statusMessage.value =
                    "Consentimento VpnService concedido e serviço preparado. Nenhum túnel real está activo porque os binários nativos WireGuard/OpenVPN não estão incluídos nesta compilação."
            }
        }
        return START_NOT_STICKY
    }

    override fun onRevoke() {
        _tunnelState.value = VpnTunnelState.DISCONNECTED
        _statusMessage.value = "Permissão VPN revogada pelo sistema Android."
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        if (_tunnelState.value != VpnTunnelState.DISCONNECTED) {
            _tunnelState.value = VpnTunnelState.DISCONNECTED
        }
        super.onDestroy()
    }

    private fun buildNotification(text: String): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_vpn_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_vpn_desc)
            }
            nm?.createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("RAIO-X Túnel")
            .setContentText(text)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "raiox_vpn_channel"
        const val NOTIFICATION_ID = 4041
        const val ACTION_CHECK_LIFECYCLE = "com.example.raiox.vpn.CHECK_LIFECYCLE"
        const val ACTION_STOP = "com.example.raiox.vpn.STOP"

        private val _tunnelState = MutableStateFlow(VpnTunnelState.DISCONNECTED)
        val tunnelState: StateFlow<VpnTunnelState> = _tunnelState.asStateFlow()

        private val _statusMessage = MutableStateFlow(
            "Desligado. Nenhum túnel VPN está activo."
        )
        val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()
    }
}

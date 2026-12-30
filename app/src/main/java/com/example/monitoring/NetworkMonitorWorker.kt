package com.example.monitoring

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.RaioXApplication
import kotlinx.coroutines.flow.first

/**
 * Battery-respecting WorkManager periodic worker.
 * Observes connectivity, transport, DNS, and local IP changes and records them in Room.
 */
class NetworkMonitorWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? RaioXApplication ?: return Result.failure()
        val container = app.container

        val settings = container.preferences.settingsFlow.first()
        if (!settings.monitoringEnabled) return Result.success()

        val snapshot = container.networkInfoProvider.captureSnapshot()
        val currentTransport = snapshot.transportType.label
        val currentDns = snapshot.activeDnsServers.joinToString(", ").ifBlank { "Nenhum" }
        val currentLocalIp = snapshot.localIpv4 ?: snapshot.localIpv6 ?: "N/D"

        if (settings.lastKnownTransport.isNotBlank() && settings.lastKnownTransport != currentTransport) {
            container.monitoringRepository.recordEvent(
                eventType = if (!snapshot.isConnected) "PERDA DE LIGAÇÃO" else "MUDANÇA DE REDE",
                previousValue = settings.lastKnownTransport,
                currentValue = currentTransport,
                detail = "Transição de transporte detectada pelo WorkManager.",
            )
        }
        if (settings.lastKnownDns.isNotBlank() && settings.lastKnownDns != currentDns) {
            container.monitoringRepository.recordEvent(
                eventType = "MUDANÇA DE DNS",
                previousValue = settings.lastKnownDns,
                currentValue = currentDns,
                detail = "Lista de servidores DNS da interface alterada.",
            )
        }
        if (settings.lastKnownLocalIp.isNotBlank() && settings.lastKnownLocalIp != currentLocalIp) {
            container.monitoringRepository.recordEvent(
                eventType = "MUDANÇA DE IP LOCAL",
                previousValue = settings.lastKnownLocalIp,
                currentValue = currentLocalIp,
                detail = "Novo endereço local atribuído à interface ${snapshot.interfaceName ?: "activa"}.",
            )
        }

        container.preferences.updateLastNetworkSignature(
            transport = currentTransport,
            dns = currentDns,
            localIp = currentLocalIp,
        )
        return Result.success()
    }
}

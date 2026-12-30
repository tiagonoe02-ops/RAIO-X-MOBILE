package com.example.data.repository

import com.example.data.local.CarrierBenchmarkDao
import com.example.data.local.CarrierBenchmarkEntity
import com.example.data.local.DiagnosticHistoryDao
import com.example.data.local.DiagnosticHistoryEntity
import com.example.data.local.MonitoringEventDao
import com.example.data.local.MonitoringEventEntity
import com.example.data.local.RadiografiaReportDao
import com.example.data.local.RadiografiaReportEntity
import com.example.data.local.VpnProfileDao
import com.example.data.local.VpnProfileEntity
import com.example.data.security.KeystoreSecretStore
import com.example.data.security.TargetValidator
import com.example.domain.model.MonitoringEvent
import com.example.domain.model.ParsedVpnConfig
import com.example.domain.model.RadiografiaReport
import com.example.domain.model.VpnProfile
import com.example.domain.model.VpnProtocolType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class HistoryRepository(
    private val dao: DiagnosticHistoryDao,
) {
    val allHistory: Flow<List<DiagnosticHistoryEntity>> = dao.observeAll()

    fun observeByType(type: String): Flow<List<DiagnosticHistoryEntity>> = dao.observeByType(type)

    suspend fun record(
        testType: String,
        target: String,
        protocol: String,
        resultSummary: String,
        latencyMs: Long?,
        status: String,
        notes: String = "",
        isDemo: Boolean = false,
    ): Long {
        return dao.insert(
            DiagnosticHistoryEntity(
                testType = testType,
                target = TargetValidator.redactSecrets(target),
                protocol = protocol,
                resultSummary = TargetValidator.redactSecrets(resultSummary),
                latencyMs = latencyMs,
                status = status,
                notes = TargetValidator.redactSecrets(notes),
                isDemo = isDemo,
            )
        )
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()
}

class VpnRepository(
    private val dao: VpnProfileDao,
    private val secretStore: KeystoreSecretStore,
) {
    val profiles: Flow<List<VpnProfile>> = dao.observeAll().map { entities ->
        entities.map { entity ->
            VpnProfile(
                id = entity.id,
                name = entity.name,
                protocol = runCatching { VpnProtocolType.valueOf(entity.protocol) }
                    .getOrDefault(VpnProtocolType.WIREGUARD),
                endpointHost = entity.endpointHost,
                endpointPort = entity.endpointPort,
                addressCidr = entity.addressCidr,
                dnsServers = entity.dnsServers,
                allowedIps = entity.allowedIps,
                publicKeyRedacted = entity.publicKeyRedacted,
                hasEncryptedSecret = entity.encryptedSecretBlob.isNotBlank(),
                lastProbeLatencyMs = entity.lastProbeLatencyMs,
                lastProbeReachable = entity.lastProbeReachable,
                lastProbeNote = entity.lastProbeNote,
                createdAtMs = entity.createdAtMs,
            )
        }
    }

    suspend fun saveParsedProfile(parsed: ParsedVpnConfig): Long {
        val encrypted = runCatching {
            secretStore.encrypt(parsed.sensitiveContent)
        }.getOrDefault("")

        return dao.insert(
            VpnProfileEntity(
                name = parsed.suggestedName.take(64),
                protocol = parsed.protocol.name,
                endpointHost = parsed.endpointHost,
                endpointPort = parsed.endpointPort,
                addressCidr = parsed.addressCidr,
                dnsServers = parsed.dnsServers,
                allowedIps = parsed.allowedIps,
                publicKeyRedacted = TargetValidator.redactKeyPreview(parsed.publicKey),
                encryptedSecretBlob = encrypted,
                lastProbeLatencyMs = null,
                lastProbeReachable = null,
                lastProbeNote = parsed.warnings.firstOrNull(),
            )
        )
    }

    suspend fun saveManualProfile(
        name: String,
        protocol: VpnProtocolType,
        endpointHost: String,
        endpointPort: Int,
        addressCidr: String,
        dnsServers: String,
        allowedIps: String,
        publicKey: String,
    ): Long {
        return dao.insert(
            VpnProfileEntity(
                name = name.ifBlank { "${protocol.label}-$endpointHost" }.take(64),
                protocol = protocol.name,
                endpointHost = endpointHost,
                endpointPort = endpointPort,
                addressCidr = addressCidr,
                dnsServers = dnsServers,
                allowedIps = allowedIps,
                publicKeyRedacted = TargetValidator.redactKeyPreview(publicKey),
                encryptedSecretBlob = "",
                lastProbeLatencyMs = null,
                lastProbeReachable = null,
                lastProbeNote = "Perfil manual sem chave privada importada.",
            )
        )
    }

    suspend fun updateProbe(id: Long, latencyMs: Long?, reachable: Boolean?, note: String?) {
        dao.updateProbeResult(id, latencyMs, reachable, note)
    }

    suspend fun deleteProfile(id: Long) = dao.deleteById(id)
}

class CarrierRepository(
    private val dao: CarrierBenchmarkDao,
) {
    val benchmarks: Flow<List<CarrierBenchmarkEntity>> = dao.observeAll()

    suspend fun saveBenchmark(entity: CarrierBenchmarkEntity): Long = dao.insert(entity)

    suspend fun clearAll() = dao.clearAll()
}

class MonitoringRepository(
    private val dao: MonitoringEventDao,
) {
    val events: Flow<List<MonitoringEvent>> = dao.observeAll().map { list ->
        list.map {
            MonitoringEvent(
                id = it.id,
                timestampMs = it.timestampMs,
                eventType = it.eventType,
                previousValue = it.previousValue,
                currentValue = it.currentValue,
                detail = it.detail,
            )
        }
    }

    suspend fun recordEvent(
        eventType: String,
        previousValue: String,
        currentValue: String,
        detail: String,
    ): Long {
        return dao.insert(
            MonitoringEventEntity(
                eventType = eventType,
                previousValue = previousValue,
                currentValue = currentValue,
                detail = detail,
            )
        )
    }

    suspend fun clearAll() = dao.clearAll()
}

class ReportRepository(
    private val dao: RadiografiaReportDao,
    private val json: Json,
) {
    val allReports: Flow<List<RadiografiaReport>> = dao.observeAll().map { entities ->
        entities.mapNotNull { entity ->
            runCatching {
                json.decodeFromString(RadiografiaReport.serializer(), entity.reportJson)
                    .copy(id = entity.id)
            }.getOrNull()
        }
    }

    suspend fun saveReport(report: RadiografiaReport): Long {
        val encoded = json.encodeToString(RadiografiaReport.serializer(), report)
        return dao.insert(
            RadiografiaReportEntity(
                createdAtMs = report.createdAtMs,
                totalScore = report.totalScore,
                summary = report.summary,
                transportType = report.snapshot.transportType.label,
                reportJson = encoded,
                isDemo = report.isDemo,
            )
        )
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()
}

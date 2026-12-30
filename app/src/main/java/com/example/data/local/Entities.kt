package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diagnostic_history")
data class DiagnosticHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val testType: String,
    val target: String,
    val protocol: String,
    val resultSummary: String,
    val latencyMs: Long?,
    val status: String,
    val notes: String,
    val isDemo: Boolean = false,
)

@Entity(tableName = "vpn_profiles")
data class VpnProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val protocol: String,
    val endpointHost: String,
    val endpointPort: Int,
    val addressCidr: String,
    val dnsServers: String,
    val allowedIps: String,
    val publicKeyRedacted: String,
    val encryptedSecretBlob: String,
    val lastProbeLatencyMs: Long?,
    val lastProbeReachable: Boolean?,
    val lastProbeNote: String?,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "carrier_benchmarks")
data class CarrierBenchmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val carrierId: String,
    val carrierName: String,
    val detectedOperator: String,
    val transportType: String,
    val downloadMbps: Double?,
    val uploadMbps: Double?,
    val pingMs: Double?,
    val jitterMs: Double?,
    val packetLossPct: Double?,
    val dnsLatencyMs: Long?,
    val stabilityLabel: String,
    val isDemo: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "monitoring_events")
data class MonitoringEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val eventType: String,
    val previousValue: String,
    val currentValue: String,
    val detail: String,
)

@Entity(tableName = "radiografia_reports")
data class RadiografiaReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val totalScore: Int,
    val summary: String,
    val transportType: String,
    val reportJson: String,
    val isDemo: Boolean = false,
)

package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DiagnosticHistoryDao {
    @Query("SELECT * FROM diagnostic_history ORDER BY timestampMs DESC LIMIT 300")
    fun observeAll(): Flow<List<DiagnosticHistoryEntity>>

    @Query("SELECT * FROM diagnostic_history WHERE testType = :type ORDER BY timestampMs DESC LIMIT 150")
    fun observeByType(type: String): Flow<List<DiagnosticHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DiagnosticHistoryEntity): Long

    @Query("DELETE FROM diagnostic_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM diagnostic_history")
    suspend fun clearAll()
}

@Dao
interface VpnProfileDao {
    @Query("SELECT * FROM vpn_profiles ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<VpnProfileEntity>>

    @Query("SELECT * FROM vpn_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VpnProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: VpnProfileEntity): Long

    @Query(
        "UPDATE vpn_profiles SET lastProbeLatencyMs = :latencyMs, lastProbeReachable = :reachable, lastProbeNote = :note WHERE id = :id"
    )
    suspend fun updateProbeResult(id: Long, latencyMs: Long?, reachable: Boolean?, note: String?)

    @Query("DELETE FROM vpn_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CarrierBenchmarkDao {
    @Query("SELECT * FROM carrier_benchmarks ORDER BY timestampMs DESC LIMIT 200")
    fun observeAll(): Flow<List<CarrierBenchmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CarrierBenchmarkEntity): Long

    @Query("DELETE FROM carrier_benchmarks")
    suspend fun clearAll()
}

@Dao
interface MonitoringEventDao {
    @Query("SELECT * FROM monitoring_events ORDER BY timestampMs DESC LIMIT 200")
    fun observeAll(): Flow<List<MonitoringEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MonitoringEventEntity): Long

    @Query("DELETE FROM monitoring_events")
    suspend fun clearAll()
}

@Dao
interface RadiografiaReportDao {
    @Query("SELECT * FROM radiografia_reports ORDER BY createdAtMs DESC LIMIT 100")
    fun observeAll(): Flow<List<RadiografiaReportEntity>>

    @Query("SELECT * FROM radiografia_reports WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RadiografiaReportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RadiografiaReportEntity): Long

    @Query("DELETE FROM radiografia_reports WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM radiografia_reports")
    suspend fun clearAll()
}

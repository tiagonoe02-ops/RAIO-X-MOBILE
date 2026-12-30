package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DiagnosticHistoryEntity::class,
        VpnProfileEntity::class,
        CarrierBenchmarkEntity::class,
        MonitoringEventEntity::class,
        RadiografiaReportEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class RaioXDatabase : RoomDatabase() {
    abstract fun diagnosticHistoryDao(): DiagnosticHistoryDao
    abstract fun vpnProfileDao(): VpnProfileDao
    abstract fun carrierBenchmarkDao(): CarrierBenchmarkDao
    abstract fun monitoringEventDao(): MonitoringEventDao
    abstract fun radiografiaReportDao(): RadiografiaReportDao

    companion object {
        fun build(context: Context): RaioXDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                RaioXDatabase::class.java,
                "raiox_diagnostics.db",
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}

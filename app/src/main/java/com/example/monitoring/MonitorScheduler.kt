package com.example.monitoring

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object MonitorScheduler {
    private const val UNIQUE_WORK_NAME = "raiox_periodic_network_monitor"

    fun schedule(context: Context, intervalMinutes: Int) {
        val safeMinutes = intervalMinutes.coerceIn(15, 720).toLong()
        val request = PeriodicWorkRequestBuilder<NetworkMonitorWorker>(safeMinutes, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}

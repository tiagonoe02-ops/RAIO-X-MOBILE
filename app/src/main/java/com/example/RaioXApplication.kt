package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.di.AppContainer

class RaioXApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val monitorChannel = NotificationChannel(
                "raiox_monitor_channel",
                getString(R.string.notification_channel_monitor_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_monitor_desc)
            }
            val vpnChannel = NotificationChannel(
                "raiox_vpn_channel",
                getString(R.string.notification_channel_vpn_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_vpn_desc)
            }
            nm.createNotificationChannel(monitorChannel)
            nm.createNotificationChannel(vpnChannel)
        }
    }
}

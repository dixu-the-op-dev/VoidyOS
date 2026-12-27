package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.data.db.LauncherDatabase

class XOSLauncherApp : Application() {

    lateinit var database: LauncherDatabase
        private set

    override fun onCreate() {
        com.xos20.launcher.perf.XosFrameMetricsTracker.markProcessStart()
        super.onCreate()
        instance = this
        com.xos20.launcher.perf.XosBugSweep.install(this)
        com.xos20.launcher.perf.XosBugSweep.trackForLeaks("app", this)
        database = LauncherDatabase.getDatabase(this)
        createNotificationChannels()
        com.xos20.launcher.XosChargingController.ensureStarted(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Joy Connect Local Sharing Channel
            val joyChannel = NotificationChannel(
                CHANNEL_JOY_CONNECT,
                "Joy Connect Sharing",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active local transfer session with iPhone or nearby Android devices"
            }

            notificationManager.createNotificationChannel(joyChannel)
        }
    }

    companion object {
        const val CHANNEL_JOY_CONNECT = "xos_joy_connect"

        lateinit var instance: XOSLauncherApp
            private set
    }
}

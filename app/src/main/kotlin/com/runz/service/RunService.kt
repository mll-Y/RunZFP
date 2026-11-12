package com.runz.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * The location foreground service: a task with a permanent notification that Android keeps alive,
 * so the run goes on with the screen off (NFR-04). A stub for now: it shows the notification and nothing else.
 *
 * Rules from the Sprint 1 research (gps-language-skeleton.md, section 1):
 * - Its type is "location" (manifest), or startForeground() throws on Android 14 and newer.
 * - Location permission must be granted BEFORE start(), or Android throws a SecurityException.
 * - Started while the app is on screen (the runner taps Start), so no "all the time" location permission is needed.
 * - The notification permission isn't needed to start it.
 *
 * TODO(Raf): call start() from RunController.start() after the permission flow (FR-19), stop() at Stop (NFR-05),
 *  and move the LocationSource into the service so fixes keep coming with the screen off.
 */
class RunService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        // Notification channels exist from Android 8.0 (API 26), the app's minimum, so no version check is needed.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Run in progress", NotificationManager.IMPORTANCE_LOW),
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RunZ")
            .setContentText("Run in progress")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()
        // Service types exist from Android 10 (API 29). On Android 8 and 9 a foreground service has no type.
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL_ID = "run"
        private const val NOTIFICATION_ID = 1

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, RunService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RunService::class.java))
        }
    }
}

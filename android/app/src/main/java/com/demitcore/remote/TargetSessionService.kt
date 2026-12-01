package com.demitcore.remote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder

class TargetSessionService : Service() {
    companion object {
        const val CHANNEL = "target_session"
        const val NOTIFICATION_ID = 41
    }
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, "Target session", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Visible notice while a target pairing session is active"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val note = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("Demit Core Target session")
                .setContentText("Pairing session is active. Screen sharing/control are not enabled.")
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("Demit Core Target session")
                .setContentText("Pairing session active")
                .setOngoing(true)
                .build()
        }
        startForeground(NOTIFICATION_ID, note)
        return START_NOT_STICKY
    }
    override fun onBind(intent: Intent?): IBinder? = null
}

package com.sira.loupe.ui.player

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

/**
 * Shows the notification of a video that plays outside Loupe, and tells Android not to stop it:
 * without a service like this, playing on after a pause is refused there.
 */
class PlaybackService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = latest
        if (notification == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        // Android insists on this once asked for, even if the video is gone by now.
        startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        running = this
        if (!isWanted) end()
        return START_NOT_STICKY
    }

    private fun end() {
        // Shown again before Android has ended this one, it needs a new start.
        running = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (running === this) running = null
        super.onDestroy()
    }

    companion object {
        private const val ID = 1
        private var latest: Notification? = null
        private var isWanted = false
        private var isAskedFor = false

        // Set only between a start and onDestroy.
        @SuppressLint("StaticFieldLeak")
        private var running: PlaybackService? = null

        // Media notifications need no permission: Android exempts them.
        @SuppressLint("NotificationPermission", "MissingPermission")
        fun show(context: Context, notification: Notification) {
            latest = notification
            isWanted = true
            if (running == null && !isAskedFor) {
                isAskedFor = true
                try {
                    context.startForegroundService(Intent(context, PlaybackService::class.java))
                    return
                } catch (_: IllegalStateException) {
                    // Refused from the background; the notification alone still works.
                }
            }
            context.getSystemService(NotificationManager::class.java).notify(ID, notification)
        }

        fun hide(context: Context) {
            isWanted = false
            isAskedFor = false
            running?.end()
            context.getSystemService(NotificationManager::class.java).cancel(ID)
        }
    }
}

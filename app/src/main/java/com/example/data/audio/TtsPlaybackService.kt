package com.example.data.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

/**
 * Foreground media-playback notification service keeping TTS audio reading alive
 * with Play/Pause, Next, Previous, and Stop controls when the screen is off or backgrounded.
 */
class TtsPlaybackService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> {
                onToggleCallback?.invoke()
                return START_NOT_STICKY
            }
            ACTION_NEXT -> {
                onNextCallback?.invoke()
                return START_NOT_STICKY
            }
            ACTION_PREV -> {
                onPrevCallback?.invoke()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                onStopCallback?.invoke()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { getString(R.string.app_name) }
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE).orEmpty()
        val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true

        val notification = buildNotification(title, subtitle, isPlaying)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager?.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.tts_notification_channel),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.tts_notification_channel_desc)
                    setShowBadge(false)
                }
                manager?.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(title: String, subtitle: String, isPlaying: Boolean): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionPending(action: String, code: Int): PendingIntent {
            val i = Intent(this, TtsPlaybackService::class.java).setAction(action)
            return PendingIntent.getService(
                this,
                code,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val toggleLabel = if (isPlaying) getString(R.string.tts_action_pause) else getString(R.string.tts_action_play)
        val toggleIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle.ifBlank { getString(R.string.tts_notification_playing) })
            .setContentIntent(contentPending)
            .setOngoing(isPlaying)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, getString(R.string.tts_action_prev), actionPending(ACTION_PREV, 1))
            .addAction(toggleIcon, toggleLabel, actionPending(ACTION_TOGGLE, 2))
            .addAction(android.R.drawable.ic_media_next, getString(R.string.tts_action_next), actionPending(ACTION_NEXT, 3))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.tts_action_stop), actionPending(ACTION_STOP, 4))
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "tts_playback_channel"
        private const val NOTIFICATION_ID = 4207
        private const val ACTION_TOGGLE = "com.example.tts.TOGGLE"
        private const val ACTION_NEXT = "com.example.tts.NEXT"
        private const val ACTION_PREV = "com.example.tts.PREV"
        private const val ACTION_STOP = "com.example.tts.STOP"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"

        @Volatile var onToggleCallback: (() -> Unit)? = null
        @Volatile var onNextCallback: (() -> Unit)? = null
        @Volatile var onPrevCallback: (() -> Unit)? = null
        @Volatile var onStopCallback: (() -> Unit)? = null

        fun startOrUpdate(context: Context, title: String, subtitle: String, isPlaying: Boolean) {
            val intent = Intent(context, TtsPlaybackService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, TtsPlaybackService::class.java))
            }
        }
    }
}

package com.topikvideo.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.topikvideo.app.MainActivity
import com.topikvideo.app.R
import com.topikvideo.app.di.AppGraph
import kotlinx.coroutines.launch

/**
 * Foreground-сервис на время просмотра: удерживает локальный HTTP-сервер
 * (127.0.0.1:8090) и torrent-движок. После остановки освобождает потоки
 * и очищает временный кэш.
 */
class TorrentForegroundService : Service() {

    private var cleaned = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "onCreate")
        createChannel()
        // Становимся foreground сразу при создании: система даёт всего ~5 c на вызов
        // startForeground() после startForegroundService(), иначе убивает процесс.
        startForegroundCompat()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "onStartCommand action=${intent?.action} startId=$startId")
        // Сначала становимся foreground: система требует startForeground() вскоре
        // после startForegroundService(), даже если пришла команда остановки.
        startForegroundCompat()
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Log.i(TAG, "onTaskRemoved")
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        Log.i(TAG, "onDestroy")
        cleanupOnce()
        super.onDestroy()
    }

    private fun cleanupOnce() {
        if (cleaned) return
        cleaned = true
        AppGraph.appScope.launch { AppGraph.sessions.shutdown() }
    }

    private fun startForegroundCompat() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), type)
            Log.i(TAG, "startForeground OK")
        } catch (error: Exception) {
            Log.e(TAG, "startForeground failed", error)
            throw error
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TorrentForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Воспроизведение: локальный поток активен")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_media_pause, "Остановить", stopIntent)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Воспроизведение",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Удержание локального потока во время просмотра"
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "TopikSvc"
        private const val CHANNEL_ID = "topik_playback"
        private const val NOTIFICATION_ID = 8090
        private const val ACTION_START = "com.topikvideo.app.action.START_STREAM"
        private const val ACTION_STOP = "com.topikvideo.app.action.STOP_STREAM"

        fun start(context: Context) {
            Log.i(TAG, "start() requested")
            val intent = Intent(context, TorrentForegroundService::class.java)
                .setAction(ACTION_START)
            // Android 12+ может запретить запуск из фона — воспроизведение при этом продолжается.
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (error: Exception) {
                Log.e(TAG, "Не удалось запустить сервис", error)
            }
        }

        fun stop(context: Context) {
            Log.i(TAG, "stop() requested")
            context.stopService(Intent(context, TorrentForegroundService::class.java))
        }
    }
}

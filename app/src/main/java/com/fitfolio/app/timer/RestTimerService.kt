package com.fitfolio.app.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.fitfolio.app.MainActivity
import com.fitfolio.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Shared timer state. The service owns it; the screen only reads it, so it survives tab switches and backgrounding. */
object RestTimer {
    data class Running(val endAtMillis: Long, val totalSeconds: Int)

    private val _state = MutableStateFlow<Running?>(null)
    val state: StateFlow<Running?> = _state

    internal fun set(value: Running?) {
        _state.value = value
    }

    fun start(context: Context, seconds: Int) {
        val i = Intent(context, RestTimerService::class.java)
            .setAction(RestTimerService.ACTION_START)
            .putExtra(RestTimerService.EXTRA_SECONDS, seconds)
        ContextCompat.startForegroundService(context, i)
    }

    fun stop(context: Context) {
        if (_state.value == null) return
        context.startService(Intent(context, RestTimerService::class.java).setAction(RestTimerService.ACTION_STOP))
    }
}

class RestTimerService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private val finish = Runnable { onFinished() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> begin(intent.getIntExtra(EXTRA_SECONDS, 90).coerceIn(5, 600))
            ACTION_STOP -> end()
            else -> end()
        }
        return START_NOT_STICKY
    }

    private fun begin(seconds: Int) {
        handler.removeCallbacks(finish)
        val endAt = System.currentTimeMillis() + seconds * 1000L
        RestTimer.set(RestTimer.Running(endAt, seconds))
        ensureChannels()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID_RUNNING, runningNotification(endAt), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID_RUNNING, runningNotification(endAt))
        }
        // Keep the CPU awake for the countdown only, so the alert is on time with the screen off.
        releaseWakeLock()
        wakeLock = getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "fitfolio:rest")
            ?.apply { acquire(seconds * 1000L + 10_000L) }
        handler.postDelayed(finish, seconds * 1000L)
    }

    private fun onFinished() {
        val vibrator = getSystemService(Vibrator::class.java)
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 600), -1))
        runCatching {
            RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play()
        }
        getSystemService(NotificationManager::class.java)?.notify(
            ID_DONE,
            NotificationCompat.Builder(this, CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Rest over")
                .setContentText("Time for your next set.")
                .setContentIntent(openApp())
                .setAutoCancel(true)
                .setTimeoutAfter(60_000)
                .build()
        )
        end()
    }

    private fun end() {
        handler.removeCallbacks(finish)
        RestTimer.set(null)
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(finish)
        RestTimer.set(null)
        releaseWakeLock()
        super.onDestroy()
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun runningNotification(endAt: Long): Notification =
        NotificationCompat.Builder(this, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Resting")
            .setContentText("Next set when the timer ends")
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(endAt)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .addAction(0, "Stop", PendingIntent.getService(
                this, 1, Intent(this, RestTimerService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ))
            .build()

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun ensureChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RUNNING, "Rest timer", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, "Rest timer finished", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    companion object {
        const val ACTION_START = "com.fitfolio.app.timer.START"
        const val ACTION_STOP = "com.fitfolio.app.timer.STOP"
        const val EXTRA_SECONDS = "seconds"
        private const val CHANNEL_RUNNING = "rest_timer"
        private const val CHANNEL_DONE = "rest_timer_done"
        private const val ID_RUNNING = 10
        private const val ID_DONE = 11
    }
}

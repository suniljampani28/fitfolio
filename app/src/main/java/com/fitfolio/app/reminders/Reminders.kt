package com.fitfolio.app.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.fitfolio.app.MainActivity
import com.fitfolio.app.R
import com.fitfolio.app.bca.BcaStore
import com.fitfolio.app.gym.DayKind
import com.fitfolio.app.gym.GymStore
import com.fitfolio.app.gym.PlanEngine
import com.fitfolio.app.profile.ProfileStore
import com.fitfolio.app.settings.AppSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object Reminders {
    private const val CHANNEL = "daily"
    private const val REQUEST_ALARM = 1001
    private const val ID_WORKOUT = 1
    private const val ID_BODY = 2
    const val BODY_INTERVAL_DAYS = 15L

    fun schedule(context: Context) {
        val settings = AppSettings(context)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        if (!settings.remindersEnabled) {
            am.cancel(alarmIntent(context))
            return
        }
        var next = LocalDateTime.now().withHour(settings.reminderHour).withMinute(settings.reminderMinute).withSecond(0).withNano(0)
        if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarmIntent(context))
    }

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, REQUEST_ALARM, Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun canNotify(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Sends the workout and body-report notifications that apply today. */
    fun notifyNow(context: Context) {
        if (!canNotify(context)) return
        val today = LocalDate.now()
        val gym = GymStore(context)
        val engine = PlanEngine.forProfile(ProfileStore(context).load())
        val status = engine.statusFor(today, gym.completions(), gym.skippedDate() == today)
        if (status.kind == DayKind.TRAINING) {
            post(context, ID_WORKOUT, "Time to train", "Today: ${status.session.type.title}. Check in and log your sets.")
        }
        val last = BcaStore(context).readings().lastOrNull()?.date
        if (last != null && ChronoUnit.DAYS.between(last, today) >= BODY_INTERVAL_DAYS) {
            post(context, ID_BODY, "Body report due", "It has been over $BODY_INTERVAL_DAYS days since your last InBody report.")
        }
    }

    private fun post(context: Context, id: Int, title: String, text: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Daily reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, id, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(id, n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Reminders.notifyNow(context)
        Reminders.schedule(context) // set tomorrow's alarm
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) Reminders.schedule(context)
    }
}

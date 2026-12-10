package com.wgxy.kb

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

object Reminders {
    private const val SP = "reminders"
    const val CHANNEL = "class_reminder"
    const val DEFAULT_LEAD = 10

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE)

    /** 提前多少分钟提醒（用户可改） */
    fun leadMinutes(ctx: Context): Int = prefs(ctx).getInt("lead_minutes", DEFAULT_LEAD)

    fun setLeadMinutes(ctx: Context, minutes: Int) {
        prefs(ctx).edit().putInt("lead_minutes", minutes).apply()
    }

    fun allKeys(ctx: Context): Map<String, Boolean> =
        prefs(ctx).all.mapNotNull { (k, v) -> if (v is Boolean) k to v else null }.toMap()

    fun key(date: String, c: CourseItem) = "$date|${c.name}|${c.startTime}"

    fun isOn(ctx: Context, key: String) = prefs(ctx).getBoolean(key, false)

    fun setOn(ctx: Context, key: String, on: Boolean) {
        prefs(ctx).edit().putBoolean(key, on).apply()
    }

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "上课提醒", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "上课前提醒"
            ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
        }
    }

    fun schedule(ctx: Context, key: String, atMillis: Long, title: String, text: String) {
        ensureChannel(ctx)
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(ctx, key, title, text)
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            }
        } catch (e: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }

    fun cancel(ctx: Context, key: String) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pending(ctx, key, "", ""))
    }

    private fun pending(ctx: Context, key: String, title: String, text: String): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).apply {
            action = key
            putExtra("title", title)
            putExtra("text", text)
            putExtra("key", key)
        }
        return PendingIntent.getBroadcast(
            ctx, key.hashCode(), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "上课提醒"
        val text = intent.getStringExtra("text") ?: ""
        val key = intent.getStringExtra("key") ?: ""
        if (key.isNotEmpty()) Reminders.setOn(context, key, false)
        Reminders.ensureChannel(context)
        val n = NotificationCompat.Builder(context, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_bell_on)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(key.hashCode(), n) }
    }
}

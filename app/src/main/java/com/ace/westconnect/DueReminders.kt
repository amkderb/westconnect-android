package com.ace.westconnect

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DueReminders {
    const val CHANNEL_ID = "due_work"
    const val ACTION_DUE = "com.ace.westconnect.action.DUE_ALARM"
    private const val PREFS = "westconnect_prefs"
    private const val KEY_ENABLED = "due_reminders"
    private const val KEY_IDS = "reminder_post_ids"

    fun isEnabled(ctx: Context): Boolean {
        return try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)
        } catch (e: Exception) {
            true
        }
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, on).apply()
        } catch (e: Exception) {
        }
    }

    fun ensureChannel(ctx: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID, "Due work", NotificationManager.IMPORTANCE_DEFAULT
                    )
                    ch.description = "Homework reminders"
                    nm.createNotificationChannel(ch)
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun requestCode(postId: String, kind: Int): Int = postId.hashCode() * 2 + kind

    private fun pending(ctx: Context, postId: String, body: String, kind: Int): PendingIntent {
        val intent = Intent(ctx, DueReceiver::class.java)
            .setAction(ACTION_DUE)
            .putExtra("post_id", postId)
            .putExtra("body", body)
            .putExtra("kind", kind)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(ctx, requestCode(postId, kind), intent, flags)
    }

    private fun setAlarm(ctx: Context, am: AlarmManager, pi: PendingIntent, at: Long) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: Exception) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } catch (e2: Exception) {
            }
        }
    }

    fun schedule(ctx: Context, post: Post) {
        try {
            if (!isEnabled(ctx)) return
            if (post.myDone) {
                cancel(ctx, post.id)
                return
            }
            val due = post.due
            val time = post.dueTime
            if (due == null || due.isEmpty() || time == null || time.isEmpty()) return
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.UK)
            fmt.isLenient = false
            val parsed = try {
                fmt.parse(due + " " + time)
            } catch (e: Exception) {
                null
            }
            if (parsed == null) return
            val cal = Calendar.getInstance()
            cal.time = parsed
            val dueMs = cal.timeInMillis
            val now = System.currentTimeMillis()
            val week = 7L * 24L * 60L * 60L * 1000L
            if (dueMs < now - 60000L || dueMs > now + week) {
                cancel(ctx, post.id)
                return
            }
            ensureChannel(ctx)
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val body = post.body
            if (dueMs > now + 5000L) {
                setAlarm(ctx, am, pending(ctx, post.id, body, 0), dueMs)
            }
            val early = dueMs - 60L * 60L * 1000L
            if (early > now + 5000L) {
                setAlarm(ctx, am, pending(ctx, post.id, body, 1), early)
            }
            rememberId(ctx, post.id)
        } catch (e: Exception) {
        }
    }

    fun cancel(ctx: Context, postId: String) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pending(ctx, postId, "", 0))
            am.cancel(pending(ctx, postId, "", 1))
            forgetId(ctx, postId)
        } catch (e: Exception) {
        }
    }

    fun cancelAll(ctx: Context) {
        try {
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val ids = (prefs.getStringSet(KEY_IDS, emptySet<String>()) ?: emptySet<String>()).toList()
            for (id in ids) cancel(ctx, id)
        } catch (e: Exception) {
        }
    }

    fun rescheduleAll(ctx: Context, posts: List<Post>) {
        try {
            if (!isEnabled(ctx)) return
            ensureChannel(ctx)
            for (p in posts) {
                if (p.myDone) cancel(ctx, p.id) else schedule(ctx, p)
            }
        } catch (e: Exception) {
        }
    }

    private fun rememberId(ctx: Context, id: String) {
        try {
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val cur = (prefs.getStringSet(KEY_IDS, emptySet<String>()) ?: emptySet<String>()).toMutableSet()
            if (cur.add(id)) prefs.edit().putStringSet(KEY_IDS, cur).apply()
        } catch (e: Exception) {
        }
    }

    private fun forgetId(ctx: Context, id: String) {
        try {
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val cur = (prefs.getStringSet(KEY_IDS, emptySet<String>()) ?: emptySet<String>()).toMutableSet()
            if (cur.remove(id)) prefs.edit().putStringSet(KEY_IDS, cur).apply()
        } catch (e: Exception) {
        }
    }
}

class DueReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        try {
            if (intent == null) return
            if (!DueReminders.isEnabled(context)) return
            if (QuietHours.isQuietNow(context)) return
            val postId = intent.getStringExtra("post_id") ?: return
            val body = intent.getStringExtra("body") ?: ""
            val kind = intent.getIntExtra("kind", 0)
            val snippet = if (body.length > 60) body.substring(0, 60) else body
            val text = "Homework due: " + snippet
            DueReminders.ensureChannel(context)
            val tap = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(context, DueReminders.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("WestConnect")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(tap)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            val nm = NotificationManagerCompat.from(context)
            if (nm.areNotificationsEnabled()) {
                nm.notify(postId.hashCode() * 2 + kind, builder.build())
            }
        } catch (e: Exception) {
        }
    }
}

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

object NewPostAlerts {
    const val CHANNEL_ID = "westconnect_posts"
    const val ACTION_CHECK = "com.ace.westconnect.action.NEW_POST_CHECK"
    private const val PREFS = "westconnect_prefs"
    private const val KEY_ENABLED = "new_post_alerts"
    private const val KEY_LAST_NOTIFIED = "new_post_last_notified"
    private const val KEY_CLASS = "member_class"
    const val KEY_INTERVAL_MIN = "newpost_interval_min"
    const val DEFAULT_INTERVAL_MIN = 30
    val INTERVAL_OPTIONS = listOf(30, 15, 10, 5, 2)

    fun intervalMin(ctx: Context): Int {
        return try {
            val v = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_INTERVAL_MIN, DEFAULT_INTERVAL_MIN)
            if (v in INTERVAL_OPTIONS) v else DEFAULT_INTERVAL_MIN
        } catch (e: Exception) {
            DEFAULT_INTERVAL_MIN
        }
    }

    fun setIntervalMin(ctx: Context, mins: Int) {
        val v = if (mins in INTERVAL_OPTIONS) mins else DEFAULT_INTERVAL_MIN
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_INTERVAL_MIN, v).apply()
        } catch (e: Exception) {
        }
        if (isEnabled(ctx)) schedule(ctx)
    }

    fun isEnabled(ctx: Context): Boolean {
        return try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)
        } catch (e: Exception) {
            false
        }
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, on).apply()
        } catch (e: Exception) {
        }
        if (on) schedule(ctx) else cancel(ctx)
    }

    fun ensureChannel(ctx: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID, "WestConnect", NotificationManager.IMPORTANCE_DEFAULT
                    )
                    ch.description = "New posts on your boards"
                    nm.createNotificationChannel(ch)
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun pending(ctx: Context): PendingIntent {
        val intent = Intent(ctx, NewPostReceiver::class.java).setAction(ACTION_CHECK)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(ctx, 4207, intent, flags)
    }

    fun schedule(ctx: Context) {
        try {
            if (!isEnabled(ctx)) return
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = pending(ctx)
            am.cancel(pi)
            val interval = intervalMin(ctx).toLong() * 60L * 1000L
            val first = System.currentTimeMillis() + interval
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, first, pi)
        } catch (e: Exception) {
        }
    }

    fun cancel(ctx: Context) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pending(ctx))
        } catch (e: Exception) {
        }
    }

    fun onSignedIn(ctx: Context) {
        if (isEnabled(ctx)) schedule(ctx)
    }

    fun seenMarker(ctx: Context, board: String): String? {
        return try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("seen_board_" + board, null)
        } catch (e: Exception) {
            null
        }
    }
}

class NewPostReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        Thread {
            try {
                checkNow(context)
            } catch (e: Exception) {
            } finally {
                try {
                    NewPostAlerts.schedule(context)
                } catch (e: Exception) {
                }
                try {
                    pending.finish()
                } catch (e: Exception) {
                }
            }
        }.start()
    }

    private fun checkNow(context: Context) {
        if (!NewPostAlerts.isEnabled(context)) return
        if (!Wc.restoreSession(context)) return
        val prefs = context.getSharedPreferences("westconnect_prefs", Context.MODE_PRIVATE)
        val klass = prefs.getString("member_class", "") ?: ""
        if (klass.isEmpty()) return

        val posts = try {
            Wc.posts(klass, null)
        } catch (e: Exception) {
            try {
                if (Wc.refreshSession(context)) Wc.posts(klass, null) else emptyList()
            } catch (e2: Exception) {
                emptyList()
            }
        }
        var newest: Post? = null
        for (p in posts) {
            if (p.created.isEmpty()) continue
            val seen = NewPostAlerts.seenMarker(context, p.board) ?: continue
            if (p.created > seen) {
                val cur = newest
                if (cur == null || p.created > cur.created) newest = p
            }
        }
        val hit = newest
        if (hit != null) {
            if (prefs.getString("new_post_last_notified", null) != hit.id && !QuietHours.isQuietNow(context)) {
                NewPostAlerts.ensureChannel(context)
                val body = hit.body
                val snippet = if (body.length > 60) body.substring(0, 60) else body
                val text = "New on WestConnect: " + hit.author + ": " + snippet
                val tap = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val builder = NotificationCompat.Builder(context, NewPostAlerts.CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("WestConnect")
                    .setContentText(text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    .setAutoCancel(true)
                    .setContentIntent(tap)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                val nm = NotificationManagerCompat.from(context)
                if (nm.areNotificationsEnabled()) {
                    nm.notify(9001, builder.build())
                    prefs.edit().putString("new_post_last_notified", hit.id).apply()
                }
            }
        }
        try {
            SubjectAlerts.checkAndNotify(context, klass)
        } catch (e: Exception) {
        }
    }
}

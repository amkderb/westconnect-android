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
import org.json.JSONObject
import java.time.Instant

object NewPostAlerts {
    const val CHANNEL_ID = "westconnect_posts"
    const val ACTION_CHECK = "com.ace.westconnect.action.NEW_POST_CHECK"
    private const val PREFS = "westconnect_prefs"
    private const val KEY_ENABLED = "new_post_alerts"
    private const val KEY_LAST_NOTIFIED = "new_post_last_notified"
    private const val KEY_CLASS = "member_class"
    const val KEY_DM_LAST_CHECK = "dm_last_check_ms"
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
        try {
            WcBadge.clear(ctx)
        } catch (e: Exception) {
        }
    }

    fun onSignedIn(ctx: Context) {
        if (isEnabled(ctx)) schedule(ctx)
        WcBadge.refreshFromLocalAsync(ctx)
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

    private fun isoMillis(iso: String): Long {
        if (iso.isEmpty()) return 0L
        return try {
            Instant.parse(iso).toEpochMilli()
        } catch (e: Exception) {
            0L
        }
    }

    private fun fetchPosts(context: Context, klass: String): List<Post> {
        return try {
            Wc.posts(klass, null)
        } catch (e: Exception) {
            try {
                if (Wc.refreshSession(context)) Wc.posts(klass, null) else emptyList()
            } catch (e2: Exception) {
                emptyList()
            }
        }
    }

    private fun fetchSubjects(context: Context, klass: String): List<Subject> {
        return try {
            SubjectsApi.subjects(klass)
        } catch (e: Exception) {
            try {
                if (Wc.refreshSession(context)) SubjectsApi.subjects(klass) else emptyList()
            } catch (e2: Exception) {
                emptyList()
            }
        }
    }

    private fun fetchLastMessages(context: Context, ids: List<String>): Map<String, DmMessage> {
        if (ids.isEmpty()) return emptyMap()
        return try {
            DmApi.lastMessages(ids)
        } catch (e: Exception) {
            try {
                if (Wc.refreshSession(context)) DmApi.lastMessages(ids) else emptyMap()
            } catch (e2: Exception) {
                emptyMap()
            }
        }
    }

    private fun notifyDm(context: Context, from: String, subjectName: String, msg: DmMessage, subjectId: String) {
        try {
            SubjectAlerts.ensureChannel(context)
            val body = msg.body.replace("\n", " ").trim()
            val snippet = if (body.length > 50) body.take(50) else body
            val line = if (snippet.isEmpty()) subjectName else subjectName + ": " + snippet
            val tap = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(context, SubjectAlerts.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle("New message from " + from)
                .setContentText(line)
                .setStyle(NotificationCompat.BigTextStyle().bigText(line))
                .setAutoCancel(true)
                .setContentIntent(tap)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            val nm = NotificationManagerCompat.from(context)
            if (nm.areNotificationsEnabled()) {
                val nid = 9100 + ((subjectId.hashCode() and 0x7fffffff) % 700)
                nm.notify(nid, builder.build())
            }
        } catch (e: Exception) {
        }
    }

    private fun checkNow(context: Context) {
        if (!NewPostAlerts.isEnabled(context)) return
        if (!Wc.restoreSession(context)) return
        val prefs = context.getSharedPreferences("westconnect_prefs", Context.MODE_PRIVATE)
        val klass = prefs.getString("member_class", "") ?: ""
        if (klass.isEmpty()) return

        val posts = fetchPosts(context, klass)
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

        // Cache the newest post time per board so the app can recount the icon badge locally.
        val boardNewest = JSONObject()
        for (p in posts) {
            if (p.board.isEmpty() || p.board == "due" || p.created.isEmpty()) continue
            val cur = boardNewest.optString(p.board, "")
            if (cur.isEmpty() || p.created > cur) boardNewest.put(p.board, p.created)
        }
        try {
            prefs.edit().putString(WcBadge.KEY_BOARD_NEWEST, boardNewest.toString()).apply()
        } catch (e: Exception) {
        }

        // Direct messages: one query for the latest message in every subject of the class.
        val subjects = fetchSubjects(context, klass)
        val last = fetchLastMessages(context, subjects.map { it.id })
        val dmCache = JSONObject()
        for (s in subjects) {
            val m = last[s.id] ?: continue
            try {
                dmCache.put(
                    s.id,
                    JSONObject().put("id", m.id).put("created", m.created).put("uid", m.senderUid)
                )
            } catch (e: Exception) {
            }
        }
        try {
            prefs.edit().putString(WcBadge.KEY_DM_LAST, dmCache.toString()).apply()
        } catch (e: Exception) {
        }

        val quiet = QuietHours.isQuietNow(context)
        val lastCheck = try {
            prefs.getLong(NewPostAlerts.KEY_DM_LAST_CHECK, 0L)
        } catch (e: Exception) {
            0L
        }
        val myUid = Wc.uid ?: ""
        val myName = prefs.getString("member_name", "") ?: ""
        for (s in subjects) {
            val msg = last[s.id] ?: continue
            if (dmMine(msg)) continue
            if (DmPrefs.isMuted(context, s.id)) continue
            val isHelper = (s.helperUid.isNotEmpty() &&
                (s.helperUid == myUid || Wc.uidAliases.contains(s.helperUid))) ||
                (s.helperName.trim().isNotEmpty() &&
                    s.helperName.trim().equals(myName.trim(), ignoreCase = true))
            if (!isHelper) continue
            if (!SubjectSeen.unread(context, s.id, msg)) continue
            if (lastCheck > 0L) {
                val t = isoMillis(msg.created)
                if (t > 0L && t <= lastCheck) continue
            }
            val key = "subject_notified_" + s.id
            if (prefs.getString(key, "") == msg.id) continue
            if (quiet) continue
            val from = if (msg.senderName.isNotBlank()) msg.senderName
                else if (s.helperName.isNotBlank()) s.helperName else "helper"
            notifyDm(context, from, s.name, msg, s.id)
            try {
                prefs.edit().putString(key, msg.id).apply()
            } catch (e: Exception) {
            }
        }
        if (!quiet) {
            try {
                prefs.edit().putLong(NewPostAlerts.KEY_DM_LAST_CHECK, System.currentTimeMillis()).apply()
            } catch (e: Exception) {
            }
        }

        // Icon badge: unread boards (same markers the dots use) + unread DM threads.
        var badge = 0
        try {
            val keys = boardNewest.keys()
            while (keys.hasNext()) {
                val b = keys.next()
                val newestCreated = boardNewest.optString(b, "")
                val seen = NewPostAlerts.seenMarker(context, b) ?: continue
                if (newestCreated.isNotEmpty() && newestCreated > seen) badge++
            }
        } catch (e: Exception) {
        }
        for (s in subjects) {
            try {
                if (SubjectSeen.unread(context, s.id, last[s.id])) badge++
            } catch (e: Exception) {
            }
        }
        try {
            WcBadge.set(context, badge)
        } catch (e: Exception) {
        }
    }
}

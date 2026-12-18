package com.ace.westconnect

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONObject

object WcBadge {
    const val CHANNEL_ID = "westconnect_badge"
    const val SUMMARY_ID = 9002
    const val KEY_BOARD_NEWEST = "wc_badge_board_newest"
    const val KEY_DM_LAST = "wc_badge_dm_last"
    private const val PREFS = "westconnect_prefs"

    fun ensureChannel(ctx: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID, "WestConnect", NotificationManager.IMPORTANCE_LOW
                    )
                    ch.description = "Unread count on the app icon"
                    ch.setShowBadge(true)
                    ch.enableVibration(false)
                    ch.setSound(null, null)
                    nm.createNotificationChannel(ch)
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun launchComponent(ctx: Context): String {
        return try {
            val i = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
            val c = i?.component ?: ComponentName(ctx, MainActivity::class.java)
            c.flattenToString()
        } catch (e: Exception) {
            ComponentName(ctx, MainActivity::class.java).flattenToString()
        }
    }

    private fun sendHuaweiBadge(ctx: Context, count: Int) {
        val comp = launchComponent(ctx)
        val actions = listOf(
            "com.huawei.android.launcher.action.APP_BADGE_UPDATE",
            "com.huawei.android.launcher.action.CHANGE_BADGE",
            "com.honor.launcher.action.CHANGE_BADGE"
        )
        for (action in actions) {
            try {
                val i = Intent(action)
                i.putExtra("com.huawei.android.launcher.extra.COMPONENT", comp)
                i.putExtra("com.huawei.android.launcher.extra.COUNT", count)
                i.putExtra("EXTRA_BADGE_NUMBER", count)
                i.putExtra("badge_number", count)
                i.putExtra("change_badge", count)
                ctx.sendBroadcast(i)
            } catch (e: Exception) {
            }
        }
    }

    @Synchronized
    fun set(ctx: Context, rawCount: Int) {
        val count = if (rawCount < 0) 0 else rawCount
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt("wc_badge_count", count).apply()
        } catch (e: Exception) {
        }
        sendHuaweiBadge(ctx, count)
        try {
            val nm = NotificationManagerCompat.from(ctx)
            if (count <= 0) {
                try {
                    nm.cancel(SUMMARY_ID)
                } catch (e: Exception) {
                }
                return
            }
            ensureChannel(ctx)
            val tap = PendingIntent.getActivity(
                ctx,
                0,
                Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("WestConnect")
                .setContentText(if (count == 1) "1 unread" else count.toString() + " unread")
                .setNumber(count)
                .setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
                .setContentIntent(tap)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
            if (nm.areNotificationsEnabled()) {
                nm.notify(SUMMARY_ID, builder.build())
            }
        } catch (e: Exception) {
        }
    }

    fun clear(ctx: Context) {
        set(ctx, 0)
        try {
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.edit()
                .remove(KEY_BOARD_NEWEST)
                .remove(KEY_DM_LAST)
                .remove("wc_badge_count")
                .apply()
        } catch (e: Exception) {
        }
    }

    fun refreshFromLocal(ctx: Context) {
        try {
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean("signed_out", false)) {
                set(ctx, 0)
                return
            }
            if (Wc.uid == null) {
                Wc.restoreSession(ctx)
            }
            var total = 0
            val boardRaw = prefs.getString(KEY_BOARD_NEWEST, "") ?: ""
            if (boardRaw.isNotEmpty()) {
                try {
                    val b = JSONObject(boardRaw)
                    val keys = b.keys()
                    while (keys.hasNext()) {
                        val board = keys.next()
                        if (board == "due") continue
                        val newest = b.optString(board, "")
                        val seen = prefs.getString("seen_board_" + board, null) ?: continue
                        if (newest.isNotEmpty() && newest > seen) total++
                    }
                } catch (e: Exception) {
                }
            }
            val dmRaw = prefs.getString(KEY_DM_LAST, "") ?: ""
            if (dmRaw.isNotEmpty()) {
                try {
                    val d = JSONObject(dmRaw)
                    val keys = d.keys()
                    while (keys.hasNext()) {
                        val sid = keys.next()
                        val o = d.optJSONObject(sid) ?: continue
                        val lm = DmMessage(
                            id = o.optString("id", ""),
                            subjectId = sid,
                            senderUid = o.optString("uid", ""),
                            senderName = "",
                            body = "",
                            created = o.optString("created", "")
                        )
                        if (SubjectSeen.unread(ctx, sid, lm)) total++
                    }
                } catch (e: Exception) {
                }
            }
            set(ctx, total)
        } catch (e: Exception) {
        }
    }

    fun refreshFromLocalAsync(ctx: Context) {
        try {
            val app = ctx.applicationContext
            Thread { refreshFromLocal(app) }.start()
        } catch (e: Exception) {
        }
    }
}

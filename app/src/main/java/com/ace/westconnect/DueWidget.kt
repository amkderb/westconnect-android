package com.ace.westconnect

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DueWidgetCache {
    private const val PREFS = "westconnect_prefs"
    private const val PREFIX = "due_widget_cache_"

    fun today(): String = try {
        SimpleDateFormat("yyyy-MM-dd", Locale.UK).format(Calendar.getInstance().time)
    } catch (e: Exception) {
        ""
    }

    fun write(ctx: Context, klass: String, board: String, posts: List<Post>) {
        try {
            val day = today()
            if (day.isEmpty()) return
            val titles = ArrayList<String>()
            for (p in posts) {
                if (p.due != null && p.due == day) {
                    val t = p.body.trim().replace("\n", " ")
                    if (t.isNotEmpty()) {
                        val line = if (p.dueTime != null) t + " \u00b7 " + p.dueTime else t
                        if (!titles.contains(line)) titles.add(line)
                    }
                }
            }
            val o = JSONObject()
            o.put("date", day)
            o.put("titles", JSONArray(titles))
            val key = PREFIX + klass + "_" + board
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(key, o.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun todayTitles(ctx: Context): List<String> {
        val day = today()
        val out = ArrayList<String>()
        if (day.isEmpty()) return out
        try {
            val all = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
            for ((k, v) in all) {
                if (!k.startsWith(PREFIX) || v !is String) continue
                try {
                    val o = JSONObject(v)
                    if (o.optString("date", "") != day) continue
                    val arr = o.optJSONArray("titles") ?: continue
                    for (i in 0 until arr.length()) {
                        val t = arr.optString(i, "")
                        if (t.isNotEmpty() && !out.contains(t)) out.add(t)
                    }
                } catch (e: Exception) {
                }
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun clearAll(ctx: Context) {
        try {
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val keys = prefs.all.keys.filter { it.startsWith(PREFIX) }
            if (keys.isNotEmpty()) {
                val ed = prefs.edit()
                for (k in keys) ed.remove(k)
                ed.apply()
            }
        } catch (e: Exception) {
        }
    }
}

object DueWidget {
    fun refresh(ctx: Context) {
        try {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, DueWidgetProvider::class.java))
            if (ids != null && ids.isNotEmpty()) {
                for (id in ids) DueWidgetProvider.draw(ctx, mgr, id)
            }
        } catch (e: Exception) {
        }
    }
}

class DueWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        try {
            for (id in appWidgetIds) draw(context, appWidgetManager, id)
        } catch (e: Exception) {
        }
    }

    companion object {
        fun draw(ctx: Context, mgr: AppWidgetManager, widgetId: Int) {
            try {
                val views = RemoteViews(ctx.packageName, R.layout.due_widget)
                val titles = DueWidgetCache.todayTitles(ctx)
                views.setTextViewText(
                    R.id.due_widget_text,
                    if (titles.isEmpty()) "Nothing due today" else titles.joinToString("\n")
                )
                val tap = PendingIntent.getActivity(
                    ctx,
                    0,
                    Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.due_widget_root, tap)
                mgr.updateAppWidget(widgetId, views)
            } catch (e: Exception) {
            }
        }
    }
}

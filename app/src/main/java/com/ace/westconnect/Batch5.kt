package com.ace.westconnect
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// Feature 8: composer drafts kept per class and board.
object Drafts {
    private const val PREFS = "westconnect_prefs"

    data class Draft(val body: String, val tag: String?, val dueDate: String?, val dueTime: String?)

    fun key(klass: String, board: String): String = "draft_" + klass + "_" + board

    fun load(ctx: Context, key: String): Draft? {
        return try {
            val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, null) ?: return null
            val o = JSONObject(raw)
            val body = o.optString("body", "")
            val tag = if (o.isNull("tag")) null else o.optString("tag", "").ifEmpty { null }
            val dueDate = if (o.isNull("dueDate")) null else o.optString("dueDate", "").ifEmpty { null }
            val dueTime = if (o.isNull("dueTime")) null else o.optString("dueTime", "").ifEmpty { null }
            if (body.isEmpty() && tag == null && dueDate == null && dueTime == null) null
            else Draft(body, tag, dueDate, dueTime)
        } catch (e: Exception) {
            null
        }
    }

    fun save(ctx: Context, key: String, body: String, tag: String?, dueDate: String?, dueTime: String?) {
        try {
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (body.isEmpty() && tag == null && dueDate == null && dueTime == null) {
                prefs.edit().remove(key).apply()
                return
            }
            val o = JSONObject()
            o.put("body", body)
            o.put("tag", tag ?: JSONObject.NULL)
            o.put("dueDate", dueDate ?: JSONObject.NULL)
            o.put("dueTime", dueTime ?: JSONObject.NULL)
            prefs.edit().putString(key, o.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun clear(ctx: Context, key: String) {
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(key).apply()
        } catch (e: Exception) {
        }
    }
}

// Feature 9: posts written while offline wait here and go out on the next good load.
data class PendingPost(
    val localId: String, val klass: String, val board: String, val body: String,
    val tag: String?, val dueDate: String?, val dueTime: String?, val poll: List<String>,
    val fileUrl: String?, val fileName: String?
)

object PendingPosts {
    private const val PREFS = "westconnect_prefs"
    private const val KEY = "pending_posts"

    fun isOfflineError(e: Throwable?): Boolean {
        var t = e
        var depth = 0
        while (t != null && depth < 8) {
            if (t is java.net.UnknownHostException || t is java.net.ConnectException ||
                t is java.net.SocketTimeoutException || t is java.net.NoRouteToHostException ||
                t is java.net.SocketException || t is java.io.IOException
            ) return true
            t = t.cause
            depth++
        }
        return false
    }

    private fun readAll(ctx: Context): JSONArray {
        return try {
            val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            if (raw.isNullOrEmpty()) JSONArray() else JSONArray(raw)
        } catch (e: Exception) {
            JSONArray()
        }
    }

    private fun writeAll(ctx: Context, arr: JSONArray) {
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun add(ctx: Context, p: PendingPost) {
        try {
            val arr = readAll(ctx)
            val o = JSONObject()
            o.put("localId", p.localId)
            o.put("klass", p.klass)
            o.put("board", p.board)
            o.put("body", p.body)
            o.put("tag", p.tag ?: JSONObject.NULL)
            o.put("dueDate", p.dueDate ?: JSONObject.NULL)
            o.put("dueTime", p.dueTime ?: JSONObject.NULL)
            o.put("poll", JSONArray(p.poll))
            o.put("fileUrl", p.fileUrl ?: JSONObject.NULL)
            o.put("fileName", p.fileName ?: JSONObject.NULL)
            arr.put(o)
            writeAll(ctx, arr)
        } catch (e: Exception) {
        }
    }

    fun all(ctx: Context): List<PendingPost> {
        val arr = readAll(ctx)
        val list = ArrayList<PendingPost>()
        for (i in 0 until arr.length()) {
            try {
                val o = arr.getJSONObject(i)
                val poll = ArrayList<String>()
                val pa = o.optJSONArray("poll")
                if (pa != null) for (j in 0 until pa.length()) poll.add(pa.optString(j, ""))
                list.add(
                    PendingPost(
                        localId = o.optString("localId", ""),
                        klass = o.optString("klass", ""),
                        board = o.optString("board", "general"),
                        body = o.optString("body", ""),
                        tag = if (o.isNull("tag")) null else o.optString("tag", "").ifEmpty { null },
                        dueDate = if (o.isNull("dueDate")) null else o.optString("dueDate", "").ifEmpty { null },
                        dueTime = if (o.isNull("dueTime")) null else o.optString("dueTime", "").ifEmpty { null },
                        poll = poll,
                        fileUrl = if (o.isNull("fileUrl")) null else o.optString("fileUrl", "").ifEmpty { null },
                        fileName = if (o.isNull("fileName")) null else o.optString("fileName", "").ifEmpty { null }
                    )
                )
            } catch (e: Exception) {
            }
        }
        return list
    }

    fun remove(ctx: Context, localId: String) {
        val arr = readAll(ctx)
        val next = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("localId", "") != localId) next.put(o)
        }
        writeAll(ctx, next)
    }

    fun clearAll(ctx: Context) {
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
        } catch (e: Exception) {
        }
    }

    // Sends this class's pending posts in the order they were written. Stops at the first failure.
    fun flush(ctx: Context, klass: String, member: Member): Int {
        var sent = 0
        val items = all(ctx).filter { it.klass == klass }
        for (p in items) {
            try {
                Wc.post(member, p.board, p.body, p.tag, p.dueDate, p.dueTime, p.poll, p.fileUrl, p.fileName)
                remove(ctx, p.localId)
                sent++
            } catch (e: Exception) {
                break
            }
        }
        return sent
    }
}

// Feature 12: silent hours for every notification the app posts.
object QuietHours {
    private const val PREFS = "westconnect_prefs"

    fun isEnabled(ctx: Context): Boolean {
        return try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("quiet_hours_on", false)
        } catch (e: Exception) {
            false
        }
    }

    fun fromHour(ctx: Context): Int {
        return try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("quiet_from", 22).coerceIn(0, 23)
        } catch (e: Exception) {
            22
        }
    }

    fun toHour(ctx: Context): Int {
        return try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("quiet_to", 6).coerceIn(0, 23)
        } catch (e: Exception) {
            6
        }
    }

    fun inQuiet(ctx: Context): Boolean {
        try {
            if (!isEnabled(ctx)) return false
            val f = fromHour(ctx)
            val t = toHour(ctx)
            if (f == t) return false
            val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return if (f < t) h >= f && h < t else (h >= f || h < t)
        } catch (e: Exception) {
            return false
        }
    }
}

// Feature 15: a seen marker in the same shape the server writes created_at.
fun nowMarker(): String {
    val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    return String.format(
        Locale.UK, "%04d-%02d-%02dT%02d:%02d:%02d.000000+00:00",
        c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
        c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND)
    )
}

// Feature 10: the home screen widget's cache and provider.
object WidgetDue {
    private const val PREFS = "westconnect_prefs"
    private const val KEY = "widget_due_titles"

    fun todayStamp(): String {
        val c = Calendar.getInstance()
        val m = c.get(Calendar.MONTH) + 1
        val d = c.get(Calendar.DAY_OF_MONTH)
        return c.get(Calendar.YEAR).toString() + "-" + (if (m < 10) "0" + m else "" + m) + "-" + (if (d < 10) "0" + d else "" + d)
    }

    fun titles(ctx: Context): List<String> {
        val list = ArrayList<String>()
        try {
            val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            if (!raw.isNullOrEmpty()) {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val t = arr.optString(i, "")
                    if (t.isNotEmpty()) list.add(t)
                }
            }
        } catch (e: Exception) {
        }
        return list
    }

    fun update(ctx: Context, posts: List<Post>) {
        try {
            val today = todayStamp()
            val arr = JSONArray()
            for (p in posts) {
                if (p.due == today && !p.myDone) {
                    val b = p.body.trim().replace("\n", " ")
                    arr.put(if (b.length > 42) b.substring(0, 42) + "\u2026" else b)
                }
            }
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
            WestConnectWidget.refresh(ctx)
        } catch (e: Exception) {
        }
    }
}

class WestConnectWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            try {
                updateOne(context, appWidgetManager, id)
            } catch (e: Exception) {
            }
        }
    }

    companion object {
        private const val PREFS = "westconnect_prefs"
        private const val KEY = "widget_due_titles"

        fun refresh(context: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, WestConnectWidget::class.java))
                for (id in ids) updateOne(context, mgr, id)
            } catch (e: Exception) {
            }
        }

        private fun updateOne(context: Context, mgr: AppWidgetManager, id: Int) {
            try {
                val views = RemoteViews(context.packageName, R.layout.wc_widget)
                val titles = ArrayList<String>()
                val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
                if (!raw.isNullOrEmpty()) {
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val t = arr.optString(i, "")
                        if (t.isNotEmpty()) titles.add(t)
                    }
                }
                val text: String
                if (titles.isEmpty()) {
                    text = "Nothing due today"
                } else {
                    val sb = StringBuilder("Due today:")
                    val show = titles.take(5)
                    for (t in show) sb.append("\n\u2022 ").append(t)
                    if (titles.size > show.size) sb.append("\n+").append(titles.size - show.size).append(" more")
                    text = sb.toString()
                }
                views.setTextViewText(R.id.wc_widget_title, "WestConnect")
                views.setTextViewText(R.id.wc_widget_text, text)
                val open = PendingIntent.getActivity(
                    context,
                    9182,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.wc_widget_root, open)
                mgr.updateAppWidget(id, views)
            } catch (e: Exception) {
            }
        }
    }
}

@Composable
fun PendingCard(pal: WcPalette, scale: Float, p: PendingPost) {
    val ts = scale
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .background(pal.cardSolid, RoundedCornerShape(18.dp))
            .border(1.dp, pal.line, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "sending\u2026",
                color = Color(0xFFFFB02E),
                fontSize = (9.5f * ts).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(Color(0x24FFB02E), RoundedCornerShape(999.dp))
                    .border(1.dp, Color(0x59FFB02E), RoundedCornerShape(999.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("waiting for connection", color = pal.dim, fontSize = (11f * ts).sp)
        }
        Spacer(Modifier.height(9.dp))
        Text(
            p.body,
            color = pal.txt,
            fontSize = (15f * ts).sp,
            lineHeight = (21f * ts).sp,
            fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.Normal
        )
        val bits = ArrayList<String>()
        p.tag?.let { bits.add(it) }
        p.dueDate?.let { bits.add("due " + it + (if (p.dueTime != null) " " + p.dueTime else "")) }
        if (bits.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            Text(bits.joinToString(" \u00b7 "), color = pal.dim, fontSize = (11.5f * ts).sp)
        }
    }
}

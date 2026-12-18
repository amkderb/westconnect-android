package com.ace.westconnect

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DmMessage(
    val id: String, val subjectId: String, val senderUid: String,
    val senderName: String, val body: String, val created: String,
    val editedAt: String = ""
)

data class MsgReaction(val messageId: String, val uid: String, val emoji: String)

data class ScheduledMsg(
    val id: String, val subjectId: String, val subjectName: String,
    val helperName: String, val senderName: String, val body: String, val at: Long
)

val DM_REACTIONS = listOf("\uD83D\uDC4D", "\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDE2E")

object DmApi {
    private const val BASE = "https://wwomsattpwhyddvweutj.supabase.co"
    private const val KEY = "sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V"

    class NotSetUp : Exception("Subjects are not set up yet")

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun call(method: String, path: String, body: String? = null, prefer: String? = null): String {
        try {
            Wc.ensureSession()
            val conn = URL(BASE + path).openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            conn.setRequestProperty("apikey", KEY)
            conn.setRequestProperty("Accept", "application/json")
            Wc.token?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
            prefer?.let { conn.setRequestProperty("Prefer", it) }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw RuntimeException(code.toString() + " " + text.take(200))
            return text
        } catch (ex: Exception) {
            if (ex is NotSetUp) throw ex
            val low = (ex.message ?: "").lowercase()
            if (low.contains("404") || low.contains("400") || low.contains("pgrst205") ||
                low.contains("42p01") || low.contains("could not find the table") ||
                low.contains("schema cache") || low.contains("does not exist")) {
                throw NotSetUp()
            }
            throw ex
        }
    }

    private fun parseArray(raw: String): JSONArray {
        val t = raw.trim()
        if (!t.startsWith("[")) return JSONArray()
        return try {
            JSONArray(t)
        } catch (e: Exception) {
            JSONArray()
        }
    }

    private fun parseMessage(o: JSONObject): DmMessage? {
        val id = o.optString("id", "")
        if (id.isEmpty()) return null
        return DmMessage(
            id = id,
            subjectId = if (o.isNull("subject_id")) "" else o.optString("subject_id", ""),
            senderUid = if (o.isNull("sender_uid")) "" else o.optString("sender_uid", ""),
            senderName = if (o.isNull("sender_name")) "" else o.optString("sender_name", ""),
            body = o.optString("body", ""),
            created = o.optString("created_at", ""),
            editedAt = if (o.isNull("edited_at")) "" else o.optString("edited_at", "")
        )
    }

    fun messages(subjectId: String): List<DmMessage> {
        val q = "/rest/v1/messages?select=id,subject_id,sender_uid,sender_name,body,created_at,edited_at&subject_id=eq." +
            enc(subjectId) + "&order=created_at.asc&limit=200"
        val qOld = "/rest/v1/messages?select=id,subject_id,sender_uid,sender_name,body,created_at&subject_id=eq." +
            enc(subjectId) + "&order=created_at.asc&limit=200"
        val raw = try {
            call("GET", q)
        } catch (e: Exception) {
            if (e is NotSetUp) call("GET", qOld) else throw e
        }
        val arr = parseArray(raw)
        val out = ArrayList<DmMessage>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val m = parseMessage(o) ?: continue
            out.add(m)
        }
        return out
    }

    fun lastMessages(subjectIds: List<String>): Map<String, DmMessage> {
        val out = HashMap<String, DmMessage>()
        if (subjectIds.isEmpty()) return out
        val ids = subjectIds.joinToString(",") { enc(it) }
        val q = "/rest/v1/messages?select=id,subject_id,sender_uid,sender_name,body,created_at,edited_at&subject_id=in.(" +
            ids + ")&order=created_at.desc&limit=400"
        val qOld = "/rest/v1/messages?select=id,subject_id,sender_uid,sender_name,body,created_at&subject_id=in.(" +
            ids + ")&order=created_at.desc&limit=400"
        val raw = try {
            call("GET", q)
        } catch (e: Exception) {
            if (e is NotSetUp) call("GET", qOld) else throw e
        }
        val arr = parseArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val m = parseMessage(o) ?: continue
            if (m.subjectId.isNotEmpty() && !out.containsKey(m.subjectId)) out[m.subjectId] = m
        }
        return out
    }

    fun editMessage(id: String, body: String) {
        val row = JSONObject()
            .put("body", body)
            .put("edited_at", Instant.now().toString())
        call("PATCH", "/rest/v1/messages?id=eq." + enc(id), row.toString(), "return=representation")
    }

    fun reactions(messageIds: List<String>): List<MsgReaction> {
        val out = ArrayList<MsgReaction>()
        if (messageIds.isEmpty()) return out
        val ids = messageIds.joinToString(",") { enc(it) }
        val raw = call(
            "GET",
            "/rest/v1/message_reactions?select=message_id,uid,emoji&message_id=in.(" + ids + ")&limit=1000"
        )
        val arr = parseArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val mid = if (o.isNull("message_id")) "" else o.optString("message_id", "")
            val uid = if (o.isNull("uid")) "" else o.optString("uid", "")
            val emoji = o.optString("emoji", "")
            if (mid.isEmpty() || emoji.isEmpty()) continue
            out.add(MsgReaction(mid, uid, emoji))
        }
        return out
    }

    fun setReaction(messageId: String, uid: String, emoji: String) {
        val row = JSONObject()
            .put("message_id", messageId)
            .put("uid", uid)
            .put("emoji", emoji)
        call(
            "POST",
            "/rest/v1/message_reactions?on_conflict=message_id,uid",
            row.toString(),
            "resolution=merge-duplicates,return=representation"
        )
    }

    fun removeReaction(messageId: String, uid: String) {
        call(
            "DELETE",
            "/rest/v1/message_reactions?message_id=eq." + enc(messageId) + "&uid=eq." + enc(uid),
            null,
            "return=representation"
        )
    }

    fun errorLine(e: Exception): String {
        return if (e is NotSetUp) "Subjects are not set up yet"
        else "Could not reach subjects: " + (e.message ?: "error")
    }
}

fun dmMine(msg: DmMessage): Boolean {
    return msg.senderUid.isNotEmpty() &&
        (msg.senderUid == (Wc.uid ?: "") || Wc.uidAliases.contains(msg.senderUid))
}

fun dmWithLabel(s: Subject): String {
    val name = s.helperName.trim()
    return if (name.isEmpty()) "with a helper" else "with " + name
}

fun dmPreview(msg: DmMessage?): String {
    if (msg == null) return "No messages yet"
    val clean = msg.body.replace("\n", " ").trim()
    val cut = if (clean.length > 40) clean.take(40) + "\u2026" else clean
    return if (dmMine(msg)) "You: " + cut else cut
}

fun dmWhen(at: Long): String {
    return try {
        java.text.SimpleDateFormat("d MMM HH:mm", Locale.UK).format(java.util.Date(at))
    } catch (e: Exception) {
        ""
    }
}

fun dmDayKey(iso: String): String {
    return try {
        val t = Instant.parse(iso)
        DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault()).format(t)
    } catch (e: Exception) {
        iso.take(10)
    }
}

fun dmDayLabel(iso: String): String {
    return try {
        val t = Instant.parse(iso)
        val zone = ZoneId.systemDefault()
        val day = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zone).format(t)
        val today = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zone).format(Instant.now())
        val yday = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zone).format(Instant.now().minusSeconds(86400))
        when (day) {
            today -> "Today"
            yday -> "Yesterday"
            else -> DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK).withZone(zone).format(t)
        }
    } catch (e: Exception) {
        iso.take(10)
    }
}

fun dmTime(iso: String): String {
    return try {
        Instant.parse(iso).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    } catch (e: Exception) {
        whenText(iso)
    }
}

object SubjectSeen {
    private const val PREFS = "westconnect_subjects"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun seenId(ctx: Context, subjectId: String): String {
        return try { prefs(ctx).getString("seen_id_" + subjectId, "") ?: "" } catch (e: Exception) { "" }
    }

    fun seenTime(ctx: Context, subjectId: String): String {
        return try { prefs(ctx).getString("seen_time_" + subjectId, "") ?: "" } catch (e: Exception) { "" }
    }

    fun mark(ctx: Context, subjectId: String, msg: DmMessage?) {
        if (msg == null) return
        try {
            prefs(ctx).edit()
                .putString("seen_id_" + subjectId, msg.id)
                .putString("seen_time_" + subjectId, msg.created)
                .apply()
        } catch (e: Exception) {
        }
    }

    fun unread(ctx: Context, subjectId: String, last: DmMessage?): Boolean {
        if (last == null) return false
        if (dmMine(last)) return false
        if (last.id == seenId(ctx, subjectId)) return false
        val time = seenTime(ctx, subjectId)
        if (time.isEmpty()) return true
        if (last.created.isEmpty()) return true
        return last.created > time
    }
}

object SubjectAlerts {
    const val CHANNEL_ID = "westconnect_dms"

    fun ensureChannel(ctx: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID, "WestConnect messages", NotificationManager.IMPORTANCE_DEFAULT
                    )
                    ch.description = "New private messages"
                    nm.createNotificationChannel(ch)
                }
            }
        } catch (e: Exception) {
        }
    }

    fun notifyNew(ctx: Context, fromName: String, body: String, subjectId: String) {
        try {
            if (QuietHours.isQuietNow(ctx)) return
            ensureChannel(ctx)
            val clean = body.replace("\n", " ").trim()
            val snippet = if (clean.length > 50) clean.take(50) else clean
            val text = "New message from " + fromName + ": " + snippet
            val tap = PendingIntent.getActivity(
                ctx,
                0,
                Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle("WestConnect")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(tap)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            val nm = NotificationManagerCompat.from(ctx)
            if (nm.areNotificationsEnabled()) {
                val nid = 9100 + ((subjectId.hashCode() and 0x7fffffff) % 700)
                nm.notify(nid, builder.build())
            }
        } catch (e: Exception) {
        }
    }

    fun checkAndNotify(ctx: Context, klass: String) {
        if (klass.isEmpty()) return
        val list = try {
            SubjectsApi.subjects(klass)
        } catch (e: Exception) {
            return
        }
        if (list.isEmpty()) return
        val last = try {
            DmApi.lastMessages(list.map { it.id })
        } catch (e: Exception) {
            return
        }
        val prefs = ctx.getSharedPreferences("westconnect_prefs", Context.MODE_PRIVATE)
        for (s in list) {
            val msg = last[s.id] ?: continue
            if (dmMine(msg)) continue
            if (!SubjectSeen.unread(ctx, s.id, msg)) continue
            val key = "subject_notified_" + s.id
            if (prefs.getString(key, "") == msg.id) continue
            val from = if (msg.senderName.isNotBlank()) msg.senderName
                else if (s.helperName.isNotBlank()) s.helperName else "helper"
            if (QuietHours.isQuietNow(ctx)) continue
            notifyNew(ctx, from, msg.body, s.id)
            try {
                prefs.edit().putString(key, msg.id).apply()
            } catch (e: Exception) {
            }
        }
    }
}

object ScheduledStore {
    private const val PREFS = "westconnect_scheduled_msgs"
    private const val KEY = "list"

    fun list(ctx: Context): List<ScheduledMsg> {
        return try {
            val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
            val arr = JSONArray(raw)
            val out = ArrayList<ScheduledMsg>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                if (id.isEmpty()) continue
                out.add(
                    ScheduledMsg(
                        id = id,
                        subjectId = o.optString("subjectId", ""),
                        subjectName = o.optString("subjectName", ""),
                        helperName = o.optString("helperName", ""),
                        senderName = o.optString("senderName", ""),
                        body = o.optString("body", ""),
                        at = o.optLong("at", 0L)
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun save(ctx: Context, items: List<ScheduledMsg>) {
        try {
            val arr = JSONArray()
            for (m in items) {
                arr.put(
                    JSONObject()
                        .put("id", m.id)
                        .put("subjectId", m.subjectId)
                        .put("subjectName", m.subjectName)
                        .put("helperName", m.helperName)
                        .put("senderName", m.senderName)
                        .put("body", m.body)
                        .put("at", m.at)
                )
            }
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun add(ctx: Context, msg: ScheduledMsg) {
        val items = list(ctx).toMutableList()
        items.add(msg)
        save(ctx, items)
        schedule(ctx, msg.id, msg.at)
    }

    fun remove(ctx: Context, id: String) {
        val items = list(ctx).filter { it.id != id }
        save(ctx, items)
        cancelAlarm(ctx, id)
    }

    fun byId(ctx: Context, id: String): ScheduledMsg? = list(ctx).firstOrNull { it.id == id }

    private fun alarmPending(ctx: Context, id: String): PendingIntent {
        val intent = Intent(ctx, SubjectAlarmReceiver::class.java)
            .setAction(SubjectAlarmReceiver.ACTION_SEND)
            .putExtra("id", id)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(ctx, id.hashCode(), intent, flags)
    }

    fun schedule(ctx: Context, id: String, at: Long) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = alarmPending(ctx, id)
            am.cancel(pi)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: Exception) {
        }
    }

    fun cancelAlarm(ctx: Context, id: String) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(alarmPending(ctx, id))
        } catch (e: Exception) {
        }
    }
}

class SubjectAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val id = intent?.getStringExtra("id") ?: return
        if (intent?.action != ACTION_SEND) return
        val pending = goAsync()
        Thread {
            var ok = false
            try {
                val msg = ScheduledStore.byId(context, id)
                if (msg != null && Wc.restoreSession(context)) {
                    try {
                        SubjectsApi.sendMessage(msg.subjectId, msg.body, msg.senderName)
                        ok = true
                    } catch (e: Exception) {
                        if (Wc.refreshSession(context)) {
                            SubjectsApi.sendMessage(msg.subjectId, msg.body, msg.senderName)
                            ok = true
                        }
                    }
                }
            } catch (e: Exception) {
            } finally {
                try {
                    if (ok) ScheduledStore.remove(context, id)
                } catch (e: Exception) {
                }
                try {
                    pending.finish()
                } catch (e: Exception) {
                }
            }
        }.start()
    }

    companion object {
        const val ACTION_SEND = "com.ace.westconnect.action.SEND_SCHEDULED_DM"
    }
}

class DmUiState {
    var subjects by mutableStateOf<List<Subject>>(emptyList())
    var loading by mutableStateOf(true)
    var note by mutableStateOf<String?>(null)
    var open by mutableStateOf<Subject?>(null)
    var previews by mutableStateOf<Map<String, DmMessage>>(emptyMap())
}

@Composable
fun DmInboxScreen(
    pal: WcPalette,
    scale: Float,
    me: Member,
    onClose: () -> Unit,
    initialOpen: Subject? = null
) {
    val ctx = LocalContext.current
    val st = remember { DmUiState().also { if (initialOpen != null) it.open = initialOpen } }
    var tick by remember { mutableStateOf(0) }
    var seenTick by remember { mutableStateOf(0) }
    val open = st.open
    if (open != null) {
        DmThreadScreen(
            pal = pal,
            scale = scale,
            subject = open,
            me = me,
            onBack = {
                st.open = null
                tick = tick + 1
                seenTick = seenTick + 1
            }
        )
        return
    }
    LaunchedEffect(me.klass, tick) {
        while (true) {
            try {
                val list = withContext(Dispatchers.IO) { SubjectsApi.subjects(me.klass) }
                st.subjects = list
                st.note = null
                try {
                    val ids = list.map { it.id }
                    st.previews = withContext(Dispatchers.IO) { DmApi.lastMessages(ids) }
                } catch (e: Exception) {
                    st.previews = emptyMap()
                }
            } catch (e: Exception) {
                st.subjects = emptyList()
                st.previews = emptyMap()
                st.note = DmApi.errorLine(e)
            }
            st.loading = false
            delay(4000)
        }
    }
    BackHandler { onClose() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Subjects", color = pal.txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Tap a subject to message its helper \u00b7 " + me.klass,
                        color = pal.dim,
                        fontSize = 11.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .background(pal.strongBg, RoundedCornerShape(12.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                        .clickable { onClose() }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text("Close", color = pal.txt, fontSize = 12.5.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            val note = st.note
            if (note != null) {
                Text(
                    note,
                    color = if (note == "Subjects are not set up yet") pal.dim else pal.danger,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            if (st.loading && st.subjects.isEmpty() && note == null) {
                Text("Loading subjects\u2026", color = pal.dim, fontSize = 12.5.sp)
            }
            if (!st.loading && st.subjects.isEmpty() && note == null) {
                Text("No subjects for " + me.klass + " yet.", color = pal.dim, fontSize = 12.5.sp)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                items(st.subjects) { s ->
                    val last = st.previews[s.id]
                    val unread = seenTick >= 0 && SubjectSeen.unread(ctx, s.id, last)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(pal.cardSolid, RoundedCornerShape(14.dp))
                            .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                            .clickable { st.open = s }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    s.name,
                                    color = pal.txt,
                                    fontSize = (14.5f * scale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (unread) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(pal.accent, CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                dmWithLabel(s),
                                color = pal.dim,
                                fontSize = (11.5f * scale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                dmPreview(last),
                                color = if (last == null) pal.dim else pal.txt,
                                fontSize = (12f * scale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text("\u203A", color = pal.dim, fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DmThreadScreen(
    pal: WcPalette,
    scale: Float,
    subject: Subject,
    me: Member,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var msgs by remember { mutableStateOf<List<DmMessage>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<DmMessage?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var actionMsg by remember { mutableStateOf<DmMessage?>(null) }
    var editing by remember { mutableStateOf<DmMessage?>(null) }
    var reactions by remember { mutableStateOf<List<MsgReaction>>(emptyList()) }
    var pending by remember { mutableStateOf<List<ScheduledMsg>>(emptyList()) }
    BackHandler { onBack() }
    LaunchedEffect(subject.id) {
        pending = ScheduledStore.list(ctx).filter { it.subjectId == subject.id }
        var first = true
        while (true) {
            try {
                val prevSeen = SubjectSeen.seenId(ctx, subject.id)
                val prevTime = SubjectSeen.seenTime(ctx, subject.id)
                val fresh = withContext(Dispatchers.IO) { DmApi.messages(subject.id) }
                val lastMsg = fresh.lastOrNull()
                if (!first && lastMsg != null && !dmMine(lastMsg) &&
                    prevSeen.isNotEmpty() && lastMsg.id != prevSeen &&
                    (prevTime.isEmpty() || lastMsg.created > prevTime)) {
                    val from = if (lastMsg.senderName.isNotBlank()) lastMsg.senderName
                        else if (subject.helperName.isNotBlank()) subject.helperName else "helper"
                    SubjectAlerts.notifyNew(ctx, from, lastMsg.body, subject.id)
                }
                msgs = fresh
                note = null
                SubjectSeen.mark(ctx, subject.id, lastMsg)
                try {
                    reactions = withContext(Dispatchers.IO) { DmApi.reactions(fresh.map { it.id }) }
                } catch (e: Exception) {
                    if (e is DmApi.NotSetUp) reactions = emptyList()
                }
                first = false
                pending = ScheduledStore.list(ctx).filter { it.subjectId == subject.id }
            } catch (e: Exception) {
                if (e is DmApi.NotSetUp) {
                    note = "Subjects are not set up yet"
                } else if (msgs.isEmpty()) {
                    note = "Could not load messages: " + (e.message ?: "error")
                }
            }
            if (note == "Subjects are not set up yet") delay(8000) else delay(4000)
        }
    }
    val lastId = msgs.lastOrNull()?.id
    LaunchedEffect(msgs.size, lastId, pending.size) {
        val total = msgs.size + pending.size
        if (total > 0) {
            try {
                listState.animateScrollToItem(total - 1)
            } catch (e: Exception) {
            }
        }
    }
    fun sendNow() {
        val text = draft.trim()
        if (text.isEmpty() || sending) return
        val ed = editing
        sending = true
        note = null
        scope.launch {
            try {
                if (ed != null) {
                    withContext(Dispatchers.IO) { DmApi.editMessage(ed.id, text) }
                    editing = null
                    draft = ""
                } else {
                    withContext(Dispatchers.IO) { SubjectsApi.sendMessage(subject.id, text, me.name) }
                    draft = ""
                }
                try {
                    val fresh = withContext(Dispatchers.IO) { DmApi.messages(subject.id) }
                    msgs = fresh
                    SubjectSeen.mark(ctx, subject.id, fresh.lastOrNull())
                } catch (e: Exception) {
                    if (e is DmApi.NotSetUp) note = "Subjects are not set up yet"
                }
            } catch (e: Exception) {
                note = if (e is DmApi.NotSetUp) "Subjects are not set up yet"
                else (if (ed != null) "Could not save: " else "Could not send: ") + (e.message ?: "error")
            }
            sending = false
        }
    }
    fun toggleReaction(messageId: String, emoji: String) {
        val uid = Wc.uid ?: ""
        if (uid.isEmpty()) {
            note = "Reactions need you signed in"
            return
        }
        val mineNow = reactions.firstOrNull {
            it.messageId == messageId && (it.uid == uid || Wc.uidAliases.contains(it.uid))
        }?.emoji ?: ""
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (mineNow == emoji) DmApi.removeReaction(messageId, uid)
                    else DmApi.setReaction(messageId, uid, emoji)
                }
                try {
                    val freshR = withContext(Dispatchers.IO) { DmApi.reactions(msgs.map { it.id }) }
                    reactions = freshR
                } catch (e: Exception) {
                }
            } catch (e: Exception) {
                note = if (e is DmApi.NotSetUp) "Reactions are not set up yet"
                else "Could not react: " + (e.message ?: "error")
            }
        }
    }
    fun scheduleDraft() {
        val text = draft.trim()
        if (text.isEmpty()) {
            note = "Type the message first"
            return
        }
        if (editing != null) {
            note = "Finish editing first"
            return
        }
        val act = ctx as? android.app.Activity
        if (act == null) {
            note = "Could not open the date picker"
            return
        }
        val nowCal = java.util.Calendar.getInstance()
        val dp = android.app.DatePickerDialog(act, { _, y, mo, d ->
            val tp = android.app.TimePickerDialog(act, { _, hh, mm ->
                val cal = java.util.Calendar.getInstance()
                cal.set(y, mo, d, hh, mm, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                val at = cal.timeInMillis
                if (at <= System.currentTimeMillis()) {
                    note = "Pick a time in the future"
                } else {
                    val item = ScheduledMsg(
                        id = java.util.UUID.randomUUID().toString(),
                        subjectId = subject.id,
                        subjectName = subject.name,
                        helperName = subject.helperName,
                        senderName = me.name,
                        body = text,
                        at = at
                    )
                    ScheduledStore.add(ctx, item)
                    draft = ""
                    pending = ScheduledStore.list(ctx).filter { it.subjectId == subject.id }
                    note = null
                }
            }, nowCal.get(java.util.Calendar.HOUR_OF_DAY), nowCal.get(java.util.Calendar.MINUTE), true)
            tp.show()
        }, nowCal.get(java.util.Calendar.YEAR), nowCal.get(java.util.Calendar.MONTH), nowCal.get(java.util.Calendar.DAY_OF_MONTH))
        dp.show()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(pal.chipBg, RoundedCornerShape(10.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("\u2039", color = pal.txt, fontSize = 18.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        subject.name,
                        color = pal.txt,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val helper = subject.helperName.trim()
                    Text(
                        (if (helper.isEmpty()) "with a helper" else "with " + helper) + " \u00b7 " + subject.klass,
                        color = pal.dim,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Hold a message to react, edit or delete", color = pal.dim, fontSize = 10.5.sp)
            val noteNow = note
            if (noteNow != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    noteNow,
                    color = if (noteNow.contains("not set up yet")) pal.dim else pal.danger,
                    fontSize = 12.5.sp
                )
            }
            if (msgs.isEmpty() && pending.isEmpty() && noteNow == null) {
                Spacer(Modifier.height(10.dp))
                Text("No messages yet. Say hi.", color = pal.dim, fontSize = 12.5.sp)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(msgs, key = { _, m -> m.id }) { idx, msg ->
                    val prev = if (idx > 0) msgs[idx - 1] else null
                    val newDay = prev == null || dmDayKey(prev.created) != dmDayKey(msg.created)
                    val mine = dmMine(msg)
                    val sameSender = prev != null && !newDay &&
                        dmMine(prev) == mine &&
                        (if (mine) true else prev.senderUid == msg.senderUid)
                    val bubbleShape = if (mine) RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = if (sameSender) 6.dp else 16.dp,
                        bottomEnd = 4.dp,
                        bottomStart = 16.dp
                    ) else RoundedCornerShape(
                        topStart = if (sameSender) 6.dp else 16.dp,
                        topEnd = 16.dp,
                        bottomEnd = 16.dp,
                        bottomStart = 4.dp
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(
                            top = if (idx == 0 || newDay) 4.dp else if (sameSender) 2.dp else 8.dp,
                            bottom = 2.dp
                        )
                    ) {
                        if (newDay) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    dmDayLabel(msg.created),
                                    color = pal.dim,
                                    fontSize = 10.5.sp,
                                    modifier = Modifier
                                        .background(pal.chipBg, RoundedCornerShape(999.dp))
                                        .border(1.dp, pal.line, RoundedCornerShape(999.dp))
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val maxBubble = maxWidth * 0.8f
                            Column(
                                modifier = Modifier.align(if (mine) Alignment.TopEnd else Alignment.TopStart),
                                horizontalAlignment = if (mine) Alignment.End else Alignment.Start
                            ) {
                                if (!mine && !sameSender) {
                                    val who = if (msg.senderName.isBlank()) {
                                        val h = subject.helperName.trim()
                                        if (h.isEmpty()) "Helper" else h
                                    } else msg.senderName
                                    Text(
                                        who,
                                        color = pal.dim,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = maxBubble)
                                        .background(
                                            if (mine) pal.accent.copy(alpha = 0.18f) else pal.cardSolid,
                                            bubbleShape
                                        )
                                        .border(
                                            1.dp,
                                            if (mine) pal.accent.copy(alpha = 0.45f) else pal.line,
                                            bubbleShape
                                        )
                                        .combinedClickable(
                                            onClick = {},
                                            onLongClick = { actionMsg = msg }
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        msg.body,
                                        color = pal.txt,
                                        fontSize = (13f * scale).sp
                                    )
                                }
                                val line = reactions.filter { it.messageId == msg.id }
                                if (line.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.padding(top = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        line.map { it.emoji }.distinct().forEach { emo ->
                                            val n = line.count { it.emoji == emo }
                                            val mineHere = line.any {
                                                it.emoji == emo &&
                                                    (it.uid == (Wc.uid ?: "") || Wc.uidAliases.contains(it.uid))
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .background(
                                                        if (mineHere) pal.accent.copy(alpha = 0.22f) else pal.chipBg,
                                                        RoundedCornerShape(999.dp)
                                                    )
                                                    .border(
                                                        1.dp,
                                                        if (mineHere) pal.accent.copy(alpha = 0.55f) else pal.line,
                                                        RoundedCornerShape(999.dp)
                                                    )
                                                    .clickable { toggleReaction(msg.id, emo) }
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    emo + " " + n,
                                                    color = if (mineHere) pal.accentText else pal.txt,
                                                    fontSize = 10.5.sp
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    dmTime(msg.created) + if (msg.editedAt.isNotEmpty()) " (edited)" else "",
                                    color = pal.dim,
                                    fontSize = 9.5.sp,
                                    modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp)
                                )
                            }
                        }
                    }
                }
                items(pending, key = { "sched_" + it.id }) { s ->
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        val maxBubble = maxWidth * 0.8f
                        Column(
                            modifier = Modifier.align(Alignment.TopEnd),
                            horizontalAlignment = Alignment.End
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Scheduled \u00b7 " + dmWhen(s.at),
                                    color = pal.dim,
                                    fontSize = 9.5.sp,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .background(pal.chipBg, RoundedCornerShape(999.dp))
                                        .border(1.dp, pal.line, RoundedCornerShape(999.dp))
                                        .clickable {
                                            ScheduledStore.remove(ctx, s.id)
                                            pending = ScheduledStore.list(ctx).filter { it.subjectId == subject.id }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("\u00d7", color = pal.dim, fontSize = 13.sp)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .widthIn(max = maxBubble)
                                    .background(pal.cardSolid.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                    .border(1.dp, pal.line, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    s.body,
                                    color = pal.txt.copy(alpha = 0.5f),
                                    fontSize = (13f * scale).sp
                                )
                            }
                        }
                    }
                }
            }
            val edNow = editing
            if (edNow != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Editing message",
                        color = pal.dim,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clickable {
                                editing = null
                                draft = ""
                            }
                            .padding(6.dp)
                    ) {
                        Text("Cancel", color = pal.accentText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(500) },
                    placeholder = { Text("Message", color = pal.dim, fontSize = 13.sp) },
                    textStyle = TextStyle(fontSize = 13.5.sp, color = pal.txt),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = outlinedColors(pal)
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .background(pal.chipBg, RoundedCornerShape(12.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                        .clickable { scheduleDraft() }
                        .padding(horizontal = 9.dp, vertical = 10.dp)
                ) {
                    Text("\uD83D\uDD52", fontSize = 14.sp)
                }
                Spacer(Modifier.width(6.dp))
                val canSend = draft.trim().isNotEmpty() && !sending
                Box(
                    modifier = Modifier
                        .background(
                            if (canSend) pal.accent else pal.chipBg,
                            RoundedCornerShape(12.dp)
                        )
                        .border(
                            1.dp,
                            if (canSend) pal.accent else pal.line,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable(enabled = canSend) { sendNow() }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Text(
                        if (sending) "\u2026" else if (editing != null) "Save" else "Send",
                        color = if (canSend) pal.onAccent else pal.dim,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        val am = actionMsg
        if (am != null) {
            val mineAm = dmMine(am)
            val myUid = Wc.uid ?: ""
            val myEmoji = reactions.firstOrNull {
                it.messageId == am.id && (it.uid == myUid || Wc.uidAliases.contains(it.uid))
            }?.emoji ?: ""
            DmActionSheet(
                pal = pal,
                scale = scale,
                msg = am,
                mine = mineAm,
                myEmoji = myEmoji,
                onReact = { e ->
                    actionMsg = null
                    toggleReaction(am.id, e)
                },
                onEdit = {
                    actionMsg = null
                    editing = am
                    draft = am.body
                },
                onDelete = {
                    actionMsg = null
                    deleteError = null
                    toDelete = am
                },
                onClose = { actionMsg = null }
            )
        }
        val del = toDelete
        if (del != null) {
            ConfirmActionSheet(
                pal = pal,
                scale = scale,
                title = "Delete this message?",
                message = del.body,
                confirmLabel = "Delete message",
                busy = deleteBusy,
                error = deleteError,
                onCancel = {
                    if (!deleteBusy) {
                        toDelete = null
                        deleteError = null
                    }
                },
                onConfirm = {
                    if (!deleteBusy) {
                        deleteBusy = true
                        deleteError = null
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { SubjectsApi.deleteMessage(del.id) }
                                toDelete = null
                                try {
                                    val fresh = withContext(Dispatchers.IO) { DmApi.messages(subject.id) }
                                    msgs = fresh
                                    SubjectSeen.mark(ctx, subject.id, fresh.lastOrNull())
                                } catch (e: Exception) {
                                }
                            } catch (e: Exception) {
                                deleteError = DmApi.errorLine(e)
                            }
                            deleteBusy = false
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun DmActionSheet(
    pal: WcPalette,
    scale: Float,
    msg: DmMessage,
    mine: Boolean,
    myEmoji: String,
    onReact: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    val ts = scale
    BackHandler { onClose() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(16.dp)
        ) {
            Text(
                msg.body,
                color = pal.dim,
                fontSize = (12f * ts).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DM_REACTIONS.forEach { e ->
                    val on = e == myEmoji
                    Box(
                        modifier = Modifier
                            .background(
                                if (on) pal.accent.copy(alpha = 0.22f) else pal.chipBg,
                                RoundedCornerShape(999.dp)
                            )
                            .border(
                                1.dp,
                                if (on) pal.accent.copy(alpha = 0.55f) else pal.line,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { onReact(e) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(e, fontSize = 18.sp)
                    }
                }
            }
            if (mine) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .background(pal.accent.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                            .border(1.dp, pal.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .clickable { onEdit() }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("Edit", color = pal.accentText, fontSize = (13f * ts).sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .background(pal.cardSolid, RoundedCornerShape(12.dp))
                            .border(1.dp, pal.danger.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .clickable { onDelete() }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("Delete", color = pal.danger, fontSize = (13f * ts).sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pal.chipBg, RoundedCornerShape(12.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                    .clickable { onClose() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Cancel", color = pal.dim, fontSize = (13f * ts).sp)
            }
        }
    }
}

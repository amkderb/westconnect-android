package com.ace.westconnect

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DmMessage(
    val id: String, val subjectId: String, val senderUid: String,
    val senderName: String, val body: String, val created: String,
    val editedAt: String = "", val seenAt: String = "", val replyTo: String = "",
    val fileUrl: String = "", val fileName: String = "",
    val pinned: Boolean = false, val answered: Boolean = false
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

    private fun str(o: JSONObject, key: String): String {
        if (o.isNull(key)) return ""
        return o.opt(key)?.toString() ?: ""
    }

    private fun parseMessage(o: JSONObject): DmMessage? {
        val id = str(o, "id")
        if (id.isEmpty()) return null
        return DmMessage(
            id = id,
            subjectId = str(o, "subject_id"),
            senderUid = str(o, "sender_uid"),
            senderName = str(o, "sender_name"),
            body = o.optString("body", ""),
            created = o.optString("created_at", ""),
            editedAt = str(o, "edited_at"),
            seenAt = str(o, "seen_at"),
            replyTo = str(o, "reply_to"),
            fileUrl = str(o, "file_url"),
            fileName = str(o, "file_name"),
            pinned = o.optBoolean("pinned", false),
            answered = o.optBoolean("answered", false)
        )
    }

    private const val FULL_COLS = "id,subject_id,sender_uid,sender_name,body,created_at,edited_at,seen_at,reply_to,file_url,file_name,pinned,answered"
    private const val OLD_COLS = "id,subject_id,sender_uid,sender_name,body,created_at"

    fun messages(subjectId: String): List<DmMessage> {
        val q = "/rest/v1/messages?select=" + FULL_COLS + "&subject_id=eq." +
            enc(subjectId) + "&order=created_at.asc&limit=200"
        val qOld = "/rest/v1/messages?select=" + OLD_COLS + "&subject_id=eq." +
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
        val q = "/rest/v1/messages?select=" + FULL_COLS + "&subject_id=in.(" +
            ids + ")&order=created_at.desc&limit=400"
        val qOld = "/rest/v1/messages?select=" + OLD_COLS + "&subject_id=in.(" +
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

    fun sendMessage(
        subjectId: String, body: String, senderName: String,
        replyTo: String? = null, replyText: String? = null,
        fileUrl: String? = null, fileName: String? = null
    ) {
        val full = JSONObject()
            .put("subject_id", subjectId)
            .put("body", body)
            .put("sender_name", senderName)
        if (!replyTo.isNullOrEmpty()) {
            val n = replyTo.toLongOrNull()
            if (n != null) full.put("reply_to", n)
        }
        if (!fileUrl.isNullOrEmpty()) {
            full.put("file_url", fileUrl)
            full.put("file_name", fileName ?: "file")
        }
        try {
            call("POST", "/rest/v1/messages", full.toString(), "return=representation")
        } catch (e: Exception) {
            if (e !is NotSetUp) throw e
            var legacyBody = body
            if (!replyText.isNullOrBlank()) legacyBody = "\u21AA " + replyText.take(80) + "\n" + legacyBody
            if (!fileUrl.isNullOrEmpty()) legacyBody = (if (legacyBody.isBlank()) "" else legacyBody + " ") + fileUrl
            if (legacyBody.isBlank()) legacyBody = "."
            val row = JSONObject()
                .put("subject_id", subjectId)
                .put("body", legacyBody)
                .put("sender_name", senderName)
            call("POST", "/rest/v1/messages", row.toString(), "return=representation")
        }
    }

    fun editMessage(id: String, body: String) {
        val row = JSONObject().put("body", body).put("edited_at", Instant.now().toString())
        try {
            call("PATCH", "/rest/v1/messages?id=eq." + enc(id), row.toString(), "return=representation")
        } catch (e: Exception) {
            if (e !is NotSetUp) throw e
            call(
                "PATCH", "/rest/v1/messages?id=eq." + enc(id),
                JSONObject().put("body", body).toString(), "return=representation"
            )
        }
    }

    fun markSeen(messageIds: List<String>) {
        if (messageIds.isEmpty()) return
        try {
            val ids = messageIds.joinToString(",") { enc(it) }
            val row = JSONObject().put("seen_at", Instant.now().toString())
            call("PATCH", "/rest/v1/messages?id=in.(" + ids + ")", row.toString(), "return=minimal")
        } catch (e: Exception) {
        }
    }

    fun setTyping(subjectId: String, uid: String): Boolean {
        return try {
            val row = JSONObject()
                .put("typing_uid", uid)
                .put("typing_at", Instant.now().toString())
            call("PATCH", "/rest/v1/subjects?id=eq." + enc(subjectId), row.toString(), "return=minimal")
            true
        } catch (e: Exception) {
            false
        }
    }

    fun typing(subjectId: String): Pair<String, String>? {
        return try {
            val raw = call(
                "GET",
                "/rest/v1/subjects?select=typing_uid,typing_at&id=eq." + enc(subjectId)
            )
            val arr = parseArray(raw)
            val o = if (arr.length() > 0) arr.optJSONObject(0) else null
            if (o == null) null else str(o, "typing_uid") to str(o, "typing_at")
        } catch (e: Exception) {
            null
        }
    }

    fun setPinned(subjectId: String, messageId: String, pinned: Boolean): Boolean {
        return try {
            if (pinned) {
                call(
                    "PATCH",
                    "/rest/v1/messages?subject_id=eq." + enc(subjectId) + "&pinned=eq.true",
                    JSONObject().put("pinned", false).toString(),
                    "return=minimal"
                )
            }
            call(
                "PATCH",
                "/rest/v1/messages?id=eq." + enc(messageId),
                JSONObject().put("pinned", pinned).toString(),
                "return=minimal"
            )
            true
        } catch (e: Exception) {
            false
        }
    }

    fun setAnswered(messageId: String): Boolean {
        return try {
            call(
                "PATCH",
                "/rest/v1/messages?id=eq." + enc(messageId),
                JSONObject().put("answered", true).toString(),
                "return=minimal"
            )
            true
        } catch (e: Exception) {
            false
        }
    }

    fun report(klass: String, reporter: String, reason: String): Boolean {
        return try {
            val row = JSONObject()
                .put("reporter", reporter)
                .put("reason", reason.take(300))
                .put("class", klass)
                .put("status", "open")
            call("POST", "/rest/v1/reports", row.toString(), "return=minimal")
            true
        } catch (e: Exception) {
            false
        }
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
            val mid = str(o, "message_id")
            val uid = str(o, "uid")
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

fun dmIsHelper(subject: Subject, me: Member): Boolean {
    val uid = Wc.uid ?: ""
    val uidMatch = subject.helperUid.isNotEmpty() &&
        (subject.helperUid == uid || Wc.uidAliases.contains(subject.helperUid))
    val nameMatch = subject.helperName.trim().isNotEmpty() &&
        subject.helperName.trim().equals(me.name.trim(), ignoreCase = true)
    return uidMatch || nameMatch
}

fun dmCanPin(subject: Subject, me: Member): Boolean {
    return dmIsHelper(subject, me) || me.role == "admin" || me.role == "subadmin" || isSuper(me)
}

fun dmWithLabel(s: Subject): String {
    val name = s.helperName.trim()
    return if (name.isEmpty()) "with a helper" else "with " + name
}

fun dmPreview(msg: DmMessage?): String {
    if (msg == null) return "No messages yet"
    var clean = msg.body.replace("\n", " ").trim()
    if (clean.isEmpty()) clean = if (!msg.fileUrl.isEmpty()) "attachment" else ""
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

fun dmAgeHours(iso: String): Double {
    return try {
        (System.currentTimeMillis() - Instant.parse(iso).toEpochMilli()) / 3600000.0
    } catch (e: Exception) {
        0.0
    }
}

val DM_PROFANITY = listOf(
    "fuck", "fucking", "shit", "bitch", "asshole", "bastard", "dick", "piss", "slut", "whore", "cunt",
    "\u0643\u0644\u0628", "\u062d\u0642\u064a\u0631", "\u063a\u0628\u064a", "\u0632\u0641\u062a", "\u062e\u0631\u0627", "\u062a\u0628\u0627"
)

fun dmProfanity(text: String): Pair<String, Boolean> {
    var out = text
    var changed = false
    for (w in DM_PROFANITY) {
        try {
            val re = Regex("(?i)(?<![\\p{L}\\p{N}])" + Regex.escape(w) + "(?![\\p{L}\\p{N}])")
            if (re.containsMatchIn(out)) {
                changed = true
                out = re.replace(out) { m -> "*".repeat(m.value.length.coerceAtLeast(1)) }
            }
        } catch (e: Exception) {
        }
    }
    return out to changed
}

fun dmTeacherFor(ctx: Context, klass: String, subject: String): String {
    return try {
        val sp = ctx.getSharedPreferences("westconnect_prefs", Context.MODE_PRIVATE)
        val raw = sp.getString("classlink_teachers", null) ?: return ""
        val o = JSONObject(raw)
        val a = o.optString(klass + "|" + subject, "").trim()
        if (a.isNotEmpty()) return a
        o.optString(subject, "").trim()
    } catch (e: Exception) {
        ""
    }
}

object DmPrefs {
    private const val PREFS = "westconnect_subjects"
    private fun sp(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun setOf(ctx: Context, key: String): MutableSet<String> {
        return try {
            (sp(ctx).getStringSet(key, emptySet<String>()) ?: emptySet<String>()).toMutableSet()
        } catch (e: Exception) {
            HashSet()
        }
    }

    fun muted(ctx: Context): Set<String> = setOf(ctx, "dm_muted")
    fun isMuted(ctx: Context, id: String): Boolean = muted(ctx).contains(id)
    fun toggleMuted(ctx: Context, id: String): Boolean {
        val s = setOf(ctx, "dm_muted")
        val now = if (s.contains(id)) { s.remove(id); false } else { s.add(id); true }
        try { sp(ctx).edit().putStringSet("dm_muted", s).apply() } catch (e: Exception) {}
        return now
    }

    fun archived(ctx: Context): Set<String> = setOf(ctx, "dm_archived")
    fun isArchived(ctx: Context, id: String): Boolean = archived(ctx).contains(id)
    fun toggleArchived(ctx: Context, id: String): Boolean {
        val s = setOf(ctx, "dm_archived")
        val now = if (s.contains(id)) { s.remove(id); false } else { s.add(id); true }
        try { sp(ctx).edit().putStringSet("dm_archived", s).apply() } catch (e: Exception) {}
        return now
    }

    fun answered(ctx: Context): Set<String> = setOf(ctx, "dm_answered_subjects")
    fun isAnswered(ctx: Context, id: String): Boolean = answered(ctx).contains(id)
    fun markAnswered(ctx: Context, id: String) {
        val s = setOf(ctx, "dm_answered_subjects")
        s.add(id)
        try { sp(ctx).edit().putStringSet("dm_answered_subjects", s).apply() } catch (e: Exception) {}
    }
    fun clearAnswered(ctx: Context, id: String) {
        val s = setOf(ctx, "dm_answered_subjects")
        s.remove(id)
        try { sp(ctx).edit().putStringSet("dm_answered_subjects", s).apply() } catch (e: Exception) {}
    }

    fun clearedTime(ctx: Context, id: String): String {
        return try { sp(ctx).getString("dm_cleared_" + id, "") ?: "" } catch (e: Exception) { "" }
    }
    fun clearForMe(ctx: Context, id: String, iso: String) {
        val stamp = if (iso.isBlank()) Instant.now().toString() else iso
        try { sp(ctx).edit().putString("dm_cleared_" + id, stamp).apply() } catch (e: Exception) {}
    }

    fun addLocalReport(ctx: Context, text: String) {
        try {
            val cur = sp(ctx).getString("dm_local_reports", "[]") ?: "[]"
            val arr = try { JSONArray(cur) } catch (e: Exception) { JSONArray() }
            arr.put(JSONObject().put("text", text).put("at", Instant.now().toString()))
            sp(ctx).edit().putString("dm_local_reports", arr.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun readState(ctx: Context, key: String): String {
        return try { sp(ctx).getString(key, "") ?: "" } catch (e: Exception) { "" }
    }
    fun writeState(ctx: Context, key: String, value: String) {
        try { sp(ctx).edit().putString(key, value).apply() } catch (e: Exception) {}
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
        val cleared = DmPrefs.clearedTime(ctx, subjectId)
        if (cleared.isNotEmpty() && last.created <= cleared) return false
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

    private fun post(ctx: Context, text: String, subId: String, badge: Int = 1) {
        ensureChannel(ctx)
        val tap = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("WestConnect")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(tap)
            .setNumber(badge)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        val nm = NotificationManagerCompat.from(ctx)
        if (nm.areNotificationsEnabled()) {
            val nid = 9100 + ((subId.hashCode() and 0x7fffffff) % 700)
            nm.notify(nid, builder.build())
        }
    }

    fun notifyNew(ctx: Context, fromName: String, body: String, subjectId: String) {
        try {
            if (DmPrefs.isMuted(ctx, subjectId)) return
            if (QuietHours.isQuietNow(ctx)) return
            val clean = body.replace("\n", " ").trim()
            val snippet = if (clean.length > 50) clean.take(50) else clean
            post(ctx, "New message from " + fromName + ": " + snippet, subjectId)
        } catch (e: Exception) {
        }
    }

    fun notifyNudge(ctx: Context, subjectName: String, subjectId: String) {
        try {
            if (DmPrefs.isMuted(ctx, subjectId)) return
            if (QuietHours.isQuietNow(ctx)) return
            post(ctx, "Unanswered question in " + subjectName, subjectId + "n")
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
            if (DmPrefs.isMuted(ctx, s.id)) continue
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
    private val sendingIds: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    fun isSending(id: String): Boolean = sendingIds.contains(id)

    fun claim(id: String): Boolean = sendingIds.add(id)

    fun release(id: String) {
        sendingIds.remove(id)
    }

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
        sendingIds.remove(id)
    }

    fun byId(ctx: Context, id: String): ScheduledMsg? = list(ctx).firstOrNull { it.id == id }

    private fun alarmPending(ctx: Context, id: String): PendingIntent {
        val intent = Intent(ctx, SubjectAlarmReceiver::class.java)
            .setAction(SubjectAlarmReceiver.ACTION_SEND)
            .putExtra("id", id)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(ctx, id.hashCode(), intent, flags)
    }

    fun canExact(ctx: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                am.canScheduleExactAlarms()
            } else {
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    fun openExactSettings(ctx: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val intent = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.parse("package:" + ctx.packageName))
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(intent)
            }
        } catch (e: Exception) {
        }
    }

    fun schedule(ctx: Context, id: String, at: Long): Boolean {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = alarmPending(ctx, id)
            am.cancel(pi)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                try {
                    val show = PendingIntent.getActivity(
                        ctx, 0, Intent(ctx, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
                    return true
                } catch (e: Exception) {
                }
            }
            if (canExact(ctx)) {
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                    return true
                } catch (e: Exception) {
                }
            }
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            return false
        } catch (e: Exception) {
            return false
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

object ScheduledSender {
    private const val BASE = "https://wwomsattpwhyddvweutj.supabase.co"
    private const val KEY = "sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V"

    private fun postOnce(token: String, msg: ScheduledMsg): Int {
        val row = JSONObject()
            .put("subject_id", msg.subjectId)
            .put("body", msg.body)
            .put("sender_name", msg.senderName)
        val conn = URL(BASE + "/rest/v1/messages").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        conn.setRequestProperty("apikey", KEY)
        conn.setRequestProperty("Accept", "application/json")
        if (token.isNotEmpty()) conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.setRequestProperty("Prefer", "return=representation")
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(row.toString().toByteArray()) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        try {
            stream?.bufferedReader()?.use { it.readText() }
        } catch (e: Exception) {
        }
        return code
    }

    fun send(ctx: Context, msg: ScheduledMsg): Boolean {
        if (ScheduledStore.byId(ctx, msg.id) == null) return false
        if (!ScheduledStore.claim(msg.id)) return false
        var ok = false
        try {
            if (!Wc.restoreSession(ctx)) return false
            val code = postOnce(Wc.token ?: "", msg)
            if (code in 200..299) {
                ok = true
            } else if (code == 401 || code == 403) {
                if (Wc.refreshSession(ctx)) {
                    val retry = postOnce(Wc.token ?: "", msg)
                    if (retry in 200..299) ok = true
                }
            }
        } catch (e: Exception) {
        } finally {
            if (ok) {
                ScheduledStore.remove(ctx, msg.id)
            } else {
                ScheduledStore.release(msg.id)
            }
        }
        return ok
    }
}

class SubjectAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val id = intent?.getStringExtra("id") ?: return
        if (intent?.action != ACTION_SEND) return
        if (ScheduledStore.isSending(id)) return
        val pending = goAsync()
        val appCtx = context.applicationContext
        Thread {
            try {
                val msg = ScheduledStore.byId(appCtx, id)
                if (msg != null) ScheduledSender.send(appCtx, msg)
            } catch (e: Exception) {
            } finally {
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

object DmNudge {
    fun schedule(ctx: Context, subject: Subject, last: DmMessage, isHelper: Boolean) {
        try {
            if (!isHelper) return
            if (dmMine(last)) return
            if (DmPrefs.isMuted(ctx, subject.id)) return
            if (DmPrefs.isAnswered(ctx, subject.id)) return
            val created = Instant.parse(last.created).toEpochMilli()
            val fireAt = maxOf(created + 24L * 3600L * 1000L, System.currentTimeMillis() + 60L * 1000L)
            val stamp = last.id + ":" + fireAt
            if (DmPrefs.readState(ctx, "nudge_sched_" + subject.id) == stamp) return
            DmPrefs.writeState(ctx, "nudge_sched_" + subject.id, stamp)
            val intent = Intent(ctx, SubjectNudgeReceiver::class.java)
                .setAction(SubjectNudgeReceiver.ACTION_NUDGE)
                .putExtra("subjectId", subject.id)
                .putExtra("subjectName", subject.name)
            val pi = PendingIntent.getBroadcast(
                ctx, subject.id.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, pi)
        } catch (e: Exception) {
        }
    }
}

class SubjectNudgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_NUDGE) return
        val sid = intent.getStringExtra("subjectId") ?: return
        val name = intent.getStringExtra("subjectName") ?: "subject"
        val pending = goAsync()
        Thread {
            try {
                runNudge(context, sid, name)
            } catch (e: Exception) {
            } finally {
                try {
                    pending.finish()
                } catch (e: Exception) {
                }
            }
        }.start()
    }

    private fun runNudge(context: Context, sid: String, name: String) {
        if (DmPrefs.isMuted(context, sid)) return
        if (DmPrefs.isAnswered(context, sid)) return
        if (!Wc.restoreSession(context)) return
        val msgs = try {
            DmApi.messages(sid)
        } catch (e: Exception) {
            if (Wc.refreshSession(context)) DmApi.messages(sid) else emptyList()
        }
        val last = msgs.lastOrNull() ?: return
        if (dmMine(last)) return
        if (dmAgeHours(last.created) < 24.0) return
        SubjectAlerts.notifyNudge(context, name, sid)
    }

    companion object {
        const val ACTION_NUDGE = "com.ace.westconnect.action.DM_NUDGE"
    }
}

fun dmReadFile(ctx: Context, uri: Uri): PickedFile? {
    return try {
        val cr = ctx.contentResolver
        var name = "file"
        var size = -1L
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni) ?: "file"
                val si = c.getColumnIndex(OpenableColumns.SIZE)
                if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
            }
        }
        if (size > 5L * 1024 * 1024) return null
        val mime = cr.getType(uri) ?: "application/octet-stream"
        if (mime.startsWith("image/")) return readPickedImage(ctx, uri)
        val bytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.size > 5 * 1024 * 1024) return null
        PickedFile(name, mime, bytes)
    } catch (e: Exception) {
        null
    }
}

fun dmHighlight(text: String, query: String, pal: WcPalette): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    return try {
        val low = text.lowercase()
        val q = query.lowercase()
        buildAnnotatedString {
            var start = 0
            while (start < text.length) {
                val i = low.indexOf(q, start)
                if (i < 0) {
                    append(text.substring(start))
                    break
                }
                if (i > start) append(text.substring(start, i))
                withStyle(SpanStyle(background = pal.accent.copy(alpha = 0.45f), color = pal.txt)) {
                    append(text.substring(i, i + q.length))
                }
                start = i + q.length
            }
        }
    } catch (e: Exception) {
        AnnotatedString(text)
    }
}


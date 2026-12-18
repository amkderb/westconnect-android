package com.ace.westconnect
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
object ChatBadge {
var count by mutableStateOf(0)
var known by mutableStateOf(false)
}
data class ChatConv(
val key: String,
val name: String,
val uid: String,
val helperSide: Boolean,
val subjects: List<Subject>,
val messages: List<DmMessage>,
val last: DmMessage?,
val unread: Int,
val muted: Boolean,
val archived: Boolean,
val answered: Boolean
)
class ChatInboxState {
var convs by mutableStateOf<List<ChatConv>>(emptyList())
var loading by mutableStateOf(true)
var note by mutableStateOf<String?>(null)
var openKey by mutableStateOf<String?>(null)
}
fun chatParse(iso: String): Instant? {
val t = iso.trim()
if (t.isEmpty()) return null
val a = try { Instant.parse(t) } catch (e: Exception) { null }
if (a != null) return a
val b = try { OffsetDateTime.parse(t).toInstant() } catch (e: Exception) { null }
if (b != null) return b
if (t.length >= 19) {
val core = t.take(19)
if (!core.endsWith("Z")) {
val c = try { Instant.parse(core + "Z") } catch (e: Exception) { null }
if (c != null) return c
}
}
return null
}
fun chatTimeMs(iso: String): Long = chatParse(iso)?.toEpochMilli() ?: 0L
fun chatMsgTime(iso: String): String {
val t = chatParse(iso) ?: return ""
return DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(t)
}
fun chatSortMsgs(list: List<DmMessage>): List<DmMessage> =
list.sortedWith(compareBy({ chatTimeMs(it.created) }, { it.id.toLongOrNull() ?: 0L }))
fun chatDayKey(iso: String): String {
val t = chatParse(iso) ?: return iso.take(10)
return DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault()).format(t)
}
fun chatDayLabel(iso: String): String {
val t = chatParse(iso) ?: return ""
val zone = ZoneId.systemDefault()
val day = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zone).format(t)
val today = LocalDate.now().toString()
val yday = LocalDate.now().minusDays(1).toString()
return when (day) {
today -> "Today"
yday -> "Yesterday"
else -> DateTimeFormatter.ofPattern("d MMM", Locale.UK).withZone(zone).format(t)
}
}
fun chatListTime(iso: String): String {
val t = chatParse(iso) ?: return ""
val zone = ZoneId.systemDefault()
val day = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zone).format(t)
val today = LocalDate.now().toString()
val yday = LocalDate.now().minusDays(1).toString()
return when (day) {
today -> DateTimeFormatter.ofPattern("HH:mm").withZone(zone).format(t)
yday -> "Yesterday"
else -> DateTimeFormatter.ofPattern("dd/MM").withZone(zone).format(t)
}
}
object ChatSeen {
fun clearTime(ctx: Context, key: String): String = DmPrefs.readState(ctx, "dm_cleared_conv_" + key)
fun clearForMe(ctx: Context, key: String, iso: String) {
val stamp = if (iso.isBlank()) Instant.now().toString() else iso
DmPrefs.writeState(ctx, "dm_cleared_conv_" + key, stamp)
}
fun baseline(ctx: Context, key: String, subjects: List<Subject>): String {
val conv = DmPrefs.readState(ctx, "conv_seen_time_" + key)
if (conv.isNotEmpty()) return conv
var best = ""
var bestMs = 0L
for (s in subjects) {
val t = SubjectSeen.seenTime(ctx, s.id)
if (t.isNotEmpty()) {
val ms = chatTimeMs(t)
if (ms >= bestMs) {
bestMs = ms
best = t
}
}
}
return best
}
fun mark(ctx: Context, key: String, msg: DmMessage?) {
if (msg == null) return
try {
ctx.getSharedPreferences("westconnect_subjects", Context.MODE_PRIVATE).edit()
.putString("conv_seen_time_" + key, msg.created)
.putString("conv_seen_id_" + key, msg.id)
.apply()
} catch (e: Exception) {
}
}
fun countUnread(ctx: Context, key: String, subjects: List<Subject>, messages: List<DmMessage>): Int {
if (messages.isEmpty()) return 0
val cleared = clearTime(ctx, key)
val clearedMs = if (cleared.isEmpty()) 0L else chatTimeMs(cleared)
val seen = baseline(ctx, key, subjects)
val seenMs = if (seen.isEmpty()) 0L else chatTimeMs(seen)
var n = 0
for (m in messages) {
if (dmMine(m)) continue
val ms = chatTimeMs(m.created)
if (clearedMs > 0 && ms <= clearedMs) continue
if (seen.isEmpty() || ms > seenMs) n++
}
return n
}
}
fun chatSetMuted(ctx: Context, key: String, subjectIds: List<String>, on: Boolean) {
try {
val sp = ctx.getSharedPreferences("westconnect_subjects", Context.MODE_PRIVATE)
val s = (sp.getStringSet("dm_muted", emptySet<String>()) ?: emptySet<String>()).toMutableSet()
if (on) {
s.add(key)
for (id in subjectIds) s.add(id)
} else {
s.remove(key)
for (id in subjectIds) s.remove(id)
}
sp.edit().putStringSet("dm_muted", s).apply()
} catch (e: Exception) {
}
}
fun chatIsHelper(s: Subject, myName: String): Boolean {
val uid = Wc.uid ?: ""
val uidMatch = s.helperUid.isNotEmpty() &&
(s.helperUid == uid || Wc.uidAliases.contains(s.helperUid))
val nameMatch = s.helperName.trim().isNotEmpty() &&
s.helperName.trim().equals(myName.trim(), ignoreCase = true)
return uidMatch || nameMatch
}
fun chatLoadSubjects(myName: String, klass: String): List<Subject> {
val out = ArrayList<Subject>()
val seen = HashSet<String>()
for (s in SubjectsApi.subjects(klass)) {
if (seen.add(s.id)) out.add(s)
}
try {
for (s in SubjectsApi.subjects(null)) {
if (chatIsHelper(s, myName) && seen.add(s.id)) out.add(s)
}
} catch (e: Exception) {
}
return out
}
fun chatHelperKey(uid: String, name: String): String {
return if (uid.isNotBlank()) "u:" + uid else "n:" + name.trim().lowercase()
}
fun chatExcluded(uid: String, name: String, myName: String, helperUids: Set<String>): Boolean {
if (uid.isNotBlank() && (uid == (Wc.uid ?: "") || Wc.uidAliases.contains(uid))) return true
if (uid.isNotBlank() && helperUids.contains(uid)) return true
if (uid.isBlank() && name.trim().equals(myName.trim(), ignoreCase = true)) return true
return false
}
fun chatHelperPartition(
myName: String,
helperUids: Set<String>,
subjects: List<Subject>,
msgsBySubject: Map<String, List<DmMessage>>
): Map<String, List<DmMessage>> {
val out = LinkedHashMap<String, ArrayList<DmMessage>>()
for (s in subjects) {
val list = msgsBySubject[s.id] ?: emptyList()
val byId = HashMap<String, DmMessage>()
for (m in list) byId[m.id] = m
var lastOtherKey: String? = null
for (m in list) {
if (dmMine(m)) {
var k: String? = null
if (m.replyTo.isNotBlank()) {
val q = byId[m.replyTo]
if (q != null && !dmMine(q) && !chatExcluded(q.senderUid, q.senderName, myName, helperUids)) {
k = chatHelperKey(q.senderUid, q.senderName)
}
}
if (k == null) k = lastOtherKey
if (k != null) out.getOrPut(k) { ArrayList() }.add(m)
} else {
if (chatExcluded(m.senderUid, m.senderName, myName, helperUids)) continue
val k = chatHelperKey(m.senderUid, m.senderName)
out.getOrPut(k) { ArrayList() }.add(m)
lastOtherKey = k
}
}
}
val sorted = LinkedHashMap<String, List<DmMessage>>()
for ((k, v) in out) sorted[k] = chatSortMsgs(v)
return sorted
}
fun chatBuildConvs(
ctx: Context,
myName: String,
klass: String,
all: List<Subject>,
msgsBySubject: Map<String, List<DmMessage>>
): List<ChatConv> {
val out = ArrayList<ChatConv>()
val helperSubjects = all.filter { chatIsHelper(it, myName) }.sortedBy { it.name.lowercase() }
val studentSubjects = all.filter { !chatIsHelper(it, myName) && it.klass == klass }
val helperUids = all.map { it.helperUid }.filter { it.isNotBlank() }.toSet()
val groups = LinkedHashMap<String, ArrayList<Subject>>()
for (s in studentSubjects.sortedBy { it.name.lowercase() }) {
val key = when {
s.helperUid.isNotBlank() -> "h:" + s.helperUid
s.helperName.isNotBlank() -> "hn:" + s.helperName.trim().lowercase()
else -> "none:" + s.id
}
groups.getOrPut(key) { ArrayList() }.add(s)
}
for ((key, subs) in groups) {
val ss = subs.sortedBy { it.name.lowercase() }
val name = ss.map { it.helperName.trim() }.firstOrNull { it.isNotEmpty() } ?: "No helper yet"
val uid = ss.map { it.helperUid }.firstOrNull { it.isNotBlank() } ?: ""
val allMsgs = chatSortMsgs(ss.flatMap { msgsBySubject[it.id] ?: emptyList() })
val cleared = ChatSeen.clearTime(ctx, key)
val visible = if (cleared.isEmpty()) allMsgs else allMsgs.filter { chatTimeMs(it.created) > chatTimeMs(cleared) }
val unread = ChatSeen.countUnread(ctx, key, ss, allMsgs)
val muted = DmPrefs.isMuted(ctx, key) || (ss.isNotEmpty() && ss.all { DmPrefs.isMuted(ctx, it.id) })
out.add(
ChatConv(
key = key, name = name, uid = uid, helperSide = false,
subjects = ss, messages = visible, last = visible.lastOrNull(), unread = unread,
muted = muted,
archived = DmPrefs.isArchived(ctx, key) || ss.any { DmPrefs.isArchived(ctx, it.id) },
answered = DmPrefs.isAnswered(ctx, key) || ss.any { DmPrefs.isAnswered(ctx, it.id) }
)
)
}
if (helperSubjects.isNotEmpty()) {
val part = chatHelperPartition(myName, helperUids, helperSubjects, msgsBySubject)
for ((key, msgs) in part) {
if (msgs.isEmpty()) continue
val nm = msgs.lastOrNull { !dmMine(it) && it.senderName.isNotBlank() }?.senderName?.trim()
?: msgs.lastOrNull { it.senderName.isNotBlank() }?.senderName?.trim()
?: "Student"
val uid = if (key.startsWith("u:")) key.substring(2) else ""
val cleared = ChatSeen.clearTime(ctx, key)
val visible = if (cleared.isEmpty()) msgs else msgs.filter { chatTimeMs(it.created) > chatTimeMs(cleared) }
val unread = ChatSeen.countUnread(ctx, key, helperSubjects, msgs)
out.add(
ChatConv(
key = key, name = nm, uid = uid, helperSide = true,
subjects = helperSubjects, messages = visible, last = visible.lastOrNull(),
unread = unread,
muted = DmPrefs.isMuted(ctx, key),
archived = DmPrefs.isArchived(ctx, key),
answered = DmPrefs.isAnswered(ctx, key)
)
)
}
}
out.sortWith(
compareByDescending<ChatConv> { if (it.last == null) 0L else chatTimeMs(it.last.created) }
.thenBy { it.name.lowercase() }
)
return out
}
object ChatFeed {
private const val BASE = "https://wwomsattpwhyddvweutj.supabase.co"
private const val KEY = "sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V"
private const val FULL_COLS = "id,subject_id,sender_uid,sender_name,body,created_at,edited_at,seen_at,reply_to,file_url,file_name,pinned,answered"
private const val OLD_COLS = "id,subject_id,sender_uid,sender_name,body,created_at"
private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")
private fun call(path: String): String {
Wc.ensureSession()
val conn = URL(BASE + path).openConnection() as HttpURLConnection
conn.requestMethod = "GET"
conn.connectTimeout = 15000
conn.readTimeout = 20000
conn.setRequestProperty("apikey", KEY)
conn.setRequestProperty("Accept", "application/json")
Wc.token?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
val code = conn.responseCode
val stream = if (code in 200..299) conn.inputStream else conn.errorStream
val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
if (code !in 200..299) throw RuntimeException(code.toString() + " " + text.take(200))
return text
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
fun recent(subjectIds: List<String>): List<DmMessage> {
if (subjectIds.isEmpty()) return emptyList()
val ids = subjectIds.joinToString(",") { enc(it) }
val tail = "&subject_id=in.(" + ids + ")&order=created_at.desc&limit=500"
val raw = try {
call("/rest/v1/messages?select=" + FULL_COLS + tail)
} catch (e: Exception) {
try {
call("/rest/v1/messages?select=" + OLD_COLS + tail)
} catch (e2: Exception) {
val low = (e2.message ?: "").lowercase()
if (low.contains("404") || low.contains("400") || low.contains("pgrst205") ||
low.contains("42p01") || low.contains("could not find the table") ||
low.contains("schema cache") || low.contains("does not exist")) {
throw DmApi.NotSetUp()
}
throw e2
}
}
val t = raw.trim()
if (!t.startsWith("[")) return emptyList()
val arr = try { JSONArray(t) } catch (e: Exception) { JSONArray() }
val out = ArrayList<DmMessage>()
for (i in 0 until arr.length()) {
val o = arr.optJSONObject(i) ?: continue
val m = parseMessage(o) ?: continue
out.add(m)
}
return out
}
}
suspend fun chatUnreadTotal(ctx: Context, myName: String, klass: String): Int {
return withContext(Dispatchers.IO) {
val all = chatLoadSubjects(myName, klass)
if (all.isEmpty()) return@withContext 0
val recent = ChatFeed.recent(all.map { it.id })
val bySub = recent.groupBy { it.subjectId }.mapValues { chatSortMsgs(it.value) }
val convs = chatBuildConvs(ctx, myName, klass, all, bySub)
convs.filter { !it.archived }.sumOf { it.unread }
}
}
private suspend fun chatLoadConvMessages(me: Member, conv: ChatConv): List<DmMessage> {
return withContext(Dispatchers.IO) {
val recent = ChatFeed.recent(conv.subjects.map { it.id })
val bySub = recent.groupBy { it.subjectId }.mapValues { chatSortMsgs(it.value) }
if (conv.helperSide) {
val all = try { chatLoadSubjects(me.name, me.klass) } catch (e: Exception) { emptyList() }
val helperUids = all.map { it.helperUid }.filter { it.isNotBlank() }.toSet()
val part = chatHelperPartition(me.name, helperUids, conv.subjects, bySub)
part[conv.key] ?: emptyList()
} else {
chatSortMsgs(conv.subjects.flatMap { bySub[it.id] ?: emptyList() })
}
}
}
@Composable
fun DmInboxTight(
pal: WcPalette,
scale: Float,
me: Member,
onClose: () -> Unit,
initialOpen: Subject? = null
) {
val ctx = LocalContext.current
val st = remember { ChatInboxState() }
var tick by remember { mutableStateOf(0) }
var showArchived by remember { mutableStateOf(false) }
var pendingInit by remember { mutableStateOf(initialOpen) }
val openConv = st.convs.firstOrNull { it.key == st.openKey }
if (openConv != null) {
ConvThreadScreen(
pal = pal, scale = scale, conv = openConv, me = me,
onBack = {
st.openKey = null
tick = tick + 1
}
)
return
}
LaunchedEffect(me.klass, me.name, tick) {
while (true) {
try {
val all = withContext(Dispatchers.IO) { chatLoadSubjects(me.name, me.klass) }
val recent = if (all.isEmpty()) emptyList() else withContext(Dispatchers.IO) { ChatFeed.recent(all.map { it.id }) }
val bySub = recent.groupBy { it.subjectId }.mapValues { chatSortMsgs(it.value) }
val convs = chatBuildConvs(ctx, me.name, me.klass, all, bySub)
st.convs = convs
st.note = null
for (s in all.filter { chatIsHelper(it, me.name) }) {
val last = bySub[s.id]?.lastOrNull()
if (last != null) DmNudge.schedule(ctx, s, last, true)
}
ChatBadge.count = convs.filter { !it.archived }.sumOf { it.unread }
ChatBadge.known = true
val p = pendingInit
if (p != null && st.openKey == null) {
val pick = convs.filter { c -> c.subjects.any { it.id == p.id } }
.sortedByDescending { if (it.last == null) 0L else chatTimeMs(it.last.created) }
.firstOrNull()
if (pick != null) {
st.openKey = pick.key
pendingInit = null
} else {
pendingInit = null
}
}
} catch (e: Exception) {
st.convs = emptyList()
st.note = if (e is DmApi.NotSetUp || e is SubjectsApi.NotSetUp) "Subjects are not set up yet"
else "Could not load chats: " + (e.message ?: "error")
}
st.loading = false
delay(4000)
}
}
BackHandler { onClose() }
val shown = st.convs.filter { showArchived == it.archived }
Box(
modifier = Modifier
.fillMaxSize()
.background(pal.bg)
.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
) {
Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
Row(verticalAlignment = Alignment.CenterVertically) {
Column(modifier = Modifier.weight(1f)) {
Text(
if (showArchived) "Archived" else "Chats",
color = pal.txt, fontSize = 15.5.sp, fontWeight = FontWeight.Bold
)
Text(
if (showArchived) "Hidden chats" else "One chat per person \u00b7 " + me.klass,
color = pal.dim, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
)
}
Box(
modifier = Modifier
.size(34.dp)
.background(
if (showArchived) pal.accent.copy(alpha = 0.2f) else pal.chipBg,
RoundedCornerShape(10.dp)
)
.border(
1.dp,
if (showArchived) pal.accent.copy(alpha = 0.55f) else pal.line,
RoundedCornerShape(10.dp)
)
.clickable { showArchived = !showArchived },
contentAlignment = Alignment.Center
) {
Icon(
imageVector = Icons.Filled.Archive,
contentDescription = if (showArchived) "Show chats" else "Archived",
tint = if (showArchived) pal.accentText else pal.txt,
modifier = Modifier.size(16.dp)
)
}
Spacer(Modifier.width(6.dp))
Box(
modifier = Modifier
.size(34.dp)
.background(pal.strongBg, RoundedCornerShape(10.dp))
.border(1.dp, pal.line, RoundedCornerShape(10.dp))
.clickable { onClose() },
contentAlignment = Alignment.Center
) {
Icon(
imageVector = Icons.Filled.Close,
contentDescription = "Close",
tint = pal.txt,
modifier = Modifier.size(16.dp)
)
}
}
Spacer(Modifier.height(12.dp))
val note = st.note
if (note != null) {
Text(
note,
color = if (note == "Subjects are not set up yet") pal.dim else pal.danger,
fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 8.dp)
)
}
if (st.loading && st.convs.isEmpty() && note == null) {
Text("Loading chats\u2026", color = pal.dim, fontSize = 12.5.sp)
}
if (!st.loading && shown.isEmpty() && note == null) {
Text(
if (showArchived) "No archived chats." else "No chats for " + me.klass + " yet.",
color = pal.dim, fontSize = 12.5.sp
)
}
LazyColumn(
modifier = Modifier.fillMaxSize(),
contentPadding = PaddingValues(vertical = 6.dp)
) {
items(shown, key = { it.key }) { c ->
ChatConvRow(pal = pal, scale = scale, c = c, onOpen = { st.openKey = c.key })
}
}
}
}
}
@Composable
private fun ChatConvRow(pal: WcPalette, scale: Float, c: ChatConv, onOpen: () -> Unit) {
val lastMsg = c.last
Row(
modifier = Modifier
.fillMaxWidth()
.padding(vertical = 3.dp)
.background(pal.cardSolid, RoundedCornerShape(14.dp))
.border(1.dp, pal.line, RoundedCornerShape(14.dp))
.clickable { onOpen() }
.padding(horizontal = 12.dp, vertical = 9.dp),
verticalAlignment = Alignment.CenterVertically
) {
Box(
modifier = Modifier.size(42.dp).background(avatarBrush(c.name), CircleShape),
contentAlignment = Alignment.Center
) {
Text(initials(c.name), color = pal.onAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
}
Spacer(Modifier.width(10.dp))
Column(modifier = Modifier.weight(1f)) {
Row(verticalAlignment = Alignment.CenterVertically) {
Text(
c.name, color = pal.txt, fontSize = (14.5f * scale).sp,
fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
modifier = Modifier.weight(1f)
)
if (c.muted) {
Spacer(Modifier.width(4.dp))
Text("\uD83D\uDD15", fontSize = 10.sp)
}
if (lastMsg != null) {
Spacer(Modifier.width(6.dp))
Text(
chatListTime(lastMsg.created),
color = if (c.unread > 0) pal.accentText else pal.dim,
fontSize = (10.5f * scale).sp,
maxLines = 1
)
}
}
Spacer(Modifier.height(2.dp))
Row(verticalAlignment = Alignment.CenterVertically) {
Text(
if (lastMsg == null) "Say hi to " + c.name else dmPreview(lastMsg),
color = if (lastMsg == null) pal.dim else if (c.unread > 0) pal.txt else pal.dim,
fontSize = (12f * scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
modifier = Modifier.weight(1f)
)
if (c.unread > 0) {
Spacer(Modifier.width(6.dp))
Box(
modifier = Modifier
.background(pal.accent, RoundedCornerShape(999.dp))
.padding(horizontal = 6.dp, vertical = 1.dp)
) {
Text(
if (c.unread > 99) "99+" else c.unread.toString(),
color = pal.onAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold
)
}
}
}
}
}
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConvThreadScreen(
pal: WcPalette,
scale: Float,
conv: ChatConv,
me: Member,
onBack: () -> Unit
) {
val ctx = LocalContext.current
val clipboard = LocalClipboardManager.current
val scope = rememberCoroutineScope()
val listState = rememberLazyListState()
val isHelper = conv.helperSide
val canPin = conv.helperSide || me.role == "admin" || me.role == "subadmin" || isSuper(me)
var msgs by remember(conv.key) { mutableStateOf(conv.messages) }
var note by remember(conv.key) { mutableStateOf<String?>(null) }
var draft by remember(conv.key) { mutableStateOf("") }
var sending by remember(conv.key) { mutableStateOf(false) }
var toDelete by remember(conv.key) { mutableStateOf<DmMessage?>(null) }
var deleteBusy by remember(conv.key) { mutableStateOf(false) }
var deleteError by remember(conv.key) { mutableStateOf<String?>(null) }
var actionMsg by remember(conv.key) { mutableStateOf<DmMessage?>(null) }
var editing by remember(conv.key) { mutableStateOf<DmMessage?>(null) }
var replyTo by remember(conv.key) { mutableStateOf<DmMessage?>(null) }
var reactions by remember(conv.key) { mutableStateOf<List<MsgReaction>>(emptyList()) }
var pending by remember(conv.key) { mutableStateOf<List<ScheduledMsg>>(emptyList()) }
var reloadKey by remember(conv.key) { mutableStateOf(0) }
var schedOpen by remember(conv.key) { mutableStateOf(false) }
var nowMs by remember(conv.key) { mutableStateOf(System.currentTimeMillis()) }
var typingOther by remember(conv.key) { mutableStateOf(false) }
var typingDisabled by remember(conv.key) { mutableStateOf(false) }
var lastTypingAt by remember(conv.key) { mutableStateOf(0L) }
var searchOpen by remember(conv.key) { mutableStateOf(false) }
var searchQuery by remember(conv.key) { mutableStateOf("") }
var headerMenu by remember(conv.key) { mutableStateOf(false) }
var forwardMsg by remember(conv.key) { mutableStateOf<DmMessage?>(null) }
var classSubjects by remember(conv.key) { mutableStateOf<List<Subject>>(emptyList()) }
var loadingSubjects by remember(conv.key) { mutableStateOf(false) }
var postPicker by remember(conv.key) { mutableStateOf(false) }
var classPosts by remember(conv.key) { mutableStateOf<List<Post>>(emptyList()) }
var loadingPosts by remember(conv.key) { mutableStateOf(false) }
var mutedState by remember(conv.key) { mutableStateOf(conv.muted) }
var archivedState by remember(conv.key) { mutableStateOf(conv.archived) }
var answeredState by remember(conv.key) { mutableStateOf(conv.answered) }
var clearedTime by remember(conv.key) { mutableStateOf(ChatSeen.clearTime(ctx, conv.key)) }
val savedSub = DmPrefs.readState(ctx, "conv_subject_" + conv.key)
var selectedSubjectId by remember(conv.key) {
mutableStateOf(
if (conv.subjects.any { it.id == savedSub }) savedSub
else conv.subjects.firstOrNull()?.id ?: ""
)
}
val multiSubject = conv.subjects.size > 1
BackHandler { onBack() }
fun targetSubjectId(): String {
if (conv.subjects.any { it.id == selectedSubjectId }) return selectedSubjectId
return conv.subjects.firstOrNull()?.id ?: ""
}
fun subjectNameFor(id: String): String {
return conv.subjects.firstOrNull { it.id == id }?.name ?: "Subject"
}
fun markConvSeen(visible: List<DmMessage>, fresh: List<DmMessage>) {
val last = visible.lastOrNull()
if (last == null) return
ChatSeen.mark(ctx, conv.key, last)
val bySub = fresh.groupBy { it.subjectId }
for (s in conv.subjects) {
val lm = bySub[s.id]?.lastOrNull() ?: continue
SubjectSeen.mark(ctx, s.id, lm)
}
}
fun refreshMsgs() {
scope.launch {
try {
val fresh = chatLoadConvMessages(me, conv)
msgs = fresh
val cleared = ChatSeen.clearTime(ctx, conv.key)
val visible = if (cleared.isEmpty()) fresh else fresh.filter { chatTimeMs(it.created) > chatTimeMs(cleared) }
markConvSeen(visible, fresh)
} catch (e: Exception) {
}
}
}
LaunchedEffect(conv.key, reloadKey) {
pending = ScheduledStore.list(ctx).filter { p -> conv.subjects.any { it.id == p.subjectId } }
for (p in pending) ScheduledStore.schedule(ctx, p.id, p.at)
var first = true
while (true) {
try {
val fresh = chatLoadConvMessages(me, conv)
val cleared = ChatSeen.clearTime(ctx, conv.key)
val visible = if (cleared.isEmpty()) fresh else fresh.filter { chatTimeMs(it.created) > chatTimeMs(cleared) }
val lastMsg = visible.lastOrNull()
val prevSeen = DmPrefs.readState(ctx, "conv_seen_id_" + conv.key)
val prevTime = DmPrefs.readState(ctx, "conv_seen_time_" + conv.key)
if (!first && lastMsg != null && !dmMine(lastMsg) &&
prevSeen.isNotEmpty() && lastMsg.id != prevSeen &&
(prevTime.isEmpty() || chatTimeMs(lastMsg.created) > chatTimeMs(prevTime))) {
val from = if (lastMsg.senderName.isNotBlank()) lastMsg.senderName else conv.name
SubjectAlerts.notifyNew(ctx, from, lastMsg.body, lastMsg.subjectId.ifEmpty { conv.subjects.firstOrNull()?.id ?: "" })
}
msgs = fresh
note = null
markConvSeen(visible, fresh)
if (isHelper) {
val toMark = fresh.filter { !dmMine(it) && it.seenAt.isEmpty() }.map { it.id }
if (toMark.isNotEmpty()) {
withContext(Dispatchers.IO) { DmApi.markSeen(toMark) }
}
for (s in conv.subjects) {
val sm = fresh.filter { it.subjectId == s.id }.lastOrNull() ?: continue
DmNudge.schedule(ctx, s, sm, true)
}
}
try {
reactions = withContext(Dispatchers.IO) { DmApi.reactions(fresh.map { it.id }) }
} catch (e: Exception) {
if (e is DmApi.NotSetUp) reactions = emptyList()
}
try {
val t = withContext(Dispatchers.IO) { DmApi.typing(targetSubjectId()) }
if (t != null) {
val uid = t.first
val at = t.second
val recent = try {
at.isNotEmpty() && (System.currentTimeMillis() - chatTimeMs(at)) < 8000
} catch (e: Exception) {
false
}
typingOther = recent && uid.isNotEmpty() && uid != (Wc.uid ?: "")
} else {
typingOther = false
}
} catch (e: Exception) {
typingOther = false
}
if (first || lastMsg?.id != prevSeen) {
try {
val total = chatUnreadTotal(ctx, me.name, me.klass)
ChatBadge.count = total
ChatBadge.known = true
} catch (e: Exception) {
}
}
first = false
pending = ScheduledStore.list(ctx).filter { p -> conv.subjects.any { it.id == p.subjectId } }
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
LaunchedEffect(conv.key, pending.map { it.id + ":" + it.at }) {
for (p in pending) {
launch {
val wait = p.at - System.currentTimeMillis()
if (wait > 0) delay(wait)
val cur = ScheduledStore.list(ctx).filter { x -> conv.subjects.any { it.id == x.subjectId } }
if (cur.none { it.id == p.id }) {
pending = cur
reloadKey++
return@launch
}
val ok = withContext(Dispatchers.IO) { ScheduledSender.send(ctx, p) }
pending = ScheduledStore.list(ctx).filter { x -> conv.subjects.any { it.id == x.subjectId } }
if (ok) reloadKey++
}
}
}
LaunchedEffect(conv.key) {
while (true) {
nowMs = System.currentTimeMillis()
delay(1000)
}
}
val clearedNow = clearedTime
val visibleMsgs = msgs.filter { clearedNow.isEmpty() || chatTimeMs(it.created) > chatTimeMs(clearedNow) }
val q = searchQuery.trim()
val shownMsgs = if (q.isEmpty()) visibleMsgs else visibleMsgs.filter {
it.body.contains(q, ignoreCase = true) || it.senderName.contains(q, ignoreCase = true)
}
val pinnedMsg = visibleMsgs.firstOrNull { it.pinned }
val lastId = shownMsgs.lastOrNull()?.id
LaunchedEffect(shownMsgs.size, lastId, pending.size) {
val total = shownMsgs.size + pending.size
if (total > 0) {
try {
listState.animateScrollToItem(total - 1)
} catch (e: Exception) {
}
}
}
fun sendNow() {
val rawText = draft.trim()
if (rawText.isEmpty() || sending) return
val filtered = dmProfanity(rawText)
val text = filtered.first
val ed = editing
val reply = replyTo
val target = targetSubjectId()
if (ed == null && target.isEmpty()) {
note = "No subject picked"
return
}
sending = true
note = if (filtered.second) "Watch the language \u2014 words starred" else null
scope.launch {
try {
if (ed != null) {
withContext(Dispatchers.IO) { DmApi.editMessage(ed.id, text) }
editing = null
draft = ""
} else {
withContext(Dispatchers.IO) {
DmApi.sendMessage(target, text, me.name, replyTo = reply?.id, replyText = reply?.body)
}
draft = ""
replyTo = null
}
refreshMsgs()
} catch (e: Exception) {
note = if (e is DmApi.NotSetUp) "Subjects are not set up yet"
else (if (ed != null) "Could not save: " else "Could not send: ") + (e.message ?: "error")
}
sending = false
}
}
fun sendAttachment(pf: PickedFile, caption: String) {
if (sending) return
val reply = replyTo
val target = targetSubjectId()
if (target.isEmpty()) {
note = "No subject picked"
return
}
sending = true
note = null
scope.launch {
try {
val url = withContext(Dispatchers.IO) {
Wc.uploadAttachment(pf.bytes, pf.name, pf.mime, me.klass)
}
val body = if (caption.trim().isEmpty()) {
if (pf.mime.startsWith("audio/")) "voice note" else if (pf.mime.startsWith("image/")) "photo" else pf.name
} else caption.trim()
withContext(Dispatchers.IO) {
DmApi.sendMessage(
target, body, me.name,
replyTo = reply?.id, replyText = reply?.body,
fileUrl = url, fileName = pf.name
)
}
draft = ""
replyTo = null
refreshMsgs()
} catch (e: Exception) {
note = "Could not send attachment: " + (e.message ?: "error")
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
reactions = withContext(Dispatchers.IO) { DmApi.reactions(msgs.map { it.id }) }
} catch (e: Exception) {
}
} catch (e: Exception) {
note = if (e is DmApi.NotSetUp) "Reactions are not set up yet"
else "Could not react: " + (e.message ?: "error")
}
}
}
fun finishScheduleAt(at: Long) {
val msgText = draft.trim()
if (msgText.isEmpty()) {
note = "Type the message first"
return
}
val target = targetSubjectId()
val ts = conv.subjects.firstOrNull { it.id == target } ?: conv.subjects.firstOrNull()
if (ts == null) {
note = "No subject picked"
return
}
val item = ScheduledMsg(
id = java.util.UUID.randomUUID().toString(),
subjectId = ts.id, subjectName = ts.name,
helperName = if (isHelper) me.name else ts.helperName, senderName = me.name,
body = dmProfanity(msgText).first, at = at
)
ScheduledStore.add(ctx, item)
draft = ""
schedOpen = false
pending = ScheduledStore.list(ctx).filter { x -> conv.subjects.any { it.id == x.subjectId } }
note = null
}
fun finishScheduleIn(secs: Int) {
finishScheduleAt(System.currentTimeMillis() + secs * 1000L)
}
fun finishSchedule(y: Int, mo: Int, d: Int, hh: Int, mm: Int, ss: Int) {
val cal = java.util.Calendar.getInstance()
cal.set(y, mo, d, hh, mm, ss)
cal.set(java.util.Calendar.MILLISECOND, 0)
val at = cal.timeInMillis
if (at <= System.currentTimeMillis()) {
note = "Pick a time in the future"
return
}
finishScheduleAt(at)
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
schedOpen = true
}
fun openDateTimePicker() {
val act = ctx as? android.app.Activity
if (act == null) {
note = "Could not open the date picker"
return
}
val nowCal = java.util.Calendar.getInstance()
val dp = android.app.DatePickerDialog(act, { _, y, mo, d ->
val tp = android.app.TimePickerDialog(act, { _, hh, mm ->
val secInput = android.widget.EditText(act)
secInput.inputType = android.text.InputType.TYPE_CLASS_NUMBER
secInput.filters = arrayOf(android.text.InputFilter.LengthFilter(2))
secInput.hint = "00"
secInput.setText("00")
val secDialog = android.app.AlertDialog.Builder(act)
.setTitle("Seconds (0-59)")
.setView(secInput)
.setPositiveButton("Schedule") { _, _ ->
val ss = (secInput.text?.toString()?.trim()?.toIntOrNull() ?: 0).coerceIn(0, 59)
finishSchedule(y, mo, d, hh, mm, ss)
}
.setNegativeButton("Cancel", null)
.create()
secDialog.show()
}, nowCal.get(java.util.Calendar.HOUR_OF_DAY), nowCal.get(java.util.Calendar.MINUTE), true)
tp.show()
}, nowCal.get(java.util.Calendar.YEAR), nowCal.get(java.util.Calendar.MONTH), nowCal.get(java.util.Calendar.DAY_OF_MONTH))
dp.show()
}
val attachLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
if (uri != null) {
val pf = dmReadFile(ctx, uri)
if (pf == null) note = "Could not read that file (5 MB max)"
else sendAttachment(pf, draft)
}
}
var cameraFile by remember { mutableStateOf<File?>(null) }
val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
try {
if (ok) {
val f = cameraFile
if (f != null && f.exists()) {
val bytes = f.readBytes()
if (bytes.size > 5 * 1024 * 1024) note = "That photo is over 5 MB"
else sendAttachment(PickedFile("camera_" + System.currentTimeMillis() + ".jpg", "image/jpeg", bytes), draft)
try { f.delete() } catch (e: Exception) {}
}
}
} catch (e: Exception) {
note = "Could not read the photo"
}
}
fun openCameraNow() {
try {
val f = File(ctx.cacheDir, "chat_cam_" + System.currentTimeMillis() + ".jpg")
cameraFile = f
val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
takePicture.launch(uri)
} catch (e: Exception) {
note = "Could not open the camera"
}
}
val cameraPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
if (granted) openCameraNow() else note = "Camera permission is needed"
}
fun launchCamera() {
val granted = try {
ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
} catch (e: Exception) {
false
}
if (granted) openCameraNow() else {
try {
cameraPerm.launch(Manifest.permission.CAMERA)
} catch (e: Exception) {
note = "Could not ask for camera permission"
}
}
}
fun openPostPicker() {
postPicker = true
loadingPosts = true
val klassForPosts = conv.subjects.firstOrNull()?.klass ?: me.klass
scope.launch {
try {
classPosts = withContext(Dispatchers.IO) { Wc.posts(klassForPosts, null) }.take(30)
} catch (e: Exception) {
classPosts = emptyList()
}
loadingPosts = false
}
}
fun openForward() {
loadingSubjects = true
scope.launch {
try {
classSubjects = withContext(Dispatchers.IO) { SubjectsApi.subjects(me.klass) }
} catch (e: Exception) {
classSubjects = emptyList()
}
loadingSubjects = false
}
}
val subTitle = conv.subjects.joinToString(" \u00b7 ") { it.name }
val helpName = conv.name.ifBlank { "helper" }
Box(
modifier = Modifier
.fillMaxSize()
.background(pal.bg)
.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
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
Spacer(Modifier.width(8.dp))
Box(
modifier = Modifier.size(34.dp).background(avatarBrush(conv.name), CircleShape),
contentAlignment = Alignment.Center
) {
Text(initials(conv.name), color = pal.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}
Spacer(Modifier.width(8.dp))
Column(modifier = Modifier.weight(1f)) {
Text(
conv.name, color = pal.txt, fontSize = 16.sp, fontWeight = FontWeight.Bold,
maxLines = 1, overflow = TextOverflow.Ellipsis
)
if (subTitle.isNotEmpty()) {
Text(
subTitle, color = pal.dim, fontSize = 11.sp, maxLines = 1,
overflow = TextOverflow.Ellipsis
)
}
}
Box(
modifier = Modifier
.size(32.dp)
.background(pal.chipBg, RoundedCornerShape(10.dp))
.border(1.dp, pal.line, RoundedCornerShape(10.dp))
.clickable { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" },
contentAlignment = Alignment.Center
) { Text("\uD83D\uDD0D", fontSize = 13.sp) }
Spacer(Modifier.width(6.dp))
Box(
modifier = Modifier
.size(32.dp)
.background(pal.chipBg, RoundedCornerShape(10.dp))
.border(1.dp, pal.line, RoundedCornerShape(10.dp))
.clickable { headerMenu = true },
contentAlignment = Alignment.Center
) { Text("\u22EF", color = pal.txt, fontSize = 16.sp) }
}
if (searchOpen) {
Spacer(Modifier.height(6.dp))
OutlinedTextField(
value = searchQuery,
onValueChange = { searchQuery = it.take(60) },
placeholder = { Text("Search this chat", color = pal.dim, fontSize = 12.5.sp) },
singleLine = true,
textStyle = TextStyle(fontSize = 13.sp, color = pal.txt),
modifier = Modifier.fillMaxWidth(),
shape = RoundedCornerShape(12.dp),
colors = outlinedColors(pal)
)
}
if (pinnedMsg != null) {
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier.fillMaxWidth()
.background(pal.accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
.border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
.padding(horizontal = 10.dp, vertical = 6.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text("\uD83D\uDCCC ", fontSize = 11.sp)
Text(
pinnedMsg.body, color = pal.txt, fontSize = 11.5.sp,
maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
)
}
}
if (typingOther) {
Text("typing\u2026", color = pal.accentText, fontSize = 10.5.sp, modifier = Modifier.padding(top = 4.dp))
}
val noteNow = note
if (noteNow != null) {
Spacer(Modifier.height(4.dp))
Text(
noteNow,
color = if (noteNow.contains("not set up yet")) pal.dim else pal.danger,
fontSize = 12.sp
)
}
if (shownMsgs.isEmpty() && pending.isEmpty() && noteNow == null) {
Spacer(Modifier.height(10.dp))
if (q.isNotEmpty()) {
Text("No messages match \"" + q + "\".", color = pal.dim, fontSize = 12.5.sp)
} else if (isHelper) {
Text("Chat with " + helpName, color = pal.dim, fontSize = 12.5.sp)
} else {
Text(
"This is " + helpName + " for " + (subTitle.ifEmpty { "your class" }) + ", ask away",
color = pal.dim, fontSize = 12.5.sp
)
}
}
LazyColumn(
state = listState,
modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp),
contentPadding = PaddingValues(vertical = 4.dp)
) {
itemsIndexed(shownMsgs, key = { _, m -> m.id }) { idx, msg ->
val prev = if (idx > 0) shownMsgs[idx - 1] else null
val newDay = prev == null || chatDayKey(prev.created) != chatDayKey(msg.created)
val mine = dmMine(msg)
val sameSender = prev != null && !newDay && dmMine(prev) == mine
val bubbleShape = if (mine) RoundedCornerShape(
topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp
) else RoundedCornerShape(
topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp
)
Column(
modifier = Modifier.fillMaxWidth().padding(
top = if (idx == 0 || newDay) 4.dp else if (sameSender) 2.dp else 8.dp,
bottom = 2.dp
)
) {
if (newDay) {
val dayLabel = chatDayLabel(msg.created)
if (dayLabel.isNotEmpty()) {
Box(
modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
contentAlignment = Alignment.Center
) {
Text(
dayLabel, color = pal.dim, fontSize = 10.5.sp,
modifier = Modifier
.background(pal.chipBg, RoundedCornerShape(999.dp))
.border(1.dp, pal.line, RoundedCornerShape(999.dp))
.padding(horizontal = 10.dp, vertical = 3.dp)
)
}
}
}
BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
val maxBubble = maxWidth * 0.82f
Column(
modifier = Modifier.align(if (mine) Alignment.TopEnd else Alignment.TopStart),
horizontalAlignment = if (mine) Alignment.End else Alignment.Start
) {
if (multiSubject) {
Text(
subjectNameFor(msg.subjectId),
color = pal.dim, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold,
modifier = Modifier
.padding(bottom = 3.dp, start = 2.dp, end = 2.dp)
.background(pal.chipBg, RoundedCornerShape(999.dp))
.border(1.dp, pal.line, RoundedCornerShape(999.dp))
.padding(horizontal = 7.dp, vertical = 2.dp)
)
}
if (msg.replyTo.isNotEmpty()) {
val quoted = msgs.firstOrNull { it.id == msg.replyTo }
Box(
modifier = Modifier
.widthIn(max = maxBubble)
.background(
if (mine) pal.onAccent.copy(alpha = 0.14f) else pal.chipBg,
RoundedCornerShape(10.dp)
)
.border(1.dp, pal.line, RoundedCornerShape(10.dp))
.padding(horizontal = 8.dp, vertical = 4.dp)
) {
Text(
if (quoted != null) {
(if (dmMine(quoted)) "You" else if (quoted.senderName.isNotBlank()) quoted.senderName else helpName) +
": " + quoted.body.replace("\n", " ").take(70)
} else "Replying to a message",
color = if (mine) pal.onAccent.copy(alpha = 0.85f) else pal.dim,
fontSize = 10.5.sp, maxLines = 2,
overflow = TextOverflow.Ellipsis
)
}
Spacer(Modifier.height(3.dp))
}
Box(
modifier = Modifier
.widthIn(max = maxBubble)
.background(if (mine) pal.accent else pal.cardSolid, bubbleShape)
.border(
1.dp,
if (mine) pal.accent else pal.line,
bubbleShape
)
.combinedClickable(onClick = {}, onLongClick = { actionMsg = msg })
.padding(horizontal = 11.dp, vertical = 7.dp)
) {
Column {
if (msg.body.isNotEmpty()) {
Text(
dmHighlight(msg.body, q, pal),
color = if (mine) pal.onAccent else pal.txt,
fontSize = (13f * scale).sp
)
}
if (msg.fileUrl.isNotEmpty()) {
Spacer(Modifier.height(if (msg.body.isEmpty()) 0.dp else 6.dp))
if (Wc.looksLikeImage(msg.fileUrl, msg.fileName)) {
Box(modifier = Modifier.clickable { openUrl(ctx, msg.fileUrl) }) {
ThumbImage(pal = pal, url = msg.fileUrl, sizeDp = 150)
}
} else if (Wc.looksLikeAudio(msg.fileUrl, msg.fileName)) {
AudioNoteRow(pal = pal, scale = scale, url = msg.fileUrl, label = "Voice note")
} else {
Row(
modifier = Modifier.clickable { openUrl(ctx, msg.fileUrl) },
verticalAlignment = Alignment.CenterVertically
) {
Text("\uD83D\uDCC4", fontSize = 14.sp)
Spacer(Modifier.width(6.dp))
Text(
msg.fileName.ifEmpty { "Open file" },
color = if (mine) pal.onAccent else pal.accentText,
fontSize = 12.sp,
maxLines = 1, overflow = TextOverflow.Ellipsis
)
}
}
}
Spacer(Modifier.height(2.dp))
Row(
modifier = Modifier.align(Alignment.End),
verticalAlignment = Alignment.CenterVertically
) {
if (msg.editedAt.isNotEmpty()) {
Text(
"(edited) ",
color = if (mine) pal.onAccent.copy(alpha = 0.75f) else pal.dim,
fontSize = 9.sp
)
}
Text(
chatMsgTime(msg.created),
color = if (mine) pal.onAccent.copy(alpha = 0.8f) else pal.dim,
fontSize = 9.5.sp
)
if (mine) {
Text(
if (msg.seenAt.isNotEmpty()) " \u2713\u2713" else " \u2713",
color = if (msg.seenAt.isNotEmpty()) pal.onAccent else pal.onAccent.copy(alpha = 0.65f),
fontSize = 9.5.sp,
fontWeight = if (msg.seenAt.isNotEmpty()) FontWeight.Bold else FontWeight.Normal
)
}
if (msg.answered || (answeredState && idx == shownMsgs.lastIndex)) {
Text(
" \u00b7 answered",
color = if (mine) pal.onAccent.copy(alpha = 0.8f) else pal.dim,
fontSize = 9.5.sp
)
}
}
}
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
}
}
}
}
items(pending, key = { "sched_" + it.id }) { s ->
BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
val maxBubble = maxWidth * 0.82f
Column(modifier = Modifier.align(Alignment.TopEnd), horizontalAlignment = Alignment.End) {
Row(verticalAlignment = Alignment.CenterVertically) {
val leftMs = s.at - nowMs
Text(
if (leftMs > 0L) "Sends in " + dmCountdown(leftMs) else "Sending\u2026",
color = if (leftMs > 0L) pal.dim else pal.accentText,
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
pending = ScheduledStore.list(ctx).filter { x -> conv.subjects.any { it.id == x.subjectId } }
},
contentAlignment = Alignment.Center
) { Text("\u00d7", color = pal.dim, fontSize = 13.sp) }
}
if (multiSubject) {
Text(
subjectNameFor(s.subjectId),
color = pal.dim, fontSize = 9.5.sp,
modifier = Modifier.padding(bottom = 2.dp)
)
}
Box(
modifier = Modifier
.widthIn(max = maxBubble)
.background(pal.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
.border(1.dp, pal.line, RoundedCornerShape(16.dp))
.padding(horizontal = 12.dp, vertical = 8.dp)
) {
Text(s.body, color = pal.onAccent.copy(alpha = 0.85f), fontSize = (13f * scale).sp)
}
}
}
}
}
LazyRow(
modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
horizontalArrangement = Arrangement.spacedBy(6.dp),
verticalAlignment = Alignment.CenterVertically,
contentPadding = PaddingValues(end = 12.dp)
) {
val quickAsks = listOf("Homework photo", "What is today homework", "Can you explain this question")
items(quickAsks) { s ->
Box(
modifier = Modifier
.background(pal.chipBg, RoundedCornerShape(999.dp))
.border(1.dp, pal.line, RoundedCornerShape(999.dp))
.clickable {
draft = if (draft.isBlank()) s else draft.trimEnd() + " " + s
}
.padding(horizontal = 10.dp, vertical = 5.dp)
) { Text(s, color = pal.dim, fontSize = 10.5.sp, maxLines = 1) }
}
item {
Box(
modifier = Modifier
.background(pal.chipBg, RoundedCornerShape(999.dp))
.border(1.dp, pal.line, RoundedCornerShape(999.dp))
.clickable { openPostPicker() }
.padding(horizontal = 10.dp, vertical = 5.dp)
) { Text("Attach post", color = pal.accentText, fontSize = 10.5.sp, maxLines = 1) }
}
item {
Box(
modifier = Modifier
.background(pal.chipBg, RoundedCornerShape(999.dp))
.border(1.dp, pal.line, RoundedCornerShape(999.dp))
.clickable { attachLauncher.launch(arrayOf("image/*", "application/pdf")) }
.padding(horizontal = 10.dp, vertical = 5.dp)
) { Text("Photo/PDF", color = pal.accentText, fontSize = 10.5.sp, maxLines = 1) }
}
item {
Box(
modifier = Modifier
.background(pal.chipBg, RoundedCornerShape(999.dp))
.border(1.dp, pal.line, RoundedCornerShape(999.dp))
.clickable { launchCamera() }
.padding(horizontal = 10.dp, vertical = 5.dp)
) { Text("\uD83D\uDCF7", fontSize = 12.sp) }
}
item {
VoiceNoteButton(pal = pal, scale = 0.9f) { vf -> sendAttachment(vf, "") }
}
}
if (multiSubject) {
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
horizontalArrangement = Arrangement.spacedBy(6.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text("Send in", color = pal.dim, fontSize = 10.5.sp)
conv.subjects.forEach { s ->
Chip(
pal = pal, text = s.name, on = s.id == selectedSubjectId, scale = 0.85f,
onClick = {
selectedSubjectId = s.id
DmPrefs.writeState(ctx, "conv_subject_" + conv.key, s.id)
}
)
}
Spacer(Modifier.width(6.dp))
}
}
val edNow = editing
if (edNow != null) {
Row(
modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text("Editing message", color = pal.dim, fontSize = 11.sp, modifier = Modifier.weight(1f))
Box(
modifier = Modifier.clickable { editing = null; draft = "" }.padding(6.dp)
) { Text("Cancel", color = pal.accentText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
}
}
val rp = replyTo
if (rp != null) {
Row(
modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
.background(pal.chipBg, RoundedCornerShape(10.dp))
.border(1.dp, pal.line, RoundedCornerShape(10.dp))
.padding(horizontal = 8.dp, vertical = 5.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text(
"Replying to " + (if (dmMine(rp)) "yourself" else if (rp.senderName.isBlank()) helpName else rp.senderName) +
": " + rp.body.replace("\n", " ").take(50),
color = pal.dim, fontSize = 10.5.sp, maxLines = 1,
overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
)
Box(
modifier = Modifier.clickable { replyTo = null }.padding(4.dp)
) { Text("\u00d7", color = pal.dim, fontSize = 14.sp) }
}
}
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically
) {
OutlinedTextField(
value = draft,
onValueChange = { v ->
draft = v.take(500)
if (!typingDisabled && v.isNotBlank()) {
val now = System.currentTimeMillis()
if (now - lastTypingAt > 2000L) {
lastTypingAt = now
val uid = Wc.uid ?: ""
val tsid = targetSubjectId()
if (uid.isNotEmpty() && tsid.isNotEmpty()) {
scope.launch {
val ok = try {
withContext(Dispatchers.IO) { DmApi.setTyping(tsid, uid) }
} catch (e: Exception) {
false
}
if (!ok) typingDisabled = true
}
}
}
}
},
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
) { Text("\uD83D\uDD52", fontSize = 14.sp) }
Spacer(Modifier.width(6.dp))
val canSend = draft.trim().isNotEmpty() && !sending
Box(
modifier = Modifier
.background(if (canSend) pal.accent else pal.chipBg, RoundedCornerShape(12.dp))
.border(1.dp, if (canSend) pal.accent else pal.line, RoundedCornerShape(12.dp))
.clickable(enabled = canSend) { sendNow() }
.padding(horizontal = 12.dp, vertical = 12.dp)
) {
Text(
if (sending) "\u2026" else if (editing != null) "Save" else "Send",
color = if (canSend) pal.onAccent else pal.dim,
fontSize = 13.sp, fontWeight = FontWeight.SemiBold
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
val actions = DmMessageActions(
onEdit = { actionMsg = null; editing = am; draft = am.body },
onDelete = { actionMsg = null; deleteError = null; toDelete = am },
onCopy = {
actionMsg = null
try { clipboard.setText(AnnotatedString(am.body)); note = "Copied" } catch (e: Exception) { note = "Could not copy" }
},
onReply = {
actionMsg = null
replyTo = am
editing = null
},
onReact = { e -> actionMsg = null; toggleReaction(am.id, e) },
onPin = {
actionMsg = null
scope.launch {
val ok = withContext(Dispatchers.IO) {
DmApi.setPinned(am.subjectId.ifEmpty { targetSubjectId() }, am.id, !am.pinned)
}
note = if (ok) (if (am.pinned) "Unpinned" else "Pinned") else "Could not pin (run SQL v24)"
refreshMsgs()
}
},
onAnswered = {
actionMsg = null
DmPrefs.markAnswered(ctx, conv.key)
answeredState = true
scope.launch {
withContext(Dispatchers.IO) { DmApi.setAnswered(am.id) }
}
note = "Marked answered"
},
onForward = {
actionMsg = null
forwardMsg = am
openForward()
},
onReport = {
actionMsg = null
scope.launch {
val reason = "DM message from " + (if (mineAm) me.name else if (am.senderName.isNotBlank()) am.senderName else helpName) +
" in " + subjectNameFor(am.subjectId) + ": " + am.body.take(200)
val ok = withContext(Dispatchers.IO) { DmApi.report(me.klass, me.name, reason) }
if (!ok) DmPrefs.addLocalReport(ctx, reason)
note = if (ok) "Reported to admin" else "Reports table not matching \u2014 saved locally"
}
},
onClear = {
actionMsg = null
val stamp = visibleMsgs.lastOrNull()?.created ?: Instant.now().toString()
ChatSeen.clearForMe(ctx, conv.key, stamp)
clearedTime = stamp
ChatSeen.mark(ctx, conv.key, visibleMsgs.lastOrNull())
note = "Chat cleared for you"
scope.launch {
try {
ChatBadge.count = chatUnreadTotal(ctx, me.name, me.klass)
ChatBadge.known = true
} catch (e: Exception) {
}
}
}
)
DmActionSheet(
pal = pal, scale = scale, msg = am, mine = mineAm,
isHelper = isHelper, canPin = canPin, myEmoji = myEmoji,
actions = actions, onClose = { actionMsg = null }
)
}
if (headerMenu) {
DmHeaderSheet(
pal = pal, scale = scale,
isHelper = isHelper,
isMuted = mutedState,
isArchived = archivedState,
isAnswered = answeredState,
onAnswered = {
DmPrefs.markAnswered(ctx, conv.key)
answeredState = true
val lastM = visibleMsgs.lastOrNull()
if (lastM != null) {
scope.launch { withContext(Dispatchers.IO) { DmApi.setAnswered(lastM.id) } }
}
headerMenu = false
note = "Marked answered"
},
onMute = {
val next = !mutedState
mutedState = next
chatSetMuted(ctx, conv.key, conv.subjects.map { it.id }, next)
headerMenu = false
note = if (next) "Chat muted" else "Chat unmuted"
},
onArchive = {
archivedState = DmPrefs.toggleArchived(ctx, conv.key)
headerMenu = false
note = if (archivedState) "Chat archived" else "Chat unarchived"
},
onClear = {
val stamp = visibleMsgs.lastOrNull()?.created ?: Instant.now().toString()
ChatSeen.clearForMe(ctx, conv.key, stamp)
clearedTime = stamp
ChatSeen.mark(ctx, conv.key, visibleMsgs.lastOrNull())
headerMenu = false
note = "Chat cleared for you"
},
onClose = { headerMenu = false }
)
}
val fm = forwardMsg
if (fm != null) {
DmForwardSheet(
pal = pal, scale = scale,
subjects = classSubjects.filter { s -> conv.subjects.none { it.id == s.id } },
loading = loadingSubjects,
onPick = { target ->
forwardMsg = null
scope.launch {
try {
withContext(Dispatchers.IO) {
DmApi.sendMessage(
target.id, fm.body, me.name,
fileUrl = fm.fileUrl.ifEmpty { null }, fileName = fm.fileName.ifEmpty { null }
)
}
note = "Forwarded to " + target.name
} catch (e: Exception) {
note = "Could not forward: " + (e.message ?: "error")
}
}
},
onClose = { forwardMsg = null }
)
}
if (postPicker) {
DmPostPickerSheet(
pal = pal, scale = scale,
posts = classPosts, loading = loadingPosts,
onPick = { p ->
postPicker = false
val snippet = p.body.replace("\n", " ").take(140)
draft = (if (draft.isBlank()) "" else draft.trimEnd() + " ") +
"About post by " + p.author + ": " + snippet
},
onClose = { postPicker = false }
)
}
val del = toDelete
if (del != null) {
ConfirmActionSheet(
pal = pal, scale = scale,
title = "Delete this message?",
message = del.body, confirmLabel = "Delete message",
busy = deleteBusy, error = deleteError,
onCancel = {
if (!deleteBusy) { toDelete = null; deleteError = null }
},
onConfirm = {
if (!deleteBusy) {
deleteBusy = true
deleteError = null
scope.launch {
try {
withContext(Dispatchers.IO) { SubjectsApi.deleteMessage(del.id) }
toDelete = null
refreshMsgs()
} catch (e: Exception) {
deleteError = DmApi.errorLine(e)
}
deleteBusy = false
}
}
}
)
}
if (schedOpen) {
DmScheduleSheet(
pal = pal, scale = scale,
onScheduleIn = { secs ->
schedOpen = false
finishScheduleIn(secs)
},
onPickAtTime = { openDateTimePicker() },
onClose = { schedOpen = false }
)
}
}
}

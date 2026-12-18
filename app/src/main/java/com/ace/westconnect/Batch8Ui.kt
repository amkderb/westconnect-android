package com.ace.westconnect

import android.Manifest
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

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
    var showArchived by remember { mutableStateOf(false) }
    val open = st.open
    if (open != null) {
        DmThreadScreen(
            pal = pal, scale = scale, subject = open, me = me,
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
                    val last = withContext(Dispatchers.IO) { DmApi.lastMessages(ids) }
                    st.previews = last
                    for (s in list) {
                        val lm = last[s.id]
                        if (lm != null) DmNudge.schedule(ctx, s, lm, dmIsHelper(s, me))
                    }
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
    val archivedSet = DmPrefs.archived(ctx)
    val mutedSet = DmPrefs.muted(ctx)
    val answeredSet = DmPrefs.answered(ctx)
    val shown = st.subjects.filter { showArchived == archivedSet.contains(it.id) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Subjects", color = pal.txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Tap a subject to message its helper \u00b7 " + me.klass,
                        color = pal.dim, fontSize = 11.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .background(
                            if (showArchived) pal.accent.copy(alpha = 0.2f) else pal.chipBg,
                            RoundedCornerShape(12.dp)
                        )
                        .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                        .clickable { showArchived = !showArchived }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text("Archived", color = if (showArchived) pal.accentText else pal.txt, fontSize = 12.sp)
                }
                Spacer(Modifier.width(6.dp))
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
                    fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            if (st.loading && st.subjects.isEmpty() && note == null) {
                Text("Loading subjects\u2026", color = pal.dim, fontSize = 12.5.sp)
            }
            if (!st.loading && shown.isEmpty() && note == null) {
                Text(
                    if (showArchived) "No archived chats." else "No subjects for " + me.klass + " yet.",
                    color = pal.dim, fontSize = 12.5.sp
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                items(shown, key = { it.id }) { s ->
                    val rawLast = st.previews[s.id]
                    val cleared = DmPrefs.clearedTime(ctx, s.id)
                    val last = if (rawLast != null && cleared.isNotEmpty() && rawLast.created <= cleared) null else rawLast
                    val unread = seenTick >= 0 && SubjectSeen.unread(ctx, s.id, last)
                    val answered = answeredSet.contains(s.id) || (last?.answered == true)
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
                                    s.name, color = pal.txt, fontSize = (14.5f * scale).sp,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (unread) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(modifier = Modifier.size(8.dp).background(pal.accent, CircleShape))
                                }
                                if (answered) {
                                    Spacer(Modifier.width(6.dp))
                                    Text("\u2713", color = pal.accentText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                dmWithLabel(s) + (if (mutedSet.contains(s.id)) " \u00b7 muted" else ""),
                                color = pal.dim, fontSize = (11.5f * scale).sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                dmPreview(last),
                                color = if (last == null) pal.dim else pal.txt,
                                fontSize = (12f * scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text("\u203A", color = pal.dim, fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

class DmMessageActions(
    val onEdit: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onCopy: () -> Unit = {},
    val onReply: () -> Unit = {},
    val onReact: (String) -> Unit = {},
    val onPin: () -> Unit = {},
    val onAnswered: () -> Unit = {},
    val onForward: () -> Unit = {},
    val onReport: () -> Unit = {},
    val onClear: () -> Unit = {}
)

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
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val isHelper = dmIsHelper(subject, me)
    val canPin = dmCanPin(subject, me)
    var msgs by remember { mutableStateOf<List<DmMessage>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<DmMessage?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var actionMsg by remember { mutableStateOf<DmMessage?>(null) }
    var editing by remember { mutableStateOf<DmMessage?>(null) }
    var replyTo by remember { mutableStateOf<DmMessage?>(null) }
    var reactions by remember { mutableStateOf<List<MsgReaction>>(emptyList()) }
    var pending by remember { mutableStateOf<List<ScheduledMsg>>(emptyList()) }
    var reloadKey by remember { mutableStateOf(0) }
    var schedOpen by remember { mutableStateOf(false) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }
    var typingOther by remember { mutableStateOf(false) }
    var typingDisabled by remember { mutableStateOf(false) }
    var lastTypingAt by remember { mutableStateOf(0L) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var headerMenu by remember { mutableStateOf(false) }
    var forwardMsg by remember { mutableStateOf<DmMessage?>(null) }
    var classSubjects by remember { mutableStateOf<List<Subject>>(emptyList()) }
    var loadingSubjects by remember { mutableStateOf(false) }
    var postPicker by remember { mutableStateOf(false) }
    var classPosts by remember { mutableStateOf<List<Post>>(emptyList()) }
    var loadingPosts by remember { mutableStateOf(false) }
    var mutedState by remember { mutableStateOf(DmPrefs.isMuted(ctx, subject.id)) }
    var archivedState by remember { mutableStateOf(DmPrefs.isArchived(ctx, subject.id)) }
    var answeredState by remember { mutableStateOf(DmPrefs.isAnswered(ctx, subject.id)) }
    var clearedTime by remember { mutableStateOf(DmPrefs.clearedTime(ctx, subject.id)) }
    BackHandler { onBack() }

    fun refreshMsgs() {
        scope.launch {
            try {
                val fresh = withContext(Dispatchers.IO) { DmApi.messages(subject.id) }
                msgs = fresh
                SubjectSeen.mark(ctx, subject.id, fresh.lastOrNull())
            } catch (e: Exception) {
            }
        }
    }

    LaunchedEffect(subject.id, reloadKey) {
        pending = ScheduledStore.list(ctx).filter { it.subjectId == subject.id }
        for (p in pending) ScheduledStore.schedule(ctx, p.id, p.at)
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
                if (isHelper) {
                    val toMark = fresh.filter { !dmMine(it) && it.seenAt.isEmpty() }.map { it.id }
                    if (toMark.isNotEmpty()) {
                        withContext(Dispatchers.IO) { DmApi.markSeen(toMark) }
                    }
                }
                if (lastMsg != null) DmNudge.schedule(ctx, subject, lastMsg, isHelper)
                try {
                    reactions = withContext(Dispatchers.IO) { DmApi.reactions(fresh.map { it.id }) }
                } catch (e: Exception) {
                    if (e is DmApi.NotSetUp) reactions = emptyList()
                }
                try {
                    val t = withContext(Dispatchers.IO) { DmApi.typing(subject.id) }
                    if (t != null) {
                        val uid = t.first
                        val at = t.second
                        val recent = try {
                            at.isNotEmpty() && (System.currentTimeMillis() - Instant.parse(at).toEpochMilli()) < 8000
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

    LaunchedEffect(subject.id, pending.map { it.id + ":" + it.at }) {
        for (p in pending) {
            launch {
                val wait = p.at - System.currentTimeMillis()
                if (wait > 0) delay(wait)
                val cur = ScheduledStore.list(ctx).filter { it.subjectId == subject.id }
                if (cur.none { it.id == p.id }) {
                    pending = cur
                    reloadKey++
                    return@launch
                }
                val ok = withContext(Dispatchers.IO) { ScheduledSender.send(ctx, p) }
                pending = ScheduledStore.list(ctx).filter { it.subjectId == subject.id }
                if (ok) reloadKey++
            }
        }
    }

    val clearedNow = clearedTime
    val visibleMsgs = msgs.filter { clearedNow.isEmpty() || it.created > clearedNow }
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
                        DmApi.sendMessage(
                            subject.id, text, me.name,
                            replyTo = reply?.id, replyText = reply?.body
                        )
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
                        subject.id, body, me.name,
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
        val item = ScheduledMsg(
            id = java.util.UUID.randomUUID().toString(),
            subjectId = subject.id, subjectName = subject.name,
            helperName = subject.helperName, senderName = me.name,
            body = dmProfanity(msgText).first, at = at
        )
        ScheduledStore.add(ctx, item)
        draft = ""
        schedOpen = false
        pending = ScheduledStore.list(ctx).filter { it.subjectId == subject.id }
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
        scope.launch {
            try {
                classPosts = withContext(Dispatchers.IO) { Wc.posts(subject.klass, null) }.take(30)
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

    val exams = remember(subject.klass) { Batch6Store.loadExams(ctx, subject.klass) }
    val nextExam = remember(exams) {
        val today = LocalDate.now().toString()
        exams.filter { it.date >= today }.sortedBy { it.date }.firstOrNull()
    }
    val teacher = remember(subject.klass, subject.name) { dmTeacherFor(ctx, subject.klass, subject.name) }
    val helpName = subject.helperName.trim().ifEmpty { "your helper" }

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
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        subject.name, color = pal.txt, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        (if (subject.helperName.trim().isEmpty()) "with a helper" else "with " + subject.helperName.trim()) +
                            " \u00b7 " + subject.klass,
                        color = pal.dim, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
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
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(pal.cardSolid, RoundedCornerShape(12.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    "Helper: " + helpName + (if (teacher.isNotEmpty()) " \u00b7 Teacher: " + teacher else ""),
                    color = pal.txt, fontSize = 11.sp
                )
                if (nextExam != null) {
                    Text("Next exam: " + nextExam.name + " (" + nextExam.date + ")", color = pal.dim, fontSize = 10.5.sp)
                }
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
                } else {
                    Text(
                        "This is " + helpName + " for " + subject.name + ", ask away",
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
                    val newDay = prev == null || dmDayKey(prev.created) != dmDayKey(msg.created)
                    val mine = dmMine(msg)
                    val sameSender = prev != null && !newDay &&
                        dmMine(prev) == mine &&
                        (if (mine) true else prev.senderUid == msg.senderUid)
                    val bubbleShape = if (mine) RoundedCornerShape(
                        topStart = 16.dp, topEnd = if (sameSender) 6.dp else 16.dp,
                        bottomEnd = 4.dp, bottomStart = 16.dp
                    ) else RoundedCornerShape(
                        topStart = if (sameSender) 6.dp else 16.dp, topEnd = 16.dp,
                        bottomEnd = 16.dp, bottomStart = 4.dp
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
                                    dmDayLabel(msg.created), color = pal.dim, fontSize = 10.5.sp,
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
                                        if (subject.helperName.trim().isEmpty()) "Helper" else subject.helperName.trim()
                                    } else msg.senderName
                                    Text(
                                        who, color = pal.dim, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                                    )
                                }
                                if (msg.replyTo.isNotEmpty()) {
                                    val quoted = msgs.firstOrNull { it.id == msg.replyTo }
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = maxBubble)
                                            .background(pal.chipBg, RoundedCornerShape(10.dp))
                                            .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            if (quoted != null) {
                                                (if (dmMine(quoted)) "You" else if (quoted.senderName.isNotBlank()) quoted.senderName else "Helper") +
                                                    ": " + quoted.body.replace("\n", " ").take(70)
                                            } else "Replying to a message",
                                            color = pal.dim, fontSize = 10.5.sp, maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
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
                                        .combinedClickable(onClick = {}, onLongClick = { actionMsg = msg })
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Column {
                                        if (msg.body.isNotEmpty()) {
                                            Text(
                                                dmHighlight(msg.body, q, pal),
                                                color = pal.txt,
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
                                                        color = pal.accentText, fontSize = 12.sp,
                                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                                    )
                                                }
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
                                val ticks = if (mine) {
                                    if (msg.seenAt.isNotEmpty()) " \u2713\u2713" else " \u2713"
                                } else ""
                                val ans = if (msg.answered || (answeredState && idx == shownMsgs.lastIndex)) " \u00b7 answered" else ""
                                Text(
                                    dmTime(msg.created) +
                                        (if (msg.editedAt.isNotEmpty()) " (edited)" else "") + ticks + ans,
                                    color = pal.dim, fontSize = 9.5.sp,
                                    modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp)
                                )
                            }
                        }
                    }
                }
                items(pending, key = { "sched_" + it.id }) { s ->
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        val maxBubble = maxWidth * 0.8f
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
                                            pending = ScheduledStore.list(ctx).filter { it.subjectId == subject.id }
                                        },
                                    contentAlignment = Alignment.Center
                                ) { Text("\u00d7", color = pal.dim, fontSize = 13.sp) }
                            }
                            Box(
                                modifier = Modifier
                                    .widthIn(max = maxBubble)
                                    .background(pal.cardSolid.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                    .border(1.dp, pal.line, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(s.body, color = pal.txt.copy(alpha = 0.5f), fontSize = (13f * scale).sp)
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Homework photo", "What is today homework", "Can you explain this question").forEach { s ->
                    Box(
                        modifier = Modifier
                            .background(pal.chipBg, RoundedCornerShape(999.dp))
                            .border(1.dp, pal.line, RoundedCornerShape(999.dp))
                            .clickable {
                                draft = if (draft.isBlank()) s else draft.trimEnd() + " " + s
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) { Text(s, color = pal.dim, fontSize = 10.5.sp) }
                }
                Box(
                    modifier = Modifier
                        .background(pal.chipBg, RoundedCornerShape(999.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(999.dp))
                        .clickable { openPostPicker() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) { Text("Attach post", color = pal.accentText, fontSize = 10.5.sp) }
                Box(
                    modifier = Modifier
                        .background(pal.chipBg, RoundedCornerShape(999.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(999.dp))
                        .clickable { attachLauncher.launch(arrayOf("image/*", "application/pdf")) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) { Text("Photo/PDF", color = pal.accentText, fontSize = 10.5.sp) }
                Box(
                    modifier = Modifier
                        .background(pal.chipBg, RoundedCornerShape(999.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(999.dp))
                        .clickable { launchCamera() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) { Text("\uD83D\uDCF7", fontSize = 12.sp) }
                VoiceNoteButton(pal = pal, scale = 0.9f) { vf -> sendAttachment(vf, "") }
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
                        "Replying to " + (if (dmMine(rp)) "yourself" else if (rp.senderName.isBlank()) "helper" else rp.senderName) +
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
                                if (uid.isNotEmpty()) {
                                    scope.launch {
                                        val ok = try {
                                            withContext(Dispatchers.IO) { DmApi.setTyping(subject.id, uid) }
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
                        val ok = withContext(Dispatchers.IO) { DmApi.setPinned(subject.id, am.id, !am.pinned) }
                        note = if (ok) (if (am.pinned) "Unpinned" else "Pinned") else "Could not pin (run SQL v24)"
                        refreshMsgs()
                    }
                },
                onAnswered = {
                    actionMsg = null
                    DmPrefs.markAnswered(ctx, subject.id)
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
                        val reason = "DM message from " + (if (mineAm) me.name else if (am.senderName.isNotBlank()) am.senderName else "helper") +
                            " in " + subject.name + ": " + am.body.take(200)
                        val ok = withContext(Dispatchers.IO) { DmApi.report(me.klass, me.name, reason) }
                        if (!ok) DmPrefs.addLocalReport(ctx, reason)
                        note = if (ok) "Reported to admin" else "Reports table not matching \u2014 saved locally"
                    }
                },
                onClear = {
                    actionMsg = null
                    val stamp = msgs.lastOrNull()?.created ?: Instant.now().toString()
                    DmPrefs.clearForMe(ctx, subject.id, stamp)
                    clearedTime = stamp
                    note = "Chat cleared for you"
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
                    DmPrefs.markAnswered(ctx, subject.id)
                    answeredState = true
                    val lastM = msgs.lastOrNull()
                    if (lastM != null) {
                        scope.launch { withContext(Dispatchers.IO) { DmApi.setAnswered(lastM.id) } }
                    }
                    headerMenu = false
                    note = "Marked answered"
                },
                onMute = {
                    mutedState = DmPrefs.toggleMuted(ctx, subject.id)
                    headerMenu = false
                    note = if (mutedState) "Chat muted" else "Chat unmuted"
                },
                onArchive = {
                    archivedState = DmPrefs.toggleArchived(ctx, subject.id)
                    headerMenu = false
                    note = if (archivedState) "Chat archived" else "Chat unarchived"
                },
                onClear = {
                    val stamp = msgs.lastOrNull()?.created ?: Instant.now().toString()
                    DmPrefs.clearForMe(ctx, subject.id, stamp)
                    clearedTime = stamp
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
                subjects = classSubjects.filter { it.id != subject.id },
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

@Composable
fun DmActionSheet(
    pal: WcPalette,
    scale: Float,
    msg: DmMessage,
    mine: Boolean,
    isHelper: Boolean,
    canPin: Boolean,
    myEmoji: String,
    actions: DmMessageActions,
    onClose: () -> Unit
) {
    val ts = scale
    BackHandler { onClose() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                msg.body.ifEmpty { "attachment" }, color = pal.dim, fontSize = (12f * ts).sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis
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
                            .background(if (on) pal.accent.copy(alpha = 0.22f) else pal.chipBg, RoundedCornerShape(999.dp))
                            .border(1.dp, if (on) pal.accent.copy(alpha = 0.55f) else pal.line, RoundedCornerShape(999.dp))
                            .clickable { actions.onReact(e) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) { Text(e, fontSize = 18.sp) }
                }
            }
            Spacer(Modifier.height(10.dp))
            val items = ArrayList<Pair<String, () -> Unit>>()
            if (mine) {
                items.add("Edit" to actions.onEdit)
                items.add("Delete" to actions.onDelete)
            }
            items.add("Copy text" to actions.onCopy)
            items.add("Reply" to actions.onReply)
            if (canPin) items.add((if (msg.pinned) "Unpin" else "Pin to top") to actions.onPin)
            if (isHelper) items.add("Mark answered" to actions.onAnswered)
            items.add("Forward" to actions.onForward)
            items.add("Report" to actions.onReport)
            items.add("Clear chat for me" to actions.onClear)
            items.forEach { (label, act) ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .background(pal.cardSolid, RoundedCornerShape(12.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                        .clickable { act() }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(label, color = if (label == "Delete") pal.danger else pal.txt, fontSize = (13f * ts).sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pal.chipBg, RoundedCornerShape(12.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                    .clickable { onClose() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) { Text("Cancel", color = pal.dim, fontSize = (13f * ts).sp) }
        }
    }
}

@Composable
fun DmHeaderSheet(
    pal: WcPalette,
    scale: Float,
    isHelper: Boolean,
    isMuted: Boolean,
    isArchived: Boolean,
    isAnswered: Boolean,
    onAnswered: () -> Unit,
    onMute: () -> Unit,
    onArchive: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    val ts = scale
    BackHandler { onClose() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(16.dp)
        ) {
            Text("Chat options", color = pal.txt, fontSize = (15f * ts).sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            val items = ArrayList<Pair<String, () -> Unit>>()
            if (isHelper) items.add((if (isAnswered) "Already answered" else "Mark answered") to onAnswered)
            items.add((if (isMuted) "Unmute chat" else "Mute chat") to onMute)
            items.add((if (isArchived) "Unarchive chat" else "Archive chat") to onArchive)
            items.add("Clear chat for me" to onClear)
            items.forEach { (label, act) ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .background(pal.cardSolid, RoundedCornerShape(12.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                        .clickable { act() }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) { Text(label, color = pal.txt, fontSize = (13f * ts).sp) }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pal.chipBg, RoundedCornerShape(12.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                    .clickable { onClose() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) { Text("Cancel", color = pal.dim, fontSize = (13f * ts).sp) }
        }
    }
}

@Composable
fun DmForwardSheet(
    pal: WcPalette,
    scale: Float,
    subjects: List<Subject>,
    loading: Boolean,
    onPick: (Subject) -> Unit,
    onClose: () -> Unit
) {
    val ts = scale
    BackHandler { onClose() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Forward to", color = pal.txt, fontSize = (15f * ts).sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(modifier = Modifier.clickable { onClose() }.padding(6.dp)) {
                    Text("Close", color = pal.dim, fontSize = (12f * ts).sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (loading) Text("Loading\u2026", color = pal.dim, fontSize = (12f * ts).sp)
                if (!loading && subjects.isEmpty()) Text("No other subjects.", color = pal.dim, fontSize = (12f * ts).sp)
                subjects.forEach { s ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .background(pal.cardSolid, RoundedCornerShape(12.dp))
                            .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                            .clickable { onPick(s) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(s.name + " \u00b7 " + dmWithLabel(s), color = pal.txt, fontSize = (13f * ts).sp)
                    }
                }
            }
        }
    }
}

@Composable
fun DmPostPickerSheet(
    pal: WcPalette,
    scale: Float,
    posts: List<Post>,
    loading: Boolean,
    onPick: (Post) -> Unit,
    onClose: () -> Unit
) {
    val ts = scale
    BackHandler { onClose() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pick a post", color = pal.txt, fontSize = (15f * ts).sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(modifier = Modifier.clickable { onClose() }.padding(6.dp)) {
                    Text("Close", color = pal.dim, fontSize = (12f * ts).sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (loading) Text("Loading posts\u2026", color = pal.dim, fontSize = (12f * ts).sp)
                if (!loading && posts.isEmpty()) Text("No posts yet.", color = pal.dim, fontSize = (12f * ts).sp)
                posts.forEach { p ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .background(pal.cardSolid, RoundedCornerShape(12.dp))
                            .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                            .clickable { onPick(p) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column {
                            Text(p.author, color = pal.accentText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                p.body, color = pal.txt, fontSize = (12.5f * ts).sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DmScheduleSheet(
    pal: WcPalette,
    scale: Float,
    onScheduleIn: (Int) -> Unit,
    onPickAtTime: () -> Unit,
    onClose: () -> Unit
) {
    val ts = scale
    var mode by remember { mutableStateOf(0) }
    var amount by remember { mutableStateOf("5") }
    var unit by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(mode) {
        if (mode == 0) {
            delay(120)
            try { focus.requestFocus() } catch (e: Exception) {}
        }
    }
    BackHandler { onClose() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Schedule message", color = pal.txt, fontSize = 16.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.clickable { onClose() }.padding(6.dp)) {
                    Text("Close", color = pal.dim, fontSize = (12f * ts).sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(pal = pal, text = "In a while", on = mode == 0, scale = ts, onClick = {
                    mode = 0
                    error = null
                })
                Chip(pal = pal, text = "At a time", on = mode == 1, scale = ts, onClick = {
                    mode = 1
                    error = null
                })
            }
            Spacer(Modifier.height(12.dp))
            if (mode == 0) {
                Text("Send after", color = pal.dim, fontSize = 11.5.sp)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { v ->
                        amount = v.filter { it.isDigit() }.take(4)
                        error = null
                    },
                    singleLine = true,
                    placeholder = { Text("5", color = pal.dim, fontSize = 13.sp) },
                    textStyle = TextStyle(fontSize = 14.sp, color = pal.txt),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(110.dp).focusRequester(focus),
                    shape = RoundedCornerShape(12.dp),
                    colors = outlinedColors(pal)
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Seconds", "Minutes", "Hours").forEachIndexed { i, label ->
                        Chip(pal = pal, text = label, on = unit == i, scale = ts, onClick = {
                            unit = i
                            error = null
                        })
                    }
                }
                Spacer(Modifier.height(8.dp))
                val secs = dmScheduleSeconds(amount, unit)
                Text(
                    if (secs != null) "Sends in " + dmCountdown(secs * 1000L) else "Use 1 to 3600 seconds",
                    color = if (secs != null) pal.dim else pal.danger,
                    fontSize = 11.5.sp
                )
                val err = error
                if (err != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(err, color = pal.danger, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pal.accent, RoundedCornerShape(12.dp))
                        .border(1.dp, pal.accent, RoundedCornerShape(12.dp))
                        .clickable {
                            val s = dmScheduleSeconds(amount, unit)
                            if (s == null) error = "Enter 1 to 3600 seconds" else onScheduleIn(s)
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Schedule", color = pal.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Text(
                    "Pick the day, time and seconds. The message sends at that time.",
                    color = pal.dim, fontSize = 12.sp, lineHeight = 17.sp
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pal.accent, RoundedCornerShape(12.dp))
                        .border(1.dp, pal.accent, RoundedCornerShape(12.dp))
                        .clickable { onPickAtTime() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Pick date & time", color = pal.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

fun dmScheduleSeconds(amountText: String, unit: Int): Int? {
    val n = amountText.trim().toIntOrNull() ?: return null
    val mult = when (unit) {
        0 -> 1
        1 -> 60
        else -> 3600
    }
    val total = n * mult
    return if (total in 1..3600) total else null
}

fun dmCountdown(ms: Long): String {
    val total = if (ms <= 0L) 0L else (ms + 999L) / 1000L
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val s = total % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}


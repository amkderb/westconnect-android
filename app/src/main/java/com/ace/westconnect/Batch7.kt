package com.ace.westconnect

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Subject(
    val id: String, val klass: String, val name: String,
    val helperUid: String, val helperName: String, val created: String
)

data class SubjectMessage(
    val id: String, val subjectId: String, val senderUid: String,
    val senderName: String, val body: String, val created: String
)

object SubjectsApi {
    private const val BASE = "https://wwomsattpwhyddvweutj.supabase.co"
    private const val KEY = "sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V"

    class NotSetUp : Exception("Subjects are not set up yet")

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun subjectCall(method: String, path: String, body: String? = null, prefer: String? = null): String {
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

    fun subjects(klass: String?): List<Subject> {
        val path = "/rest/v1/subjects?select=id,class,name,helper_uid,helper_name,created_at&order=class.asc,name.asc" +
            (if (klass == null) "" else "&class=eq." + enc(klass))
        val arr = parseArray(subjectCall("GET", path))
        val out = ArrayList<Subject>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "")
            if (id.isEmpty()) continue
            out.add(
                Subject(
                    id = id,
                    klass = o.optString("class", ""),
                    name = o.optString("name", ""),
                    helperUid = if (o.isNull("helper_uid")) "" else o.optString("helper_uid", ""),
                    helperName = if (o.isNull("helper_name")) "" else o.optString("helper_name", ""),
                    created = o.optString("created_at", "")
                )
            )
        }
        return out
    }

    fun addSubject(klass: String, name: String, helperUid: String, helperName: String) {
        val row = JSONObject()
            .put("class", klass)
            .put("name", name)
            .put("helper_uid", if (helperUid.isEmpty()) JSONObject.NULL else helperUid)
            .put("helper_name", if (helperName.isEmpty()) JSONObject.NULL else helperName)
        subjectCall("POST", "/rest/v1/subjects", row.toString(), "return=representation")
    }

    fun updateSubjectHelper(id: String, helperUid: String, helperName: String) {
        val row = JSONObject()
            .put("helper_uid", if (helperUid.isEmpty()) JSONObject.NULL else helperUid)
            .put("helper_name", if (helperName.isEmpty()) JSONObject.NULL else helperName)
        subjectCall("PATCH", "/rest/v1/subjects?id=eq." + enc(id), row.toString(), "return=representation")
    }

    fun deleteSubject(id: String) {
        subjectCall("DELETE", "/rest/v1/subjects?id=eq." + enc(id), null, "return=representation")
    }

    fun messages(subjectId: String): List<SubjectMessage> {
        val raw = subjectCall(
            "GET",
            "/rest/v1/messages?select=id,subject_id,sender_uid,sender_name,body,created_at&subject_id=eq." +
                enc(subjectId) + "&order=created_at.asc&limit=200"
        )
        val arr = parseArray(raw)
        val out = ArrayList<SubjectMessage>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "")
            if (id.isEmpty()) continue
            out.add(
                SubjectMessage(
                    id = id,
                    subjectId = if (o.isNull("subject_id")) "" else o.optString("subject_id", ""),
                    senderUid = if (o.isNull("sender_uid")) "" else o.optString("sender_uid", ""),
                    senderName = if (o.isNull("sender_name")) "" else o.optString("sender_name", ""),
                    body = o.optString("body", ""),
                    created = o.optString("created_at", "")
                )
            )
        }
        return out
    }

    fun sendMessage(subjectId: String, body: String, senderName: String) {
        val row = JSONObject()
            .put("subject_id", subjectId)
            .put("body", body)
            .put("sender_name", senderName)
        subjectCall("POST", "/rest/v1/messages", row.toString(), "return=representation")
    }

    fun deleteMessage(id: String) {
        subjectCall("DELETE", "/rest/v1/messages?id=eq." + enc(id), null, "return=representation")
    }
}

fun subjectErrorLine(e: Exception): String {
    return if (e is SubjectsApi.NotSetUp) "Subjects are not set up yet"
    else "Could not reach subjects: " + (e.message ?: "error")
}

fun subjectHelperLabel(s: Subject): String {
    val name = s.helperName.trim()
    return if (name.isEmpty()) "ask a helper" else "ask " + name
}

class AdminSubjectsState {
    var subjects by mutableStateOf<List<Subject>>(emptyList())
    var loading by mutableStateOf(true)
    var note by mutableStateOf<String?>(null)
    var formOpen by mutableStateOf(false)
    var name by mutableStateOf("")
    var klass by mutableStateOf(CLASSES.first())
    var helperUid by mutableStateOf("")
    var helperName by mutableStateOf("")
    var busy by mutableStateOf(false)
    var selected by mutableStateOf<Subject?>(null)
    var confirmDelete by mutableStateOf<Subject?>(null)
    var changeHelper by mutableStateOf(false)
    var sheetBusy by mutableStateOf(false)
    var sheetError by mutableStateOf<String?>(null)
}

@Composable
fun AdminSubjectsTab(pal: WcPalette, scale: Float, members: List<Member>) {
    val scope = rememberCoroutineScope()
    val st = remember { AdminSubjectsState() }
    fun reload() {
        st.loading = true
        scope.launch {
            try {
                st.subjects = withContext(Dispatchers.IO) { SubjectsApi.subjects(null) }
                st.note = null
            } catch (e: Exception) {
                st.subjects = emptyList()
                st.note = subjectErrorLine(e)
            }
            st.loading = false
        }
    }
    fun saveNew() {
        val nm = st.name.trim()
        if (nm.isEmpty() || st.busy) return
        if (st.helperUid.isEmpty()) {
            st.note = "Pick a helper for this subject"
            return
        }
        st.busy = true
        st.note = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    SubjectsApi.addSubject(st.klass, nm, st.helperUid, st.helperName)
                }
                st.name = ""
                st.helperUid = ""
                st.helperName = ""
                st.formOpen = false
                st.subjects = withContext(Dispatchers.IO) { SubjectsApi.subjects(null) }
                st.note = null
            } catch (e: Exception) {
                st.note = subjectErrorLine(e)
            }
            st.busy = false
        }
    }
    LaunchedEffect(Unit) { reload() }
    val classMembers = members.filter { it.klass == st.klass && !it.banned && it.uid.isNotBlank() }
        .distinctBy { it.uid }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            contentPadding = PaddingValues(vertical = 10.dp)
        ) {
            val msg = st.note
            if (msg != null) {
                item {
                    Text(
                        msg,
                        color = if (msg == "Subjects are not set up yet") pal.dim else pal.danger,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(pal.accent.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                        .border(1.dp, pal.accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clickable { st.note = null; st.formOpen = !st.formOpen }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (st.formOpen) "Close the form" else "+ Add subject",
                        color = pal.accentText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (st.formOpen) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .background(pal.cardSolid, RoundedCornerShape(14.dp))
                            .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text("Subject name", color = pal.dim, fontSize = 11.5.sp)
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(
                            value = st.name,
                            onValueChange = { st.name = it.take(40) },
                            singleLine = true,
                            placeholder = { Text("e.g. Biology", color = pal.dim, fontSize = 13.sp) },
                            textStyle = TextStyle(fontSize = 13.5.sp, color = pal.txt),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = outlinedColors(pal)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Class", color = pal.dim, fontSize = 11.5.sp)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CLASSES.forEach { c ->
                                Chip(
                                    pal = pal,
                                    text = c,
                                    on = st.klass == c,
                                    onClick = {
                                        if (st.klass != c) {
                                            st.klass = c
                                            st.helperUid = ""
                                            st.helperName = ""
                                        }
                                    },
                                    scale = scale
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Helper from " + st.klass +
                                (if (st.helperName.isNotBlank()) "  \u00b7  " + st.helperName else ""),
                            color = pal.dim,
                            fontSize = 11.5.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        if (members.isEmpty()) {
                            Text("Loading people\u2026", color = pal.dim, fontSize = 12.sp)
                        } else if (classMembers.isEmpty()) {
                            Text("No one in " + st.klass + " yet.", color = pal.dim, fontSize = 12.sp)
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                classMembers.forEach { p ->
                                    val on = st.helperUid == p.uid
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                            .background(
                                                if (on) pal.accent.copy(alpha = 0.18f) else pal.chipBg,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .border(
                                                1.dp,
                                                if (on) pal.accent.copy(alpha = 0.55f) else pal.line,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                st.helperUid = p.uid
                                                st.helperName = p.name
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            p.name,
                                            color = if (on) pal.accentText else pal.txt,
                                            fontSize = 13.sp,
                                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (on) Text("helper", color = pal.accentText, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { saveNew() },
                            enabled = !st.busy && st.name.trim().isNotEmpty() && st.helperUid.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = pal.accent,
                                contentColor = pal.onAccent
                            )
                        ) {
                            Text(if (st.busy) "Saving\u2026" else "Save subject", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (st.loading && st.subjects.isEmpty() && st.note == null) {
                item {
                    Text(
                        "Loading subjects\u2026",
                        color = pal.dim,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            if (!st.loading && st.subjects.isEmpty() && st.note == null) {
                item {
                    Text(
                        "No subjects yet. Add one above.",
                        color = pal.dim,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            items(st.subjects) { s ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(pal.cardSolid, RoundedCornerShape(14.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                        .clickable {
                            st.sheetError = null
                            st.changeHelper = false
                            st.selected = s
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            s.name,
                            color = pal.txt,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        val helper = s.helperName.trim()
                        Text(
                            s.klass + " \u00b7 " + (if (helper.isEmpty()) "no helper" else "helper: " + helper),
                            color = pal.dim,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("\u203A", color = pal.dim, fontSize = 18.sp)
                }
            }
        }
        val sel = st.selected
        if (sel != null) {
            BackHandler {
                if (!st.sheetBusy) {
                    st.selected = null
                    st.changeHelper = false
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!st.sheetBusy) {
                            st.selected = null
                            st.changeHelper = false
                        }
                    }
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
                        .padding(18.dp)
                ) {
                    Text(sel.name, color = pal.txt, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    val curHelper = sel.helperName.trim()
                    Text(
                        sel.klass + " \u00b7 " + (if (curHelper.isEmpty()) "no helper" else "helper: " + curHelper),
                        color = pal.dim,
                        fontSize = 12.sp
                    )
                    val se = st.sheetError
                    if (se != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(se, color = pal.danger, fontSize = 12.5.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    if (st.changeHelper) {
                        Text("Pick a new helper from " + sel.klass, color = pal.dim, fontSize = 11.5.sp)
                        Spacer(Modifier.height(4.dp))
                        val choices = members.filter { it.klass == sel.klass && !it.banned && it.uid.isNotBlank() }
                            .distinctBy { it.uid }
                        if (choices.isEmpty()) {
                            Text("No one in " + sel.klass + " to pick.", color = pal.dim, fontSize = 12.sp)
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                choices.forEach { p ->
                                    val on = sel.helperUid == p.uid
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                            .background(
                                                if (on) pal.accent.copy(alpha = 0.18f) else pal.chipBg,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .border(
                                                1.dp,
                                                if (on) pal.accent.copy(alpha = 0.55f) else pal.line,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                if (!st.sheetBusy) {
                                                    st.sheetBusy = true
                                                    st.sheetError = null
                                                    scope.launch {
                                                        try {
                                                            withContext(Dispatchers.IO) {
                                                                SubjectsApi.updateSubjectHelper(sel.id, p.uid, p.name)
                                                            }
                                                            reload()
                                                            st.changeHelper = false
                                                            st.selected = null
                                                        } catch (e: Exception) {
                                                            st.sheetError = subjectErrorLine(e)
                                                        }
                                                        st.sheetBusy = false
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            p.name,
                                            color = if (on) pal.accentText else pal.txt,
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (on) Text("now", color = pal.accentText, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !st.sheetBusy) {
                                    st.changeHelper = false
                                    st.sheetError = null
                                }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Back", color = pal.dim, fontSize = 13.sp)
                        }
                    } else {
                        Button(
                            onClick = {
                                if (!st.sheetBusy) {
                                    st.sheetError = null
                                    st.changeHelper = true
                                }
                            },
                            enabled = !st.sheetBusy,
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = pal.accent,
                                contentColor = pal.onAccent
                            )
                        ) {
                            Text("Change helper", fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                if (!st.sheetBusy) {
                                    st.sheetError = null
                                    st.confirmDelete = sel
                                    st.selected = null
                                }
                            },
                            enabled = !st.sheetBusy,
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = pal.danger,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Delete subject", fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !st.sheetBusy) {
                                    st.selected = null
                                    st.sheetError = null
                                }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Close", color = pal.dim, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
    val cd = st.confirmDelete
    if (cd != null) {
        ConfirmActionSheet(
            pal = pal,
            scale = scale,
            title = "Delete " + cd.name + "?",
            message = "The subject and its messages go for everyone in " + cd.klass + ". This cannot be undone.",
            confirmLabel = "Delete subject",
            busy = st.sheetBusy,
            error = st.sheetError,
            onCancel = {
                if (!st.sheetBusy) {
                    st.confirmDelete = null
                    st.sheetError = null
                }
            },
            onConfirm = {
                if (!st.sheetBusy) {
                    st.sheetBusy = true
                    st.sheetError = null
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { SubjectsApi.deleteSubject(cd.id) }
                            st.confirmDelete = null
                            reload()
                        } catch (e: Exception) {
                            st.sheetError = subjectErrorLine(e)
                        }
                        st.sheetBusy = false
                    }
                }
            }
        )
    }
}

class SubjectsUiState {
    var subjects by mutableStateOf<List<Subject>>(emptyList())
    var loading by mutableStateOf(true)
    var note by mutableStateOf<String?>(null)
    var open by mutableStateOf<Subject?>(null)
}

@Composable
fun SubjectsScreen(pal: WcPalette, scale: Float, me: Member, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val st = remember { SubjectsUiState() }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(me.klass, tick) {
        st.loading = true
        try {
            st.subjects = withContext(Dispatchers.IO) { SubjectsApi.subjects(me.klass) }
            st.note = null
        } catch (e: Exception) {
            st.subjects = emptyList()
            st.note = subjectErrorLine(e)
        }
        st.loading = false
    }
    val open = st.open
    if (open != null) {
        SubjectThreadScreen(
            pal = pal,
            scale = scale,
            subject = open,
            me = me,
            onBack = {
                st.open = null
                tick = tick + 1
            }
        )
        return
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
                        "Tap a subject to ask its helper \u00b7 " + me.klass,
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
                            Text(
                                s.name,
                                color = pal.txt,
                                fontSize = (14.5f * scale).sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                subjectHelperLabel(s),
                                color = pal.dim,
                                fontSize = (11.5f * scale).sp,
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
fun SubjectThreadScreen(
    pal: WcPalette,
    scale: Float,
    subject: Subject,
    me: Member,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var msgs by remember { mutableStateOf<List<SubjectMessage>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<SubjectMessage?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    BackHandler { onBack() }
    LaunchedEffect(subject.id) {
        while (true) {
            try {
                msgs = withContext(Dispatchers.IO) { SubjectsApi.messages(subject.id) }
                note = null
            } catch (e: Exception) {
                if (e is SubjectsApi.NotSetUp) {
                    note = "Subjects are not set up yet"
                } else if (msgs.isEmpty()) {
                    note = "Could not load messages: " + (e.message ?: "error")
                }
            }
            if (note == "Subjects are not set up yet") delay(8000) else delay(4000)
        }
    }
    fun sendNow() {
        val text = draft.trim()
        if (text.isEmpty() || sending) return
        sending = true
        note = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) { SubjectsApi.sendMessage(subject.id, text, me.name) }
                draft = ""
                try {
                    msgs = withContext(Dispatchers.IO) { SubjectsApi.messages(subject.id) }
                } catch (e: Exception) {
                    if (e is SubjectsApi.NotSetUp) note = "Subjects are not set up yet"
                }
            } catch (e: Exception) {
                note = if (e is SubjectsApi.NotSetUp) "Subjects are not set up yet"
                else "Could not send: " + (e.message ?: "error")
            }
            sending = false
        }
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
                        (if (helper.isEmpty()) "ask a helper" else "ask " + helper) + " \u00b7 " + subject.klass,
                        color = pal.dim,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Hold your own message to delete it", color = pal.dim, fontSize = 10.5.sp)
            val noteNow = note
            if (noteNow != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    noteNow,
                    color = if (noteNow == "Subjects are not set up yet") pal.dim else pal.danger,
                    fontSize = 12.5.sp
                )
            }
            if (msgs.isEmpty() && noteNow == null) {
                Spacer(Modifier.height(10.dp))
                Text("No messages yet. Say hi.", color = pal.dim, fontSize = 12.5.sp)
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(msgs, key = { it.id }) { msg ->
                    val mine = msg.senderUid.isNotEmpty() &&
                        (msg.senderUid == (Wc.uid ?: "") || Wc.uidAliases.contains(msg.senderUid))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (mine) Alignment.End else Alignment.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    if (mine) pal.accent.copy(alpha = 0.18f) else pal.cardSolid,
                                    RoundedCornerShape(14.dp)
                                )
                                .border(
                                    1.dp,
                                    if (mine) pal.accent.copy(alpha = 0.45f) else pal.line,
                                    RoundedCornerShape(14.dp)
                                )
                                .then(
                                    if (mine) Modifier.combinedClickable(
                                        onClick = {},
                                        onLongClick = {
                                            deleteError = null
                                            toDelete = msg
                                        }
                                    ) else Modifier
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.padding(end = 2.dp)) {
                                Text(
                                    if (msg.senderName.isBlank()) "Someone" else msg.senderName,
                                    color = if (mine) pal.accentText else pal.dim,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    msg.body,
                                    color = pal.txt,
                                    fontSize = (13f * scale).sp
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    whenText(msg.created),
                                    color = pal.dim,
                                    fontSize = 10.sp
                                )
                            }
                        }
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
                Spacer(Modifier.width(8.dp))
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
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        if (sending) "\u2026" else "Send",
                        color = if (canSend) pal.onAccent else pal.dim,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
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
                                    msgs = withContext(Dispatchers.IO) { SubjectsApi.messages(subject.id) }
                                } catch (e: Exception) {
                                }
                            } catch (e: Exception) {
                                deleteError = subjectErrorLine(e)
                            }
                            deleteBusy = false
                        }
                    }
                }
            )
        }
    }
}

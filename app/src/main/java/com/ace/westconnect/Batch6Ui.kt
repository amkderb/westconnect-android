package com.ace.westconnect

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale

@Composable
fun StudyHubScreen(pal: WcPalette, scale: Float, klass: String, onClose: () -> Unit) {
    var tab by remember { mutableStateOf("Timetable") }
    BackHandler { onClose() }
    Box(modifier = Modifier.fillMaxSize().background(pal.bg)) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Study", color = pal.txt, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier.background(pal.strongBg, RoundedCornerShape(12.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                        .clickable { onClose() }.padding(horizontal = 12.dp, vertical = 7.dp)
                ) { Text("Close", color = pal.txt, fontSize = 12.5.sp) }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Timetable", "Notes", "Exams").forEach { name ->
                    Chip(pal = pal, text = name, on = tab == name, onClick = { tab = name }, scale = scale)
                }
            }
            Spacer(Modifier.height(10.dp))
            if (tab == "Timetable") TimetableTab(pal, scale, klass)
            else if (tab == "Notes") NotesTab(pal, scale, klass)
            else ExamsTab(pal, scale, klass)
        }
    }
}

@Composable
fun TimetableTab(pal: WcPalette, scale: Float, klass: String) {
    val ctx = LocalContext.current
    var grid by remember(klass) { mutableStateOf(Batch6Store.loadTimetable(ctx, klass)) }
    var editDay by remember { mutableStateOf(-1) }
    var editPeriod by remember { mutableStateOf(-1) }
    var draft by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            "Tap a cell to type the subject. Saved on this phone for " + klass + ". Period starts: " +
                Batch6Store.PERIODS.joinToString(", "),
            color = pal.dim, fontSize = (11f * scale).sp
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Day", color = pal.dim, fontSize = 10.5.sp, modifier = Modifier.width(34.dp))
            Batch6Store.PERIODS.forEachIndexed { i, t ->
                Text(t.take(5), color = pal.dim, fontSize = 9.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))
        Batch6Store.DAYS.forEachIndexed { d, dayName ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(dayName, color = pal.txt, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(34.dp))
                for (p in 0 until 8) {
                    val cellText = grid[d][p]
                    Box(
                        modifier = Modifier.weight(1f).height(40.dp).padding(1.dp)
                            .background(
                                if (cellText.isNotEmpty()) pal.accent.copy(alpha = 0.16f) else pal.chipBg,
                                RoundedCornerShape(6.dp)
                            )
                            .border(1.dp, pal.line, RoundedCornerShape(6.dp))
                            .clickable {
                                editDay = d
                                editPeriod = p
                                draft = grid[d][p]
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            cellText, color = pal.txt, fontSize = 9.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        if (editDay >= 0 && editPeriod >= 0 && editDay < 6) {
            Spacer(Modifier.height(10.dp))
            Text(
                Batch6Store.DAYS[editDay] + " period " + (editPeriod + 1) + " (" + Batch6Store.PERIODS[editPeriod] + ")",
                color = pal.dim, fontSize = 12.sp
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(24) },
                    singleLine = true,
                    placeholder = { Text("Subject", color = pal.dim, fontSize = 12.sp) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = outlinedColors(pal)
                )
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = {
                        val d = editDay
                        val p = editPeriod
                        if (d in 0 until 6 && p in 0 until 8) {
                            val next = ArrayList<MutableList<String>>()
                            for (r in grid) next.add(r.toMutableList())
                            next[d][p] = draft.trim()
                            grid = next
                            Batch6Store.saveTimetable(ctx, klass, next)
                        }
                        editDay = -1
                        editPeriod = -1
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = pal.accent, contentColor = pal.onAccent)
                ) { Text("Save", fontSize = 12.5.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(4.dp))
                Chip(
                    pal = pal, text = "Clear", on = false, danger = true, scale = scale,
                    onClick = {
                        val d = editDay
                        val p = editPeriod
                        if (d in 0 until 6 && p in 0 until 8) {
                            val next = ArrayList<MutableList<String>>()
                            for (r in grid) next.add(r.toMutableList())
                            next[d][p] = ""
                            grid = next
                            Batch6Store.saveTimetable(ctx, klass, next)
                        }
                        editDay = -1
                        editPeriod = -1
                        draft = ""
                    }
                )
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
fun NotesTab(pal: WcPalette, scale: Float, klass: String) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    var notes by remember(klass) { mutableStateOf(Batch6Store.loadNotes(ctx, klass)) }
    var picked by remember { mutableStateOf("") }
    var newSubject by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf<String?>(null) }
    val subjects = Batch6Store.subjects(ctx, klass)
    val active = if (picked.isNotEmpty()) picked else (subjects.firstOrNull() ?: "")
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            "Notes and links by subject, saved on this phone. Subjects come from the timetable.",
            color = pal.dim, fontSize = (11f * scale).sp
        )
        Spacer(Modifier.height(8.dp))
        if (subjects.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                subjects.forEach { s ->
                    Chip(pal = pal, text = s, on = active == s, onClick = { picked = s }, scale = scale)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        val shown = notes.filter { it.subject == active }
        if (active.isEmpty()) {
            Text("No subjects yet. Add one in the Timetable tab.", color = pal.dim, fontSize = 12.5.sp)
        } else if (shown.isEmpty()) {
            Text("No notes for " + active + " yet.", color = pal.dim, fontSize = 12.5.sp)
        }
        shown.forEach { n ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .background(pal.cardSolid, RoundedCornerShape(12.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                    .clickable {
                        clip.setText(AnnotatedString(n.text))
                        copied = n.title.ifEmpty { n.text.take(24) }
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    n.title.ifEmpty { "Note" }, color = pal.txt, fontSize = (13f * scale).sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(n.text, color = pal.dim, fontSize = (12f * scale).sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text("tap to copy", color = pal.accentText, fontSize = 10.5.sp)
            }
        }
        val c = copied
        if (c != null) {
            Spacer(Modifier.height(4.dp))
            Text("Copied: " + c, color = pal.dim, fontSize = 11.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text("Add a note", color = pal.txt, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = newSubject, onValueChange = { newSubject = it.take(24) }, singleLine = true,
            placeholder = { Text("Subject (e.g. " + (if (active.isEmpty()) "Biology" else active) + ")", color = pal.dim, fontSize = 12.sp) },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = outlinedColors(pal)
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = title, onValueChange = { title = it.take(60) }, singleLine = true,
            placeholder = { Text("Title", color = pal.dim, fontSize = 12.sp) },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = outlinedColors(pal)
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(1000) },
            placeholder = { Text("Note or link", color = pal.dim, fontSize = 12.sp) },
            modifier = Modifier.fillMaxWidth().height(90.dp), shape = RoundedCornerShape(12.dp), colors = outlinedColors(pal)
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val subj = newSubject.trim().ifEmpty { active }
                val body = text.trim()
                if (subj.isNotEmpty() && body.isNotEmpty()) {
                    val next = notes + NoteItem(subj, title.trim(), body)
                    notes = next
                    Batch6Store.saveNotes(ctx, klass, next)
                    picked = subj
                    newSubject = ""
                    title = ""
                    text = ""
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = pal.accent, contentColor = pal.onAccent)
        ) { Text("Add note", fontSize = 12.5.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
fun ExamsTab(pal: WcPalette, scale: Float, klass: String) {
    val ctx = LocalContext.current
    var exams by remember(klass) { mutableStateOf(Batch6Store.loadExams(ctx, klass)) }
    var name by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var showCal by remember { mutableStateOf(false) }
    var calYear by remember { mutableStateOf(Calendar.getInstance().get(Calendar.YEAR)) }
    var calMonth by remember { mutableStateOf(Calendar.getInstance().get(Calendar.MONTH)) }
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Text(
                "Exams, saved on this phone. The soonest within 30 days shows at the top of the board.",
                color = pal.dim, fontSize = (11f * scale).sp
            )
            Spacer(Modifier.height(8.dp))
            val sorted = exams.sortedBy { it.date }
            if (sorted.isEmpty()) {
                Text("No exams yet.", color = pal.dim, fontSize = 12.5.sp)
            }
            val today = LocalDate.now()
            sorted.forEach { e ->
                var days = -1
                try {
                    days = ChronoUnit.DAYS.between(today, LocalDate.parse(e.date)).toInt()
                } catch (ex: Exception) {
                    days = -1
                }
                val left = when {
                    days < 0 -> ""
                    days == 0 -> "today"
                    days == 1 -> "tomorrow"
                    else -> "in " + days + " days"
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        .background(pal.cardSolid, RoundedCornerShape(12.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(e.name, color = pal.txt, fontSize = (13f * scale).sp, fontWeight = FontWeight.SemiBold)
                        Text(e.date + if (left.isNotEmpty()) " \u00b7 " + left else "", color = pal.dim, fontSize = 11.sp)
                    }
                    Chip(
                        pal = pal, text = "Remove", on = false, danger = true, scale = scale,
                        onClick = {
                            val next = exams.filter { !(it.name == e.name && it.date == e.date) }
                            exams = next
                            Batch6Store.saveExams(ctx, klass, next)
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Add exam", color = pal.txt, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(40) }, singleLine = true,
                placeholder = { Text("Exam name", color = pal.dim, fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = outlinedColors(pal)
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (date.isEmpty()) "No date picked" else date,
                    color = pal.txt, fontSize = 12.5.sp, modifier = Modifier.weight(1f)
                )
                Chip(
                    pal = pal, text = "Pick date", on = date.isNotEmpty(),
                    onClick = {
                        val c = Calendar.getInstance()
                        calYear = c.get(Calendar.YEAR)
                        calMonth = c.get(Calendar.MONTH)
                        showCal = true
                    },
                    scale = scale
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val n = name.trim()
                    if (n.isNotEmpty() && date.isNotEmpty()) {
                        val next = exams + ExamItem(n, date)
                        exams = next
                        Batch6Store.saveExams(ctx, klass, next)
                        name = ""
                        date = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = pal.accent, contentColor = pal.onAccent)
            ) { Text("Add exam", fontSize = 12.5.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(14.dp))
        }
        if (showCal) {
            DueCalendarBox(
                pal = pal,
                year = calYear,
                month = calMonth,
                selected = if (date.isEmpty()) null else date,
                onPrev = {
                    val c = Calendar.getInstance()
                    c.set(calYear, calMonth, 1)
                    c.add(Calendar.MONTH, -1)
                    calYear = c.get(Calendar.YEAR)
                    calMonth = c.get(Calendar.MONTH)
                },
                onNext = {
                    val c = Calendar.getInstance()
                    c.set(calYear, calMonth, 1)
                    c.add(Calendar.MONTH, 1)
                    calYear = c.get(Calendar.YEAR)
                    calMonth = c.get(Calendar.MONTH)
                },
                onPick = { d ->
                    date = calYear.toString() + "-" + padded(calMonth + 1) + "-" + padded(d)
                    showCal = false
                },
                onCancel = { showCal = false }
            )
        }
    }
}

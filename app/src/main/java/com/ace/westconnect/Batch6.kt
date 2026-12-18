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

data class ExamItem(val name: String, val date: String)
data class NoteItem(val subject: String, val title: String, val text: String)

fun examChipText(e: Pair<String, Int>): String {
    val days = e.second
    return when (days) {
        0 -> e.first + " today"
        1 -> e.first + " tomorrow"
        else -> e.first + " in " + days + " days"
    }
}

fun openUrl(ctx: Context, raw: String) {
    try {
        val send = Intent(Intent.ACTION_VIEW, Uri.parse(Wc.publicUrl(raw)))
        ctx.startActivity(send)
    } catch (e: Exception) {
        Toast.makeText(ctx, "Could not open that link", Toast.LENGTH_SHORT).show()
    }
}

fun readPickedImage(ctx: Context, uri: Uri): PickedFile? {
    return try {
        val cr = ctx.contentResolver
        var name = "photo.jpg"
        var size = -1L
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni) ?: "photo.jpg"
                val si = c.getColumnIndex(OpenableColumns.SIZE)
                if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
            }
        }
        if (size > 5L * 1024 * 1024) return null
        val mime = cr.getType(uri) ?: "image/jpeg"
        val bytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.size > 5 * 1024 * 1024) return null
        PickedFile(name, mime, bytes)
    } catch (e: Exception) {
        null
    }
}

object Batch6Store {
    private const val PREFS = "westconnect_prefs"
    val DAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri")
    val PERIODS = listOf("08:00", "08:50", "09:40", "10:30", "11:20", "12:10", "13:00", "13:50")

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadTimetable(ctx: Context, klass: String): List<List<String>> {
        val out = ArrayList<MutableList<String>>()
        for (d in 0 until 6) out.add(MutableList(8) { "" })
        try {
            val raw = sp(ctx).getString("timetable_" + klass, null)
            if (raw != null) {
                val arr = JSONArray(raw)
                for (d in 0 until 6) {
                    val da = arr.optJSONArray(d)
                    if (da != null) for (p in 0 until 8) out[d][p] = da.optString(p, "")
                }
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun saveTimetable(ctx: Context, klass: String, grid: List<List<String>>) {
        try {
            val arr = JSONArray()
            for (d in 0 until 6) {
                val row = JSONArray()
                val r = if (d < grid.size) grid[d] else emptyList<String>()
                for (p in 0 until 8) row.put(if (p < r.size) r[p] else "")
                arr.put(row)
            }
            sp(ctx).edit().putString("timetable_" + klass, arr.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun subjects(ctx: Context, klass: String): List<String> {
        val out = ArrayList<String>()
        try {
            val g = loadTimetable(ctx, klass)
            for (row in g) for (cell in row) {
                val s = cell.trim()
                if (s.isNotEmpty() && !out.contains(s)) out.add(s)
            }
            for (n in loadNotes(ctx, klass)) {
                val s = n.subject.trim()
                if (s.isNotEmpty() && !out.contains(s)) out.add(s)
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun nextLessonToday(ctx: Context, klass: String): String? {
        return try {
            val grid = loadTimetable(ctx, klass)
            var any = false
            for (row in grid) for (cell in row) if (cell.trim().isNotEmpty()) any = true
            if (!any) {
                null
            } else {
                val idx = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
                    Calendar.SUNDAY -> 0
                    Calendar.MONDAY -> 1
                    Calendar.TUESDAY -> 2
                    Calendar.WEDNESDAY -> 3
                    Calendar.THURSDAY -> 4
                    Calendar.FRIDAY -> 5
                    else -> -1
                }
                if (idx < 0 || idx > 4) {
                    null
                } else {
                    val now = Calendar.getInstance()
                    val nowStr = padded(now.get(Calendar.HOUR_OF_DAY)) + ":" + padded(now.get(Calendar.MINUTE))
                    val row = grid[idx]
                    var firstToday: String? = null
                    var next: String? = null
                    for (p in 0 until 8) {
                        val s = row[p].trim()
                        if (s.isEmpty()) continue
                        if (firstToday == null) firstToday = s
                        if (next == null && PERIODS[p] > nowStr) next = s + " \u00b7 " + PERIODS[p]
                    }
                    when {
                        next != null -> next
                        firstToday == null -> "no lessons"
                        else -> "no more lessons"
                    }
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    fun loadExams(ctx: Context, klass: String): List<ExamItem> {
        val out = ArrayList<ExamItem>()
        try {
            val raw = sp(ctx).getString("exams_" + klass, null)
            if (raw != null) {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val n = o.optString("name", "").trim()
                    val d = o.optString("date", "").trim()
                    if (n.isNotEmpty() && d.isNotEmpty()) out.add(ExamItem(n, d))
                }
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun saveExams(ctx: Context, klass: String, list: List<ExamItem>) {
        try {
            val arr = JSONArray()
            for (e in list) {
                val o = JSONObject()
                o.put("name", e.name)
                o.put("date", e.date)
                arr.put(o)
            }
            sp(ctx).edit().putString("exams_" + klass, arr.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun soonestExam(ctx: Context, klass: String): Pair<String, Int>? {
        var best: Pair<String, Int>? = null
        try {
            val today = LocalDate.now()
            for (e in loadExams(ctx, klass)) {
                try {
                    val d = LocalDate.parse(e.date)
                    val days = ChronoUnit.DAYS.between(today, d).toInt()
                    val b = best
                    if (days in 0..30 && (b == null || days < b.second)) best = e.name to days
                } catch (ex: Exception) {
                }
            }
        } catch (e: Exception) {
        }
        return best
    }

    fun loadNotes(ctx: Context, klass: String): List<NoteItem> {
        val out = ArrayList<NoteItem>()
        try {
            val raw = sp(ctx).getString("notes_" + klass, null)
            if (raw != null) {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    out.add(
                        NoteItem(
                            subject = o.optString("subject", ""),
                            title = o.optString("title", ""),
                            text = o.optString("text", "")
                        )
                    )
                }
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun saveNotes(ctx: Context, klass: String, list: List<NoteItem>) {
        try {
            val arr = JSONArray()
            for (n in list) {
                val o = JSONObject()
                o.put("subject", n.subject)
                o.put("title", n.title)
                o.put("text", n.text)
                arr.put(o)
            }
            sp(ctx).edit().putString("notes_" + klass, arr.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun markDoneToday(ctx: Context) {
        try {
            val cur = sp(ctx).getStringSet("done_days", emptySet<String>()) ?: emptySet<String>()
            val next = cur.toMutableSet()
            next.add(LocalDate.now().toString())
            sp(ctx).edit().putStringSet("done_days", next).apply()
        } catch (e: Exception) {
        }
    }

    fun streak(ctx: Context): Int {
        var count = 0
        try {
            val days = sp(ctx).getStringSet("done_days", emptySet<String>()) ?: emptySet<String>()
            var d = LocalDate.now()
            if (!days.contains(d.toString())) d = d.minusDays(1)
            while (days.contains(d.toString()) && count < 400) {
                count++
                d = d.minusDays(1)
            }
        } catch (e: Exception) {
            count = 0
        }
        return count
    }

    private fun weekKey(): String {
        val now = LocalDate.now()
        val offset = (now.dayOfWeek.value + 6) % 7
        return now.minusDays(offset.toLong()).toString()
    }

    fun syncClassPoints(ctx: Context, klass: String, posts: List<Post>): Int {
        var size = 0
        try {
            val key = "class_points_" + klass
            val wk = weekKey()
            val set = LinkedHashSet<String>()
            val old = sp(ctx).getString(key, null)
            if (old != null) {
                val obj = JSONObject(old)
                val arr = obj.optJSONArray(wk)
                if (arr != null) for (i in 0 until arr.length()) set.add(arr.optString(i, ""))
            }
            for (p in posts) {
                for (n in p.doneNames) {
                    if (n.isNotBlank()) set.add(p.id + "|" + n)
                }
            }
            val fresh = JSONObject()
            fresh.put(wk, JSONArray(set.toList()))
            sp(ctx).edit().putString(key, fresh.toString()).apply()
            size = set.size
        } catch (e: Exception) {
            size = currentPoints(ctx, klass)
        }
        return size
    }

    fun currentPoints(ctx: Context, klass: String): Int {
        var n = 0
        try {
            val raw = sp(ctx).getString("class_points_" + klass, null)
            if (raw != null) {
                val arr = JSONObject(raw).optJSONArray(weekKey())
                if (arr != null) n = arr.length()
            }
        } catch (e: Exception) {
            n = 0
        }
        return n
    }
}

@Composable
fun CalendarScreen(pal: WcPalette, scale: Float, posts: List<Post>) {
    val ts = scale
    var year by remember { mutableStateOf(Calendar.getInstance().get(Calendar.YEAR)) }
    var month by remember { mutableStateOf(Calendar.getInstance().get(Calendar.MONTH)) }
    val marked = HashMap<String, Int>()
    for (p in posts) {
        val d = p.due ?: continue
        marked[d] = (marked[d] ?: 0) + 1
    }
    val cal = Calendar.getInstance()
    cal.set(year, month, 1)
    val title = SimpleDateFormat("MMMM yyyy", Locale.UK).format(cal.time)
    val offset = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val weeks = (offset + days + 6) / 7
    val headers = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
    val monthPrefix = year.toString() + "-" + padded(month + 1) + "-"
    val monthPosts = posts.filter { it.due != null && it.due.startsWith(monthPrefix) }
        .sortedWith(compareBy<Post> { it.due ?: "" }.thenBy { it.dueTime ?: "99:99" })
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(34.dp).background(pal.chipBg, RoundedCornerShape(10.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                    .clickable {
                        val c = Calendar.getInstance()
                        c.set(year, month, 1)
                        c.add(Calendar.MONTH, -1)
                        year = c.get(Calendar.YEAR)
                        month = c.get(Calendar.MONTH)
                    },
                contentAlignment = Alignment.Center
            ) { Text("\u2039", color = pal.txt, fontSize = 18.sp) }
            Text(
                title, color = pal.txt, fontSize = (14.5f * ts).sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier.size(34.dp).background(pal.chipBg, RoundedCornerShape(10.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                    .clickable {
                        val c = Calendar.getInstance()
                        c.set(year, month, 1)
                        c.add(Calendar.MONTH, 1)
                        year = c.get(Calendar.YEAR)
                        month = c.get(Calendar.MONTH)
                    },
                contentAlignment = Alignment.Center
            ) { Text("\u203A", color = pal.txt, fontSize = 18.sp) }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            headers.forEach { h ->
                Text(h, color = pal.dim, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))
        for (w in 0 until weeks) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (dow in 0 until 7) {
                    val cell = w * 7 + dow
                    val day = cell - offset + 1
                    Box(modifier = Modifier.weight(1f).height(42.dp), contentAlignment = Alignment.Center) {
                        if (day in 1..days) {
                            val stamp = year.toString() + "-" + padded(month + 1) + "-" + padded(day)
                            val has = marked.containsKey(stamp)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    day.toString(),
                                    color = if (has) pal.accentText else pal.txt,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (has) FontWeight.Bold else FontWeight.Normal
                                )
                                if (has) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(modifier = Modifier.size(5.dp).background(pal.accent, CircleShape))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Due this month", color = pal.dim, fontSize = 11.5.sp)
        Spacer(Modifier.height(4.dp))
        if (monthPosts.isEmpty()) {
            Text("Nothing due in " + title, color = pal.dim, fontSize = 12.5.sp)
        }
        monthPosts.forEach { p ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    .background(pal.cardSolid, RoundedCornerShape(12.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                val first = p.body.trim().split("\n").firstOrNull() ?: p.body.trim()
                Text(
                    first.ifEmpty { "(no text)" }, color = pal.txt, fontSize = (13f * ts).sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                val whenStr = (p.due ?: "") + (if (p.dueTime != null) " " + p.dueTime else "") + " \u00b7 " + p.author
                Text(whenStr, color = pal.dim, fontSize = (11f * ts).sp)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

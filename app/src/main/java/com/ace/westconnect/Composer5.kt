package com.ace.westconnect
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
@Composable
fun Composer5(
pal: WcPalette,
klass: String,
onClose: () -> Unit,
onSend: (String, String?, String?, String?, List<String>, PickedFile?) -> Unit,
busy: Boolean = false,
error: String? = null,
editing: Boolean = false,
initialBody: String = "",
initialTag: String? = null,
initialDueDate: String? = null,
initialDueTime: String? = null,
onDraftChange: (String, String?, String?, String?) -> Unit = { _, _, _, _ -> },
onDiscardDraft: () -> Unit = {}
) {
val ctx = LocalContext.current
val scope = rememberCoroutineScope()
var draft by remember { mutableStateOf(initialBody) }
var tag by remember { mutableStateOf(initialTag) }
var dueDate by remember { mutableStateOf(initialDueDate) }
var dueTime by remember { mutableStateOf(initialDueTime) }
var pollOn by remember { mutableStateOf(false) }
val pollFields = remember { mutableStateListOf("", "") }
var picked by remember { mutableStateOf<PickedFile?>(null) }
var picking by remember { mutableStateOf(false) }
var attachNote by remember { mutableStateOf<String?>(null) }
var showMore by remember { mutableStateOf(false) }
var tagMenu by remember { mutableStateOf(false) }
var showCal by remember { mutableStateOf(false) }
var showTime by remember { mutableStateOf(false) }
var calYear by remember { mutableStateOf(Calendar.getInstance().get(Calendar.YEAR)) }
var calMonth by remember { mutableStateOf(Calendar.getInstance().get(Calendar.MONTH)) }
var timeH by remember { mutableStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
var timeM by remember { mutableStateOf(Calendar.getInstance().get(Calendar.MINUTE)) }
LaunchedEffect(draft, tag, dueDate, dueTime, editing) {
if (!editing) onDraftChange(draft, tag, dueDate, dueTime)
}
val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
if (uri != null) {
scope.launch {
picking = true
attachNote = null
val got = withContext(Dispatchers.IO) { readPicked(ctx, uri) }
picking = false
if (got == null) attachNote = "Could not attach that file (5 MB max)"
else picked = got
}
}
}
fun openDue() {
val c = Calendar.getInstance()
val parts = dueDate?.split("-")
if (parts != null && parts.size == 3) {
val y = parts[0].toIntOrNull()
val m = parts[1].toIntOrNull()
val d = parts[2].toIntOrNull()
if (y != null && m != null && d != null) c.set(y, m - 1, d)
}
calYear = c.get(Calendar.YEAR)
calMonth = c.get(Calendar.MONTH)
showCal = true
}
fun pickDay(year: Int, month: Int, day: Int) {
dueDate = year.toString() + "-" + padded(month + 1) + "-" + padded(day)
val tp = dueTime?.split(":")
val h = tp?.getOrNull(0)?.toIntOrNull()
val m = tp?.getOrNull(1)?.toIntOrNull()
val now = Calendar.getInstance()
timeH = h ?: now.get(Calendar.HOUR_OF_DAY)
timeM = m ?: now.get(Calendar.MINUTE)
showCal = false
showTime = true
}
fun openPicker() {
if (!busy && !picking) {
attachNote = null
showMore = false
try {
picker.launch(arrayOf("image/*", "application/pdf"))
} catch (e: Exception) {
attachNote = "No file picker on this phone"
}
}
}
BackHandler {
when {
showMore -> showMore = false
showCal -> showCal = false
showTime -> showTime = false
tagMenu -> tagMenu = false
else -> onClose()
}
}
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
.heightIn(max = 620.dp)
.background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
.border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) {}
.verticalScroll(rememberScrollState())
.padding(18.dp)
) {
Text(if (editing) "Edit post" else "Post to " + klass, color = pal.txt, fontSize = 16.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(10.dp))
OutlinedTextField(
value = draft,
onValueChange = { draft = it.take(500) },
placeholder = { Text("Homework, a match, something lost\u2026", color = pal.dim) },
modifier = Modifier.fillMaxWidth().height(110.dp),
shape = RoundedCornerShape(14.dp),
colors = outlinedColors(pal)
)
Spacer(Modifier.height(10.dp))
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
val dueLabel = if (dueDate == null) "Due date"
else "Due " + dueDate + (if (dueTime != null) " " + dueTime else "")
val dueOn = dueDate != null
Row(
modifier = Modifier
.weight(1f)
.height(44.dp)
.background(if (dueOn) pal.accent.copy(alpha = 0.2f) else pal.chipBg, RoundedCornerShape(999.dp))
.border(1.dp, if (dueOn) pal.accent.copy(alpha = 0.6f) else pal.outline, RoundedCornerShape(999.dp))
.clickable { openDue() }
.padding(horizontal = if (pal.bigButtons) 16.dp else 12.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text(
dueLabel,
color = if (dueOn) pal.accentText else pal.txt,
fontSize = 12.5.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis,
modifier = Modifier.weight(1f)
)
if (dueOn) {
Text(
"\u00d7",
color = pal.accentText,
fontSize = 15.sp,
modifier = Modifier
.clickable { dueDate = null; dueTime = null }
.padding(start = 6.dp)
)
}
}
Box(modifier = Modifier.weight(1f).height(44.dp)) {
Row(
modifier = Modifier
.fillMaxWidth()
.height(44.dp)
.background(
if (tag != null) pal.accent.copy(alpha = 0.2f) else pal.chipBg,
RoundedCornerShape(999.dp)
)
.border(
1.dp,
if (tag != null) pal.accent.copy(alpha = 0.6f) else pal.outline,
RoundedCornerShape(999.dp)
)
.clickable { tagMenu = true }
.padding(horizontal = if (pal.bigButtons) 16.dp else 12.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text(
tag ?: "Tag",
color = if (tag != null) pal.accentText else pal.txt,
fontSize = 12.5.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis,
modifier = Modifier.weight(1f)
)
Text("\u25BE", color = pal.txt, fontSize = 12.sp)
}
DropdownMenu(
expanded = tagMenu,
onDismissRequest = { tagMenu = false }
) {
DropdownMenuItem(
text = { Text("None") },
onClick = { tag = null; tagMenu = false }
)
TAGS.forEach { t ->
DropdownMenuItem(
text = { Text(t) },
onClick = { tag = t; tagMenu = false }
)
} // forEach tag
} // tag menu
} // tag box
} // due and tag row
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
Chip(
pal = pal,
text = "\u22EF",
on = pollOn || picked != null,
onClick = { showMore = true }
)
val filledPoll = pollFields.count { it.trim().isNotEmpty() }
val pk = picked
if (pollOn) {
MiniPill(
pal = pal,
text = "Poll \u00b7 " + filledPoll + if (filledPoll == 1) " option" else " options",
onRemove = { pollOn = false }
)
}
if (picking) {
MiniPill(pal = pal, text = "Reading file\u2026", onRemove = null)
} else if (pk != null) {
MiniPill(
pal = pal,
text = pk.name,
onRemove = { picked = null; attachNote = null },
modifier = Modifier.weight(1f)
)
}
if (!pollOn && pk == null && !picking) {
Text(
"Add a poll or attach a file",
color = pal.dim,
fontSize = 11.5.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis,
modifier = Modifier.weight(1f)
)
}
}
if (pollOn) {
Spacer(Modifier.height(8.dp))
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically
) {
Text("Poll options", color = pal.dim, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
Chip(pal = pal, text = "Remove poll", on = false, danger = true, onClick = { pollOn = false })
}
Spacer(Modifier.height(6.dp))
pollFields.forEachIndexed { i, value ->
Row(
modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
verticalAlignment = Alignment.CenterVertically
) {
Box(
modifier = Modifier
.size(26.dp)
.background(pal.chipBg, CircleShape)
.border(1.dp, pal.line, CircleShape),
contentAlignment = Alignment.Center
) {
Text((i + 1).toString(), color = pal.dim, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
}
Spacer(Modifier.width(6.dp))
OutlinedTextField(
value = value,
onValueChange = { pollFields[i] = it.take(60) },
placeholder = { Text("Option " + (i + 1) + if (i > 1) " (optional)" else "", color = pal.dim) },
singleLine = true,
modifier = Modifier.weight(1f),
shape = RoundedCornerShape(12.dp),
colors = outlinedColors(pal)
)
if (i > 1) {
Spacer(Modifier.width(4.dp))
Box(
modifier = Modifier
.size(30.dp)
.background(pal.chipBg, CircleShape)
.border(1.dp, pal.line, CircleShape)
.clickable { pollFields.removeAt(i) },
contentAlignment = Alignment.Center
) { Text("\u00d7", color = pal.dangerText, fontSize = 15.sp) }
}
}
}
if (pollFields.size < 6) {
Spacer(Modifier.height(2.dp))
MiniPill(
pal = pal,
text = "+ Add option",
onRemove = null,
onClick = { pollFields.add("") }
)
}
}
if (attachNote != null) {
Spacer(Modifier.height(6.dp))
Text(attachNote ?: "", color = pal.danger, fontSize = 12.sp)
}
if (error != null) {
Spacer(Modifier.height(8.dp))
Text(error, color = pal.danger, fontSize = 12.5.sp)
}
Spacer(Modifier.height(12.dp))
Button(
onClick = {
val opts = pollFields.map { it.trim() }.filter { it.isNotEmpty() }
onSend(draft.trim(), tag, dueDate, dueTime, if (pollOn) opts else emptyList(), picked)
},
enabled = !busy,
modifier = Modifier.fillMaxWidth().height(48.dp),
shape = RoundedCornerShape(14.dp),
colors = ButtonDefaults.buttonColors(
containerColor = pal.accent, contentColor = pal.onAccent
)
) {
if (busy) {
if (pal.lessMotion) {
Box(modifier = Modifier.size(10.dp).background(pal.onAccent, CircleShape))
} else {
CircularProgressIndicator(color = pal.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
}
} else {
Text(if (editing) "Save" else "Post", fontWeight = FontWeight.Bold)
}
}
Spacer(Modifier.height(6.dp))
Box(
modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { onClose() }.padding(8.dp),
contentAlignment = Alignment.Center
) { Text("Cancel", color = pal.dim, fontSize = 13.sp) }
if (!editing && (draft.isNotEmpty() || tag != null || dueDate != null || dueTime != null)) {
Box(
modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) {
draft = ""
tag = null
dueDate = null
dueTime = null
pollOn = false
pollFields.clear()
pollFields.add("")
pollFields.add("")
picked = null
onDiscardDraft()
}.padding(8.dp),
contentAlignment = Alignment.Center
) { Text("Discard draft", color = pal.dangerText, fontSize = 12.5.sp) }
}
}
if (showMore) {
Box(
modifier = Modifier
.fillMaxSize()
.background(Color(0x66000000))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) { showMore = false }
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
Text("More", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(10.dp))
ActionWideButton(
pal = pal,
text = if (pollOn) "Remove poll" else "Add a poll",
enabled = !busy,
onClick = {
pollOn = !pollOn
if (pollOn && pollFields.size < 2) {
pollFields.clear()
pollFields.add("")
pollFields.add("")
}
showMore = false
}
)
Spacer(Modifier.height(8.dp))
ActionWideButton(
pal = pal,
text = if (picked != null) "Replace file" else "Attach file",
enabled = !busy && !picking,
onClick = { openPicker() }
)
Spacer(Modifier.height(8.dp))
Box(
modifier = Modifier.fillMaxWidth()
.clickable(enabled = !busy) { showMore = false }
.padding(8.dp),
contentAlignment = Alignment.Center
) { Text("Cancel", color = pal.dim, fontSize = 13.sp) }
}
}
}
if (showCal) {
DueCalendarBox(
pal = pal,
year = calYear,
month = calMonth,
selected = dueDate,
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
onPick = { d -> pickDay(calYear, calMonth, d) },
onCancel = { showCal = false }
)
}
if (showTime) {
TimeChoiceBox(
pal = pal,
hour = timeH,
minute = timeM,
onHour = { timeH = it },
onMinute = { timeM = it },
onCancel = { showTime = false },
onOk = {
dueTime = padded(timeH) + ":" + padded(timeM)
showTime = false
}
)
}
}
}

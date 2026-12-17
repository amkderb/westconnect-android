package com.ace.westconnect

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

val TAGS = listOf("homework", "quiz", "test", "trip", "match")

fun padded(n: Int): String = if (n < 10) "0" + n else "" + n

class PickedFile(val name: String, val mime: String, val bytes: ByteArray)

private fun readPicked(ctx: Context, uri: Uri): PickedFile? {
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
        val bytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.size > 5 * 1024 * 1024) return null
        PickedFile(name, mime, bytes)
    } catch (e: Exception) {
        null
    }
}

@Composable
fun Composer(
    pal: WcPalette,
    klass: String,
    onClose: () -> Unit,
    onSend: (String, String?, String?, String?, List<String>, PickedFile?) -> Unit,
    busy: Boolean = false,
    error: String? = null
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf<String?>(null) }
    var dueDate by remember { mutableStateOf<String?>(null) }
    var dueTime by remember { mutableStateOf<String?>(null) }
    var pollOn by remember { mutableStateOf(false) }
    val pollFields = remember { mutableStateListOf("", "", "", "") }
    var picked by remember { mutableStateOf<PickedFile?>(null) }
    var picking by remember { mutableStateOf(false) }
    var attachNote by remember { mutableStateOf<String?>(null) }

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
            Text("Post to " + klass, color = pal.txt, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
            Text("Tag", color = pal.dim, fontSize = 11.5.sp)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TAGS.forEach { t ->
                    Chip(pal = pal, text = t, on = tag == t, onClick = { tag = if (tag == t) null else t })
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Chip(
                    pal = pal,
                    text = if (dueDate == null) "No due date"
                    else "Due " + dueDate + (if (dueTime != null) " " + dueTime else ""),
                    on = dueDate != null,
                    onClick = {
                        val cal = Calendar.getInstance()
                        DatePickerDialog(
                            ctx,
                            { _, y, m, d ->
                                dueDate = y.toString() + "-" + padded(m + 1) + "-" + padded(d)
                                val tc = Calendar.getInstance()
                                TimePickerDialog(
                                    ctx,
                                    { _, hh, mm ->
                                        dueTime = padded(hh) + ":" + padded(mm)
                                    },
                                    tc.get(Calendar.HOUR_OF_DAY), tc.get(Calendar.MINUTE), true
                                ).show()
                            },
                            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    }
                )
                if (dueDate != null) {
                    Chip(pal = pal, text = "Clear date", on = false, onClick = { dueDate = null; dueTime = null })
                }
                Chip(pal = pal, text = if (pollOn) "Poll on" else "Add a poll", on = pollOn, onClick = { pollOn = !pollOn })
            }

            if (pollOn) {
                Spacer(Modifier.height(8.dp))
                for (i in 0..3) {
                    OutlinedTextField(
                        value = pollFields[i],
                        onValueChange = { pollFields[i] = it.take(60) },
                        placeholder = { Text("option " + (i + 1) + if (i > 1) " (optional)" else "", color = pal.dim) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = outlinedColors(pal)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Chip(
                    pal = pal,
                    text = "\uD83D\uDCCE Attach",
                    on = picked != null,
                    onClick = {
                        if (!busy && !picking) {
                            attachNote = null
                            try {
                                picker.launch(arrayOf("image/*", "application/pdf"))
                            } catch (e: Exception) {
                                attachNote = "No file picker on this phone"
                            }
                        }
                    }
                )
                val pk = picked
                if (picking) {
                    Text("Reading the file\u2026", color = pal.dim, fontSize = 12.sp)
                } else if (pk != null) {
                    Text(
                        pk.name,
                        color = pal.dim,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Chip(pal = pal, text = "\u00d7", on = false, onClick = { picked = null; attachNote = null })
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
                    CircularProgressIndicator(color = pal.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Text("Post", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { onClose() }.padding(8.dp),
                contentAlignment = Alignment.Center
            ) { Text("Cancel", color = pal.dim, fontSize = 13.sp) }
        }
    }
}

@Composable
fun SignIn(
    pal: WcPalette,
    name: String, onName: (String) -> Unit,
    secret: String, onSecret: (String) -> Unit,
    useCode: Boolean, onToggle: () -> Unit,
    busy: Boolean, note: String?, onGo: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(38.dp).background(pal.grad, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("W", color = pal.onAccent, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("WestConnect", color = pal.txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("not signed in", color = pal.dim, fontSize = 11.5.sp)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(pal.cardSolid, RoundedCornerShape(22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(22.dp))
                .padding(18.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(pal.grad, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("W", color = pal.onAccent, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text("Sign in to WestConnect", color = pal.txt, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                if (useCode) "Enter your name and passcode." else "Enter your name and password.",
                color = pal.dim, fontSize = 12.5.sp
            )
            Spacer(Modifier.height(14.dp))

            Text("Name", color = pal.dim, fontSize = 11.5.sp)
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = name, onValueChange = onName, singleLine = true,
                placeholder = { Text("e.g. Ahmed", color = pal.dim) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = outlinedColors(pal)
            )

            Spacer(Modifier.height(12.dp))
            Text(if (useCode) "Passcode" else "Password", color = pal.dim, fontSize = 11.5.sp)
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = secret, onValueChange = onSecret, singleLine = true,
                placeholder = { Text(if (useCode) "4 digits" else "your password", color = pal.dim) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (useCode) KeyboardType.Number else KeyboardType.Password
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = outlinedColors(pal)
            )

            if (note != null) {
                Spacer(Modifier.height(10.dp))
                Text(note, color = pal.danger, fontSize = 12.5.sp)
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onGo,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = pal.accent,
                    contentColor = pal.onAccent
                )
            ) {
                if (busy) CircularProgressIndicator(color = pal.bg, strokeWidth = 2.dp)
                else Text("Sign in", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { onToggle() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (useCode) "Use password instead" else "Use passcode instead",
                    color = pal.dim, fontSize = 12.5.sp
                )
            }
        }
    }
}

@Composable
fun outlinedColors(pal: WcPalette) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = pal.accent,
    unfocusedBorderColor = pal.line,
    focusedTextColor = pal.txt,
    unfocusedTextColor = pal.txt,
    focusedContainerColor = pal.fieldBg,
    unfocusedContainerColor = pal.fieldBg,
    cursorColor = pal.accent
)

@Composable
fun AttachmentView(pal: WcPalette, ts: Float, p: Post) {
    val url = p.fileUrl ?: return
    val label = p.fileName ?: "file"
    if (!Wc.looksLikeImage(url, p.fileName)) {
        Text("Attachment: " + label, color = pal.accentText, fontSize = (12.5f * ts).sp, maxLines = 2)
        return
    }
    var bmp by remember(url) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        val got = withContext(Dispatchers.IO) { Wc.fetchImage(url) }
        bmp = got
        failed = got == null
    }
    val b = bmp
    if (b != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp, max = 360.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(pal.chipBg),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth()
            )
        }
    } else {
        Text(
            if (failed) "Attachment: " + label else "Loading attachment\u2026",
            color = if (failed) pal.accentText else pal.dim,
            fontSize = (12.5f * ts).sp,
            maxLines = 2
        )
    }
}

@Composable
fun PostCard(
    pal: WcPalette, scale: Float,
    p: Post, me: Member,
    onReact: (String) -> Unit, onDone: () -> Unit,
    onComments: () -> Unit, onDelete: () -> Unit,
    onVote: (Int) -> Unit
) {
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
            Box(
                modifier = Modifier.size(28.dp).background(avatarBrush(p.author), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(initials(p.author), color = pal.onAccent,
                    fontSize = (11f * ts).sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            Text(p.author, color = pal.txt, fontSize = (13f * ts).sp,
                fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.SemiBold,
                modifier = Modifier.weight(1f))
            Text(whenText(p.created), color = pal.dim, fontSize = (11f * ts).sp)
        }

        Spacer(Modifier.height(9.dp))
        Text(p.body, color = pal.txt, fontSize = (15f * ts).sp, lineHeight = (21f * ts).sp,
            fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.Normal)

        val bits = ArrayList<String>()
        p.tag?.let { bits.add(it) }
        p.due?.let { bits.add("due " + it + (if (p.dueTime != null) " " + p.dueTime else "")) }
        if (bits.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            Text(bits.joinToString(" \u00b7 "), color = pal.dim, fontSize = (11.5f * ts).sp)
        }

        if (p.fileUrl != null) {
            Spacer(Modifier.height(9.dp))
            AttachmentView(pal = pal, ts = ts, p = p)
        }

        if (p.poll.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            val total = p.votes.values.sum()
            p.poll.forEachIndexed { i, label ->
                val n = p.votes[i] ?: 0
                val pct = if (total == 0) 0 else (n * 100) / total
                val mine = p.myVote == i
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .background(
                            pal.accent.copy(alpha = if (mine) 0.22f else 0.08f),
                            RoundedCornerShape(12.dp)
                        )
                        .border(
                            1.dp,
                            if (mine) pal.accent.copy(alpha = 0.7f) else pal.line,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onVote(i) }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(label + "  " + n + " (" + pct + "%)", color = pal.txt, fontSize = (12.5f * ts).sp)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(if (total == 1) "1 vote" else total.toString() + " votes", color = pal.dim, fontSize = (11f * ts).sp)
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Wc.EMOJIS.forEach { e ->
                val n = p.counts[e] ?: 0
                Chip(
                    pal = pal,
                    text = e + if (n > 0) " " + n else "",
                    on = p.myReaction == e,
                    onClick = { onReact(e) },
                    scale = ts
                )
            }
            Chip(pal = pal, text = "Comments", on = false, onClick = onComments, scale = ts)
            if (p.uid == me.uid) {
                Chip(pal = pal, text = "Delete", on = false, onClick = onDelete, danger = true, scale = ts)
            }
        }

        Spacer(Modifier.height(8.dp))
        Chip(
            pal = pal,
            text = if (p.myDone) "I did it \u2713" else "I did it",
            on = p.myDone,
            onClick = onDone,
            scale = ts
        )
        if (p.doneNames.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text("did it: " + p.doneNames.joinToString(", "), color = pal.dim, fontSize = (11f * ts).sp)
        }
    }
}

@Composable
fun Chip(
    pal: WcPalette,
    text: String, on: Boolean, onClick: () -> Unit,
    danger: Boolean = false, scale: Float = 1f
) {
    val border = if (on) pal.accent.copy(alpha = 0.6f) else pal.line
    val bg = if (on) pal.accent.copy(alpha = 0.2f) else pal.chipBg
    val fg = when {
        danger -> pal.dangerText
        on -> pal.accentText
        else -> pal.dim
    }
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(999.dp))
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(
                horizontal = if (pal.bigButtons) 16.dp else 12.dp,
                vertical = if (pal.bigButtons) 11.dp else 7.dp
            )
    ) {
        Text(text, color = fg, fontSize = (12f * scale).sp)
    }
}

@Composable
fun CommentsSheet(
    pal: WcPalette, scale: Float,
    post: Post, comments: List<Comment>, draft: String,
    onDraft: (String) -> Unit, onClose: () -> Unit, onSend: () -> Unit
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
                .height(460.dp)
                .background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Comments", color = pal.txt, fontSize = (16f * ts).sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier.clickable { onClose() }.padding(6.dp)
                ) { Text("Close", color = pal.dim, fontSize = (12.5f * ts).sp) }
            }
            Spacer(Modifier.height(6.dp))
            Text(post.author + ": " + post.body, color = pal.dim, fontSize = (11.5f * ts).sp, maxLines = 2)

            Spacer(Modifier.height(8.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(comments) { c ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(c.author, color = pal.txt, fontSize = (12f * ts).sp,
                            fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.SemiBold)
                        Text(c.body, color = pal.txt, fontSize = (13.5f * ts).sp,
                            fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.Normal)
                    }
                }
                if (comments.isEmpty()) {
                    item { Text("No comments yet.", color = pal.dim, fontSize = (12f * ts).sp) }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraft,
                    placeholder = { Text("Write a comment", color = pal.dim, fontSize = (13.5f * ts).sp) },
                    textStyle = TextStyle(color = pal.txt, fontSize = (13.5f * ts).sp),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = outlinedColors(pal)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onSend,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = pal.accent, contentColor = pal.onAccent
                    )
                ) { Text("Send", fontSize = (13f * ts).sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun ToggleRow(
    pal: WcPalette,
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    subtitle: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = pal.txt,
                fontSize = 13.5.sp,
                fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.Medium
            )
            if (subtitle != null) {
                Text(subtitle, color = pal.dim, fontSize = 11.5.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = pal.onAccent,
                checkedTrackColor = pal.accent,
                checkedBorderColor = pal.accent,
                uncheckedThumbColor = pal.dim,
                uncheckedTrackColor = pal.chipBg,
                uncheckedBorderColor = pal.line
            )
        )
    }
}

@Composable
fun InfoRow(pal: WcPalette, label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(pal.chipBg, RoundedCornerShape(12.dp))
            .border(1.dp, pal.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = pal.dim, fontSize = 12.sp, modifier = Modifier.width(64.dp))
        Text(
            value,
            color = pal.txt,
            fontSize = 13.sp,
            fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
fun SignOutBox(pal: WcPalette, onSignOut: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(pal.danger.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .border(1.dp, pal.danger.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable { onSignOut() }
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("Sign out", color = pal.dangerText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SettingsSheet(
    pal: WcPalette,
    member: Member,
    theme: String, accent: String, textSize: String,
    onTheme: (String) -> Unit, onAccent: (String) -> Unit, onTextSize: (String) -> Unit,
    bold: Boolean, onBold: (Boolean) -> Unit,
    bigButtons: Boolean, onBigButtons: (Boolean) -> Unit,
    highContrast: Boolean, onHighContrast: (Boolean) -> Unit,
    refreshOnResume: Boolean, onRefreshOnResume: (Boolean) -> Unit,
    onClose: () -> Unit, onSignOut: () -> Unit
) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    var tab by remember { mutableStateOf("Profile") }
    var copied by remember { mutableStateOf(false) }
    var clearedNote by remember { mutableStateOf<String?>(null) }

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", color = pal.txt, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier.clickable { onClose() }.padding(6.dp)
                ) { Text("Close", color = pal.dim, fontSize = 12.5.sp) }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Profile", "Look", "Alerts", "Data", "Account").forEach { name ->
                    Chip(pal = pal, text = name, on = tab == name, onClick = { tab = name })
                }
            }

            Spacer(Modifier.height(16.dp))

            when (tab) {
                "Profile" -> {
                    Column {
                        Text("Profile", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        InfoRow(pal, "Name", member.name)
                        Spacer(Modifier.height(8.dp))
                        InfoRow(pal, "Class", member.klass)
                        Spacer(Modifier.height(8.dp))
                        InfoRow(pal, "Role", member.role)
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(pal.strongBg, RoundedCornerShape(14.dp))
                                .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                                .clickable {
                                    clip.setText(AnnotatedString(member.name + " \u00b7 " + member.klass))
                                    copied = true
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Copy account details", color = pal.txt, fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                        if (copied) {
                            Spacer(Modifier.height(6.dp))
                            Text("Copied name and class to the clipboard", color = pal.dim, fontSize = 11.5.sp)
                        }
                        Spacer(Modifier.height(20.dp))
                        SignOutBox(pal, onSignOut)
                    }
                }
                "Look" -> {
                    Column {
                        Text("Theme", color = pal.dim, fontSize = 11.5.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip(pal = pal, text = "Dark", on = theme != "light", onClick = { onTheme("dark") })
                            Chip(pal = pal, text = "Light", on = theme == "light", onClick = { onTheme("light") })
                        }

                        Spacer(Modifier.height(16.dp))
                        Text("Accent colour", color = pal.dim, fontSize = 11.5.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ACCENTS.forEach { pair ->
                                val key = pair.first
                                val color = pair.second
                                val selected = (if (accent.isEmpty()) "blue" else accent) == key
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(color, CircleShape)
                                        .border(
                                            if (selected) 3.dp else 1.dp,
                                            if (selected) pal.txt else pal.line,
                                            CircleShape
                                        )
                                        .clickable { onAccent(key) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Text("\u2713", color = pal.onAccent, fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Text("Text size", color = pal.dim, fontSize = 11.5.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("small" to "Small", "normal" to "Normal", "large" to "Large").forEach { pair ->
                                val key = pair.first
                                val label = pair.second
                                val selected = (if (textSize.isEmpty()) "normal" else textSize) == key
                                Chip(pal = pal, text = label, on = selected, onClick = { onTextSize(key) })
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        Text("Display", color = pal.dim, fontSize = 11.5.sp)
                        Spacer(Modifier.height(4.dp))
                        ToggleRow(
                            pal = pal,
                            title = "Bold text",
                            checked = bold,
                            onChange = onBold,
                            subtitle = "Post body and names in bold"
                        )
                        ToggleRow(
                            pal = pal,
                            title = "Bigger buttons",
                            checked = bigButtons,
                            onChange = onBigButtons,
                            subtitle = "More padding on chips and buttons"
                        )
                        ToggleRow(
                            pal = pal,
                            title = "High contrast",
                            checked = highContrast,
                            onChange = onHighContrast,
                            subtitle = "Brighter text and stronger borders"
                        )
                    }
                }
                "Alerts" -> {
                    Column {
                        Text("Alerts", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        ToggleRow(
                            pal = pal,
                            title = "Refresh when I come back to the app",
                            checked = refreshOnResume,
                            onChange = onRefreshOnResume,
                            subtitle = "Reload the current board when you return to WestConnect"
                        )
                        Spacer(Modifier.height(16.dp))
                        Text("Signed-in account", color = pal.dim, fontSize = 11.5.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(pal.chipBg, RoundedCornerShape(12.dp))
                                .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                member.name,
                                color = pal.txt,
                                fontSize = 13.sp,
                                fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text("read only", color = pal.dim, fontSize = 11.sp)
                        }
                    }
                }
                "Data" -> {
                    Column {
                        Text("Data", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(pal.strongBg, RoundedCornerShape(14.dp))
                                .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                                .clickable {
                                    Wc.clearImageCache()
                                    clearedNote = "Image cache cleared"
                                    Toast.makeText(ctx, "Image cache cleared", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Clear image cache", color = pal.txt, fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                        val cn = clearedNote
                        if (cn != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(cn, color = pal.dim, fontSize = 11.5.sp)
                        }
                        Spacer(Modifier.height(18.dp))
                        Text("App version", color = pal.dim, fontSize = 11.5.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "WestConnect " + Wc.VERSION,
                            color = pal.txt,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                else -> {
                    Column {
                        Text("Account", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Your account and its posts live on the WestConnect server. " +
                                "Signing out clears this phone back to the sign-in screen.",
                            color = pal.dim,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                        Spacer(Modifier.height(18.dp))
                        SignOutBox(pal, onSignOut)
                    }
                }
            }
        }
    }
}

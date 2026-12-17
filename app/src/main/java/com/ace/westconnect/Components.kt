package com.ace.westconnect

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

val TAGS = listOf("homework", "quiz", "test", "trip", "match")

fun padded(n: Int): String = if (n < 10) "0" + n else "" + n

@Composable
fun Composer(
    klass: String,
    onClose: () -> Unit,
    onSend: (String, String?, String?, String?, List<String>) -> Unit
) {
    val ctx = LocalContext.current
    var draft by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf<String?>(null) }
    var dueDate by remember { mutableStateOf<String?>(null) }
    var dueTime by remember { mutableStateOf<String?>(null) }
    var pollOn by remember { mutableStateOf(false) }
    val pollFields = remember { mutableStateListOf("", "", "", "") }

    Box(modifier = Modifier.fillMaxSize().background(Color(0x99000000))) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .background(Color(0xFF0D111A), RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, Line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text("Post to " + klass, color = Txt, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(500) },
                placeholder = { Text("Homework, a match, something lost\u2026", color = Dim) },
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = RoundedCornerShape(14.dp),
                colors = outlinedColors()
            )

            Spacer(Modifier.height(10.dp))
            Text("Tag", color = Dim, fontSize = 11.5.sp)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TAGS.forEach { t ->
                    Chip(text = t, on = tag == t, onClick = { tag = if (tag == t) null else t })
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Chip(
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
                    Chip(text = "Clear date", on = false, onClick = { dueDate = null; dueTime = null })
                }
                Chip(text = if (pollOn) "Poll on" else "Add a poll", on = pollOn, onClick = { pollOn = !pollOn })
            }

            if (pollOn) {
                Spacer(Modifier.height(8.dp))
                for (i in 0..3) {
                    OutlinedTextField(
                        value = pollFields[i],
                        onValueChange = { pollFields[i] = it.take(60) },
                        placeholder = { Text("option " + (i + 1) + if (i > 1) " (optional)" else "", color = Dim) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = outlinedColors()
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val opts = pollFields.map { it.trim() }.filter { it.isNotEmpty() }
                    onSend(draft.trim(), tag, dueDate, dueTime, if (pollOn) opts else emptyList())
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent, contentColor = Color(0xFF08101F)
                )
            ) { Text("Post", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier.fillMaxWidth().clickable { onClose() }.padding(8.dp),
                contentAlignment = Alignment.Center
            ) { Text("Cancel", color = Dim, fontSize = 13.sp) }
        }
    }
}

@Composable
fun SignIn(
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
                modifier = Modifier.size(38.dp).background(Grad, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("W", color = Color(0xFF08101F), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("WestConnect", color = Txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("not signed in", color = Dim, fontSize = 11.5.sp)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(CardSolid, RoundedCornerShape(22.dp))
                .border(1.dp, Line, RoundedCornerShape(22.dp))
                .padding(18.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(Grad, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("W", color = Color(0xFF08101F), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text("Sign in to WestConnect", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                if (useCode) "Enter your name and passcode." else "Enter your name and password.",
                color = Dim, fontSize = 12.5.sp
            )
            Spacer(Modifier.height(14.dp))

            Text("Name", color = Dim, fontSize = 11.5.sp)
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = name, onValueChange = onName, singleLine = true,
                placeholder = { Text("e.g. Ahmed", color = Dim) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = outlinedColors()
            )

            Spacer(Modifier.height(12.dp))
            Text(if (useCode) "Passcode" else "Password", color = Dim, fontSize = 11.5.sp)
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = secret, onValueChange = onSecret, singleLine = true,
                placeholder = { Text(if (useCode) "4 digits" else "your password", color = Dim) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (useCode) KeyboardType.Number else KeyboardType.Password
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = outlinedColors()
            )

            if (note != null) {
                Spacer(Modifier.height(10.dp))
                Text(note, color = Color(0xFFFF5D6C), fontSize = 12.5.sp)
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onGo,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = Color(0xFF08101F)
                )
            ) {
                if (busy) CircularProgressIndicator(color = Bg, strokeWidth = 2.dp)
                else Text("Sign in", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { onToggle() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (useCode) "Use password instead" else "Use passcode instead",
                    color = Dim, fontSize = 12.5.sp
                )
            }
        }
    }
}

@Composable
fun outlinedColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent,
    unfocusedBorderColor = Line,
    focusedTextColor = Txt,
    unfocusedTextColor = Txt,
    focusedContainerColor = Color(0x0DFFFFFF),
    unfocusedContainerColor = Color(0x0DFFFFFF),
    cursorColor = Accent
)

@Composable
fun PostCard(
    p: Post, me: Member,
    onReact: (String) -> Unit, onDone: () -> Unit,
    onComments: () -> Unit, onDelete: () -> Unit,
    onVote: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .background(CardSolid, RoundedCornerShape(18.dp))
            .border(1.dp, Line, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(28.dp).background(avatarBrush(p.author), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(initials(p.author), color = Color(0xFF08101F),
                    fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            Text(p.author, color = Txt, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f))
            Text(whenText(p.created), color = Dim, fontSize = 11.sp)
        }

        Spacer(Modifier.height(9.dp))
        Text(p.body, color = Txt, fontSize = 15.sp, lineHeight = 21.sp)

        val bits = ArrayList<String>()
        p.tag?.let { bits.add(it) }
        p.due?.let { bits.add("due " + it + (if (p.dueTime != null) " " + p.dueTime else "")) }
        if (bits.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            Text(bits.joinToString(" \u00b7 "), color = Dim, fontSize = 11.5.sp)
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
                            Accent.copy(alpha = if (mine) 0.22f else 0.08f),
                            RoundedCornerShape(12.dp)
                        )
                        .border(
                            1.dp,
                            if (mine) Accent.copy(alpha = 0.7f) else Line,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onVote(i) }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(label + "  " + n + " (" + pct + "%)", color = Txt, fontSize = 12.5.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(if (total == 1) "1 vote" else total.toString() + " votes", color = Dim, fontSize = 11.sp)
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
                    text = e + if (n > 0) " " + n else "",
                    on = p.myReaction == e,
                    onClick = { onReact(e) }
                )
            }
            Chip(text = "Comments", on = false, onClick = onComments)
            if (p.uid == me.uid) {
                Chip(text = "Delete", on = false, onClick = onDelete, danger = true)
            }
        }

        Spacer(Modifier.height(8.dp))
        Chip(
            text = if (p.myDone) "I did it \u2713" else "I did it",
            on = p.myDone,
            onClick = onDone
        )
        if (p.doneNames.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text("did it: " + p.doneNames.joinToString(", "), color = Dim, fontSize = 11.sp)
        }
    }
}

@Composable
fun Chip(text: String, on: Boolean, onClick: () -> Unit, danger: Boolean = false) {
    val border = if (on) Accent.copy(alpha = 0.6f) else Line
    val bg = if (on) Accent.copy(alpha = 0.2f) else Color(0x0DFFFFFF)
    val fg = when {
        danger -> Color(0xFFFF8A96)
        on -> Color(0xFFDCE4FF)
        else -> Dim
    }
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(999.dp))
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(text, color = fg, fontSize = 12.sp)
    }
}

@Composable
fun CommentsSheet(
    post: Post, comments: List<Comment>, draft: String,
    onDraft: (String) -> Unit, onClose: () -> Unit, onSend: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0x99000000))) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(460.dp)
                .background(Color(0xFF0D111A), RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, Line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Comments", color = Txt, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier.clickable { onClose() }.padding(6.dp)
                ) { Text("Close", color = Dim, fontSize = 12.5.sp) }
            }
            Spacer(Modifier.height(6.dp))
            Text(post.author + ": " + post.body, color = Dim, fontSize = 11.5.sp, maxLines = 2)

            Spacer(Modifier.height(8.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(comments) { c ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(c.author, color = Txt, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(c.body, color = Txt, fontSize = 13.5.sp)
                    }
                }
                if (comments.isEmpty()) {
                    item { Text("No comments yet.", color = Dim, fontSize = 12.sp) }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraft,
                    placeholder = { Text("Write a comment", color = Dim) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = outlinedColors()
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onSend,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = Color(0xFF08101F)
                    )
                ) { Text("Send", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

package com.ace.westconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val Bg = Color(0xFF080A10)
val CardSolid = Color(0xFF0F1422)
val Line = Color(0x17FFFFFF)
val Txt = Color(0xFFEEF1F7)
val Dim = Color(0xFF8B93A7)
val Accent = Color(0xFF6F8CFF)
val Accent2 = Color(0xFFB06FFF)
val Grad = Brush.linearGradient(listOf(Accent, Accent2))
val PageBg = Brush.verticalGradient(listOf(Color(0xFF0E1426), Bg, Bg))

val BOARDS = listOf(
    "announcements" to "Announcements",
    "homework" to "Homework",
    "matches" to "Matches",
    "lostfound" to "Lost & found",
    "general" to "General"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent, background = Bg, surface = CardSolid, onSurface = Txt
                )
            ) {
                Box(modifier = Modifier.fillMaxSize().background(PageBg)) { App() }
            }
        }
    }
}

fun initials(name: String): String {
    val parts = name.trim().split(" ").filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "?"
    if (parts.size == 1) return parts[0].take(1).uppercase()
    return (parts[0].take(1) + parts[1].take(1)).uppercase()
}

fun avatarBrush(name: String): Brush {
    val palettes = listOf(
        listOf(Color(0xFF6F8CFF), Color(0xFFB06FFF)),
        listOf(Color(0xFF3DDC97), Color(0xFF39C7D6)),
        listOf(Color(0xFFFFB02E), Color(0xFFFF7A59)),
        listOf(Color(0xFFFF6F91), Color(0xFFB06FFF))
    )
    val h = name.hashCode()
    val i = (if (h < 0) -h else h) % palettes.size
    return Brush.linearGradient(palettes[i])
}

fun whenText(iso: String): String {
    return try {
        val t = Instant.parse(iso)
        val mins = (System.currentTimeMillis() - t.toEpochMilli()) / 60000
        when {
            mins < 1 -> "now"
            mins < 60 -> mins.toString() + "m"
            mins < 60 * 24 -> (mins / 60).toString() + "h"
            else -> DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
                .withZone(ZoneId.systemDefault()).format(t)
        }
    } catch (e: Exception) {
        ""
    }
}

@Composable
fun App() {
    val scope = rememberCoroutineScope()

    var member by remember { mutableStateOf<Member?>(null) }
    var posts by remember { mutableStateOf<List<Post>>(emptyList()) }
    var board by remember { mutableStateOf("announcements") }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    var name by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var useCode by remember { mutableStateOf(false) }
    var showComposer by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    fun load(m: Member, b: String) {
        scope.launch {
            try {
                posts = withContext(Dispatchers.IO) { Wc.posts(m.klass, b) }
                note = null
            } catch (e: Exception) {
                note = "Could not load: " + e.message
            }
        }
    }

    val m = member
    if (m == null) {
        SignIn(
            name = name, onName = { name = it },
            secret = secret, onSecret = { secret = it },
            useCode = useCode, onToggle = { useCode = !useCode },
            busy = busy, note = note,
            onGo = {
                scope.launch {
                    busy = true
                    note = null
                    try {
                        val res = withContext(Dispatchers.IO) { Wc.login(name.trim(), secret, useCode) }
                        if (res == "ok" || res == "moved") {
                            val row = withContext(Dispatchers.IO) { Wc.me(Wc.uid ?: "") }
                            if (row == null) {
                                note = "Signed in but the profile did not load"
                            } else if (row.banned) {
                                note = "This account is banned"
                            } else {
                                member = row
                                load(row, board)
                            }
                        } else {
                            note = when (res) {
                                "wrong_password" -> "Wrong password"
                                "wrong_code" -> "Wrong passcode"
                                "no_member" -> "No account called " + name.trim()
                                "banned" -> "This account is banned"
                                else -> "Could not sign in: $res"
                            }
                        }
                    } catch (e: Exception) {
                        note = "Could not reach the board: " + e.message
                    }
                    busy = false
                }
            }
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(38.dp).background(Grad, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("W", color = Color(0xFF08101F), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("WestConnect", color = Txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(m.name + " \u00b7 " + m.klass, color = Dim, fontSize = 11.5.sp)
            }
            Box(
                modifier = Modifier
                    .background(Color(0x0FFFFFFF), RoundedCornerShape(14.dp))
                    .border(1.dp, Line, RoundedCornerShape(14.dp))
                    .clickable { showComposer = true }
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text("Post", color = Txt, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BOARDS.forEach { (id, label) ->
                val on = id == board
                Box(
                    modifier = Modifier
                        .background(
                            if (on) Accent.copy(alpha = 0.20f) else Color(0x0DFFFFFF),
                            RoundedCornerShape(999.dp)
                        )
                        .border(
                            1.dp,
                            if (on) Accent.copy(alpha = 0.55f) else Line,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { board = id; load(m, id) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(label, color = if (on) Color(0xFFDCE4FF) else Dim,
                        fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Line))

        note?.let {
            Text(it, color = Color(0xFFFF5D6C), fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(posts) { p -> PostCard(p) }
            if (posts.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text("Nothing on this board yet.", color = Dim, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    if (showComposer) {
        Composer(
            klass = m.klass, draft = draft,
            onDraft = { draft = it.take(500) },
            onClose = { showComposer = false },
            onSend = {
                val text = draft.trim()
                if (text.isNotEmpty()) {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { Wc.post(m, board, text) }
                            draft = ""
                            showComposer = false
                            load(m, board)
                        } catch (e: Exception) {
                            showComposer = false
                            note = "Could not post: " + e.message
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun Composer(
    klass: String, draft: String,
    onDraft: (String) -> Unit, onClose: () -> Unit, onSend: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0x99000000))) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0xFF0D111A), RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, Line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .padding(18.dp)
        ) {
            Text("Post to " + klass, color = Txt, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = onDraft,
                placeholder = { Text("Homework, a match, something lost\u2026", color = Dim) },
                modifier = Modifier.fillMaxWidth().height(120.dp),
                shape = RoundedCornerShape(14.dp),
                colors = outlinedColors()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onSend,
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
fun PostCard(p: Post) {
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
        p.due?.let { bits.add("due " + it) }
        if (bits.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            Text(bits.joinToString(" \u00b7 "), color = Dim, fontSize = 11.5.sp)
        }
    }
}

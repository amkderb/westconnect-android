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
val Card = Color(0xFF10152280)
val CardSolid = Color(0xFF101522)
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
    "general" to "General",
    "due" to "Due"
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
    return Brush.linearGradient(palettes[(name.hashCode().let { if (it < 0) -it else it }) % palettes.size])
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
    var openComments by remember { mutableStateOf<Post?>(null) }
    var comments by remember { mutableStateOf<List<Comment>>(emptyList()) }
    var commentDraft by remember { mutableStateOf("") }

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

    fun refresh() {
        val who = member ?: return
        load(who, board)
    }

    fun act(block: () -> Unit) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
                refresh()
            } catch (e: Exception) {
                note = "Something failed: " + e.message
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
        Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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

            Box(modifier = Modifier.fillMaxWidth().height(1.dp).padding(top = 12.dp)
                .background(Line))

            note?.let {
                Text(it, color = Color(0xFFFF5D6C), fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
        ) {
            items(posts) { p ->
                PostCard(
                    p = p, me = m,
                    onReact = { emoji -> act { Wc.setReaction(p.id, emoji, p.myReaction == emoji) } },
                    onDone = { act { Wc.setDone(p.id, m.name, p.myDone) } },
                    onComments = {
                        openComments = p
                        comments = emptyList()
                        scope.launch {
                            try {
                                comments = withContext(Dispatchers.IO) { Wc.comments(p.id) }
                            } catch (e: Exception) {
                                note = "Could not load comments: " + e.message
                            }
                        }
                    },
                    onDelete = { act { Wc.deletePost(p.id) } }
                )
            }
            if (posts.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Nothing on this board yet.", color = Dim, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    val cm = openComments
    if (cm != null) {
        CommentsSheet(
            post = cm, comments = comments, draft = commentDraft,
            onDraft = { commentDraft = it.take(300) },
            onClose = { openComments = null },
            onSend = {
                val text = commentDraft.trim()
                if (text.isNotEmpty()) {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { Wc.addComment(cm.id, m.name, text) }
                            commentDraft = ""
                            comments = withContext(Dispatchers.IO) { Wc.comments(cm.id) }
                        } catch (e: Exception) {
                            note = "Could not comment: " + e.message
                        }
                    }
                }
            }
        )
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
                            withContext(Dispatchers.IO) { Wc.post(m, if (board == "due") "general" else board, text) }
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

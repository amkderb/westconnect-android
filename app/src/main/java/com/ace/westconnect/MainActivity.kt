package com.ace.westconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Bg = Color(0xFF080A10)
val Card = Color(0xFF121724)
val Accent = Color(0xFF6F8CFF)
val Txt = Color(0xFFEEF1F7)
val Dim = Color(0xFF8B93A7)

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
                    primary = Accent, background = Bg, surface = Card, onSurface = Txt
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) { App() }
            }
        }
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

    var writing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    fun load(m: Member, b: String) {
        scope.launch {
            try {
                posts = withContext(Dispatchers.IO) { Wc.posts(m.klass, b) }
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

    Column(modifier = Modifier.fillMaxSize().padding(top = 18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("WestConnect", color = Txt, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(m.name + " · " + m.klass, color = Dim, fontSize = 12.sp)
            }
            Button(
                onClick = { writing = true },
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) { Text("Post", color = Bg) }
        }

        Spacer(Modifier.height(10.dp))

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
                            if (on) Accent.copy(alpha = 0.22f) else Color(0xFF121724),
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { board = id; load(m, id) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(label, color = if (on) Txt else Dim, fontSize = 13.sp)
                }
            }
        }

        note?.let {
            Text(it, color = Color(0xFFFF5D6C), fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }

        LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            items(posts) { p -> PostCard(p) }
            if (posts.isEmpty()) {
                item {
                    Text("Nothing on this board yet.", color = Dim,
                        modifier = Modifier.padding(16.dp))
                }
            }
        }
    }

    if (writing) {
        AlertDialog(
            onDismissRequest = { writing = false },
            title = { Text("Post to " + m.klass) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(500) },
                    placeholder = { Text("Homework, a match, something lost…") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val text = draft.trim()
                    if (text.isEmpty()) return@TextButton
                    writing = false
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                Wc.post(m, board, text)
                            }
                            draft = ""
                            load(m, board)
                        } catch (e: Exception) {
                            note = "Could not post: " + e.message
                        }
                    }
                }) { Text("Post") }
            },
            dismissButton = {
                TextButton(onClick = { writing = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun SignIn(
    name: String, onName: (String) -> Unit,
    secret: String, onSecret: (String) -> Unit,
    useCode: Boolean, onToggle: () -> Unit,
    busy: Boolean, note: String?, onGo: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("WestConnect", color = Txt, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            if (useCode) "Your name and passcode" else "Your name and password",
            color = Dim, fontSize = 14.sp
        )
        Spacer(Modifier.height(18.dp))

        OutlinedTextField(
            value = name, onValueChange = onName,
            label = { Text("Name") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = secret, onValueChange = onSecret,
            label = { Text(if (useCode) "Passcode" else "Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (useCode) KeyboardType.Number else KeyboardType.Password
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (note != null) {
            Spacer(Modifier.height(10.dp))
            Text(note, color = Color(0xFFFF5D6C), fontSize = 13.sp)
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onGo,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Accent)
        ) {
            if (busy) CircularProgressIndicator(color = Bg, strokeWidth = 2.dp)
            else Text("Sign in", color = Bg)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onToggle, enabled = !busy) {
            Text(if (useCode) "Use password instead" else "Use passcode instead", color = Accent)
        }
    }
}

@Composable
fun PostCard(p: Post) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(Card, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.author, color = Txt, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Text(p.board, color = Dim, fontSize = 11.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(p.body, color = Txt, fontSize = 15.sp, lineHeight = 21.sp)
        val bits = ArrayList<String>()
        p.tag?.let { bits.add(it) }
        p.due?.let { bits.add("due " + it) }
        if (bits.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(bits.joinToString(" · "), color = Dim, fontSize = 12.sp)
        }
    }
}

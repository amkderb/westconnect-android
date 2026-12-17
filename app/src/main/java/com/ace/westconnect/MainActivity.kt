package com.ace.westconnect

import android.content.Context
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class WcPalette(
    val dark: Boolean,
    val bg: Color,
    val cardSolid: Color,
    val line: Color,
    val txt: Color,
    val dim: Color,
    val accent: Color,
    val accent2: Color,
    val bold: Boolean = false,
    val bigButtons: Boolean = false,
    val highContrast: Boolean = false
) {
    val grad: Brush get() = Brush.linearGradient(listOf(accent, accent2))
    val pageBg: Brush get() = Brush.verticalGradient(
        listOf(if (dark) Color(0xFF0E1426) else bg, bg, bg)
    )
    val sheet: Color get() = if (dark) Color(0xFF0D111A) else Color(0xFFFFFFFF)
    val chipBg: Color get() = if (dark) Color(0x0DFFFFFF) else Color(0x0D0E1426)
    val strongBg: Color get() = if (dark) Color(0x0FFFFFFF) else Color(0x0D0E1426)
    val fieldBg: Color get() = if (dark) Color(0x0DFFFFFF) else Color(0xFFEAEEF7)
    val accentText: Color get() = if (dark) Color(0xFFDCE4FF) else shade(accent, 0.38f)
    val danger: Color get() = if (dark) Color(0xFFFF5D6C) else Color(0xFFD63348)
    val dangerText: Color get() = if (dark) Color(0xFFFF8A96) else Color(0xFFC62A3D)
    val onAccent: Color get() = Color(0xFF08101F)
}

fun shade(c: Color, factor: Float): Color = Color(
    red = c.red * (1f - factor),
    green = c.green * (1f - factor),
    blue = c.blue * (1f - factor),
    alpha = c.alpha
)

val ACCENTS = listOf(
    "blue" to Color(0xFF6F8CFF),
    "purple" to Color(0xFFB06FFF),
    "green" to Color(0xFF2FBF71),
    "orange" to Color(0xFFFF8A3D),
    "rose" to Color(0xFFFF5C8A)
)

fun accentPair(key: String): Pair<Color, Color> = when (key) {
    "purple" -> Color(0xFFB06FFF) to Color(0xFF6F8CFF)
    "green" -> Color(0xFF2FBF71) to Color(0xFF39C7D6)
    "orange" -> Color(0xFFFF8A3D) to Color(0xFFFFB02E)
    "rose" -> Color(0xFFFF5C8A) to Color(0xFFB06FFF)
    else -> Color(0xFF6F8CFF) to Color(0xFFB06FFF)
}

fun paletteFor(theme: String, accentKey: String, highContrast: Boolean = false): WcPalette {
    val pair = accentPair(accentKey)
    return if (theme == "light") {
        WcPalette(
            dark = false,
            bg = Color(0xFFF4F6FB),
            cardSolid = Color(0xFFFFFFFF),
            line = if (highContrast) Color(0x66000000) else Color(0x1A000000),
            txt = if (highContrast) Color(0xFF000000) else Color(0xFF0E1426),
            dim = if (highContrast) Color(0xFF2B3245) else Color(0xFF5A6377),
            accent = pair.first,
            accent2 = pair.second,
            highContrast = highContrast
        )
    } else {
        WcPalette(
            dark = true,
            bg = Color(0xFF080A10),
            cardSolid = Color(0xFF101522),
            line = if (highContrast) Color(0x66FFFFFF) else Color(0x17FFFFFF),
            txt = if (highContrast) Color(0xFFFFFFFF) else Color(0xFFEEF1F7),
            dim = if (highContrast) Color(0xFFC9D1E3) else Color(0xFF8B93A7),
            accent = pair.first,
            accent2 = pair.second,
            highContrast = highContrast
        )
    }
}

fun textScaleFor(size: String): Float = when (size) {
    "small" -> 0.88f
    "large" -> 1.18f
    else -> 1f
}

val BOARDS = listOf(
    "announcements" to "Announcements",
    "homework" to "Homework",
    "matches" to "Matches",
    "lostfound" to "Lost & found",
    "general" to "General",
    "due" to "Due"
)

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableStateOf(0)
    private var firstResume = true

    override fun onResume() {
        super.onResume()
        if (firstResume) firstResume = false else resumeTick++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val ctx = LocalContext.current
            val prefs = remember { ctx.getSharedPreferences("westconnect_prefs", Context.MODE_PRIVATE) }
            var theme by remember { mutableStateOf(prefs.getString("theme", "dark") ?: "dark") }
            var accent by remember { mutableStateOf(prefs.getString("accent", "blue") ?: "blue") }
            var textSize by remember { mutableStateOf(prefs.getString("text_size", "normal") ?: "normal") }
            var bold by remember { mutableStateOf(prefs.getBoolean("bold_text", false)) }
            var bigButtons by remember { mutableStateOf(prefs.getBoolean("big_buttons", false)) }
            var highContrast by remember { mutableStateOf(prefs.getBoolean("high_contrast", false)) }
            var refreshOnResume by remember { mutableStateOf(prefs.getBoolean("refresh_on_resume", true)) }
            val pal = remember(theme, accent, highContrast, bold, bigButtons) {
                paletteFor(theme, accent, highContrast)
                    .copy(bold = bold, bigButtons = bigButtons, highContrast = highContrast)
            }
            val scale = remember(textSize) { textScaleFor(textSize) }
            val scheme = if (pal.dark) {
                darkColorScheme(
                    primary = pal.accent, background = pal.bg, surface = pal.cardSolid, onSurface = pal.txt
                )
            } else {
                lightColorScheme(
                    primary = pal.accent, background = pal.bg, surface = pal.cardSolid, onSurface = pal.txt
                )
            }
            MaterialTheme(colorScheme = scheme) {
                Box(modifier = Modifier.fillMaxSize().background(pal.pageBg)) {
                    App(
                        pal = pal, scale = scale,
                        theme = theme, accent = accent, textSize = textSize,
                        bold = bold, bigButtons = bigButtons, highContrast = highContrast,
                        refreshOnResume = refreshOnResume, resumeTick = resumeTick,
                        onTheme = { theme = it; prefs.edit().putString("theme", it).apply() },
                        onAccent = { accent = it; prefs.edit().putString("accent", it).apply() },
                        onTextSize = { textSize = it; prefs.edit().putString("text_size", it).apply() },
                        onBold = { bold = it; prefs.edit().putBoolean("bold_text", it).apply() },
                        onBigButtons = { bigButtons = it; prefs.edit().putBoolean("big_buttons", it).apply() },
                        onHighContrast = { highContrast = it; prefs.edit().putBoolean("high_contrast", it).apply() },
                        onRefreshOnResume = {
                            refreshOnResume = it; prefs.edit().putBoolean("refresh_on_resume", it).apply()
                        }
                    )
                }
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
fun App(
    pal: WcPalette, scale: Float,
    theme: String, accent: String, textSize: String,
    bold: Boolean, bigButtons: Boolean, highContrast: Boolean,
    refreshOnResume: Boolean, resumeTick: Int,
    onTheme: (String) -> Unit, onAccent: (String) -> Unit, onTextSize: (String) -> Unit,
    onBold: (Boolean) -> Unit, onBigButtons: (Boolean) -> Unit,
    onHighContrast: (Boolean) -> Unit, onRefreshOnResume: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()

    var member by remember { mutableStateOf<Member?>(null) }
    var roles by remember { mutableStateOf<List<Role>>(emptyList()) }
    var posts by remember { mutableStateOf<List<Post>>(emptyList()) }
    var board by remember { mutableStateOf("announcements") }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    var name by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var useCode by remember { mutableStateOf(false) }
    var showComposer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAdmin by remember { mutableStateOf(false) }
    var openComments by remember { mutableStateOf<Post?>(null) }
    var comments by remember { mutableStateOf<List<Comment>>(emptyList()) }
    var commentDraft by remember { mutableStateOf("") }
    var composerBusy by remember { mutableStateOf(false) }
    var composerError by remember { mutableStateOf<String?>(null) }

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

    LaunchedEffect(resumeTick) {
        if (resumeTick > 0 && refreshOnResume) {
            val who = member
            if (who != null) load(who, board)
        }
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
            pal = pal,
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
                                roles = withContext(Dispatchers.IO) { Wc.loadRoles() }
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
                    modifier = Modifier.size(38.dp).background(pal.grad, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("W", color = pal.onAccent, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("WestConnect", color = pal.txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(m.name + " \u00b7 " + m.klass, color = pal.dim, fontSize = 11.5.sp)
                }
                Box(
                    modifier = Modifier
                        .background(pal.strongBg, RoundedCornerShape(14.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                        .clickable { composerError = null; showComposer = true }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text("Post", color = pal.txt, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                if (canManage(m, roles)) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .background(pal.accent.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                            .border(1.dp, pal.accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .clickable { showAdmin = true }
                            .padding(horizontal = 11.dp, vertical = 9.dp)
                    ) {
                        Text("Admin", color = pal.accentText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(pal.strongBg, RoundedCornerShape(12.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                        .clickable { showSettings = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text("\u2699", color = pal.txt, fontSize = 16.sp)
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
                                if (on) pal.accent.copy(alpha = 0.20f) else pal.chipBg,
                                RoundedCornerShape(999.dp)
                            )
                            .border(
                                1.dp,
                                if (on) pal.accent.copy(alpha = 0.55f) else pal.line,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { board = id; load(m, id) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(label, color = if (on) pal.accentText else pal.dim,
                            fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().height(1.dp).padding(top = 12.dp)
                .background(pal.line))

            note?.let {
                Text(it, color = pal.danger, fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
        ) {
            items(posts) { p ->
                PostCard(
                    pal = pal, scale = scale,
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
                    onDelete = { act { Wc.deletePost(p.id) } },
                    onVote = { choice -> act { Wc.vote(p.id, choice, p.myVote == choice) } }
                )
            }
            if (posts.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Nothing on this board yet.", color = pal.dim, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    val cm = openComments
    if (cm != null) {
        CommentsSheet(
            pal = pal, scale = scale,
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
            pal = pal,
            klass = m.klass,
            busy = composerBusy,
            error = composerError,
            onClose = {
                if (!composerBusy) {
                    showComposer = false
                    composerError = null
                }
            },
            onSend = { text, tag, dueDate, dueTime, poll, attachment ->
                if (text.isNotEmpty() && !composerBusy) {
                    val target = if (board == "due") "general" else board
                    composerBusy = true
                    composerError = null
                    scope.launch {
                        try {
                            val uploaded: String?
                            val uploadedName: String?
                            if (attachment != null) {
                                uploaded = withContext(Dispatchers.IO) {
                                    Wc.uploadAttachment(attachment.bytes, attachment.name, attachment.mime, m.klass)
                                }
                                uploadedName = attachment.name
                            } else {
                                uploaded = null
                                uploadedName = null
                            }
                            withContext(Dispatchers.IO) {
                                Wc.post(m, target, text, tag, dueDate, dueTime, poll, uploaded, uploadedName)
                            }
                            showComposer = false
                            refresh()
                        } catch (e: Exception) {
                            composerError = "Could not post: " + e.message
                        }
                        composerBusy = false
                    }
                }
            }
        )
    }

    if (showSettings) {
        SettingsSheet(
            pal = pal,
            member = m,
            theme = theme, accent = accent, textSize = textSize,
            onTheme = onTheme, onAccent = onAccent, onTextSize = onTextSize,
            bold = bold, onBold = onBold,
            bigButtons = bigButtons, onBigButtons = onBigButtons,
            highContrast = highContrast, onHighContrast = onHighContrast,
            refreshOnResume = refreshOnResume, onRefreshOnResume = onRefreshOnResume,
            onClose = { showSettings = false },
            onSignOut = {
                showSettings = false
                showAdmin = false
                openComments = null
                showComposer = false
                composerBusy = false
                composerError = null
                posts = emptyList()
                board = "announcements"
                secret = ""
                note = null
                roles = emptyList()
                member = null
            }
        )
    }

    if (showAdmin) {
        AdminScreen(
            pal = pal, scale = scale,
            me = m, roles = roles,
            onRoles = { fresh ->
                roles = fresh
                if (!canManage(m, fresh)) showAdmin = false
            },
            onSelfUpdate = { updated ->
                val prev = member
                member = updated
                if (prev != null && updated.klass != prev.klass) load(updated, board)
                if (!canManage(updated, roles)) showAdmin = false
            },
            onBoardRefresh = { refresh() },
            onClose = { showAdmin = false }
        )
    }
}

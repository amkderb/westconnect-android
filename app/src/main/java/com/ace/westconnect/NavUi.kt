package com.ace.westconnect

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WcTopBar(
    pal: WcPalette,
    scale: Float,
    name: String,
    klass: String,
    unread: Int,
    onBell: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(34.dp).background(pal.grad, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("W", color = pal.onAccent, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("WestConnect", color = pal.txt, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(name + " \u00b7 " + klass, color = pal.dim, fontSize = 11.5.sp)
        }
        Box(
            modifier = Modifier
                .background(pal.strongBg, RoundedCornerShape(14.dp))
                .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                .clickable { onBell() }
                .padding(horizontal = 11.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("\uD83D\uDD14", color = pal.txt, fontSize = 14.sp)
                if (unread > 0) {
                    Spacer(Modifier.width(5.dp))
                    Box(
                        modifier = Modifier
                            .background(pal.accent, RoundedCornerShape(999.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            if (unread > 99) "99+" else unread.toString(),
                            color = pal.onAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WcBottomNav(
    pal: WcPalette,
    scale: Float,
    tab: String,
    boardDot: Boolean,
    chatDot: Boolean,
    onTab: (String) -> Unit
) {
    val items = listOf(
        Triple("board", "Board", "\u25A6"),
        Triple("chats", "Chats", "\uD83D\uDCAC"),
        Triple("study", "Study", "\uD83D\uDCDA"),
        Triple("calendar", "Calendar", "\uD83D\uDCC5"),
        Triple("more", "More", "\u2630")
    )
    Column(modifier = Modifier.fillMaxWidth().background(pal.sheet)) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(pal.line))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (id, label, glyph) ->
                val on = tab == id
                val dot = (id == "board" && boardDot) || (id == "chats" && chatDot)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .background(if (on) pal.accent.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(14.dp))
                        .clickable { onTab(id) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(glyph, fontSize = 15.sp, color = if (on) pal.accentText else pal.dim)
                        if (dot) {
                            Spacer(Modifier.width(3.dp))
                            Box(modifier = Modifier.size(7.dp).background(pal.accent, CircleShape))
                        }
                    }
                    Text(
                        label,
                        color = if (on) pal.accentText else pal.dim,
                        fontSize = (10.5f * scale).sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun BoxScope.BoardFab(pal: WcPalette, label: String, onClick: () -> Unit) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        containerColor = pal.accent,
        contentColor = pal.onAccent,
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp)
    ) {
        Text("+ " + label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

class MoreActions(
    val onSaved: () -> Unit,
    val onSearch: () -> Unit,
    val onMembers: () -> Unit,
    val onSettings: () -> Unit,
    val onAdmin: () -> Unit,
    val onShare: () -> Unit,
    val onMarkAllRead: () -> Unit
)

@Composable
fun MoreRow(
    pal: WcPalette,
    scale: Float,
    glyph: String,
    title: String,
    subtitle: String? = null,
    trailing: String? = null,
    accent: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val base = Modifier
        .fillMaxWidth()
        .background(if (accent) pal.accent.copy(alpha = 0.14f) else pal.strongBg, RoundedCornerShape(14.dp))
        .border(1.dp, if (accent) pal.accent.copy(alpha = 0.45f) else pal.line, RoundedCornerShape(14.dp))
    val clickAction = onClick
    val clickableMod = if (clickAction != null) base.clickable { clickAction() } else base
    Row(
        modifier = clickableMod.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(glyph, fontSize = 16.sp, color = if (accent) pal.accentText else pal.txt)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = if (accent) pal.accentText else pal.txt,
                fontSize = (13.5f * scale).sp,
                fontWeight = FontWeight.SemiBold
            )
            if (subtitle != null) {
                Text(subtitle, color = pal.dim, fontSize = (11f * scale).sp)
            }
        }
        val tr = trailing
        if (tr != null) {
            Text(tr, color = pal.txt, fontSize = (12.5f * scale).sp, fontWeight = FontWeight.SemiBold)
        } else if (clickAction != null) {
            Text("\u203A", color = pal.dim, fontSize = 18.sp)
        }
    }
}

@Composable
fun MoreScreen(
    pal: WcPalette,
    scale: Float,
    name: String,
    klass: String,
    savedCount: Int,
    points: Int,
    streak: Int,
    canAdmin: Boolean,
    actions: MoreActions
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Text("More", color = pal.txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(name + " \u00b7 " + klass, color = pal.dim, fontSize = 11.5.sp)
        Spacer(Modifier.height(14.dp))
        MoreRow(
            pal = pal, scale = scale, glyph = "\u2605",
            title = "Saved posts", subtitle = "Posts you tapped Save on",
            trailing = savedCount.toString(), onClick = actions.onSaved
        )
        Spacer(Modifier.height(8.dp))
        MoreRow(
            pal = pal, scale = scale, glyph = "\uD83D\uDD0D",
            title = "Search", subtitle = "Find a post on the board",
            onClick = actions.onSearch
        )
        Spacer(Modifier.height(8.dp))
        MoreRow(
            pal = pal, scale = scale, glyph = "\uD83D\uDC65",
            title = "Members", subtitle = "People in " + klass,
            onClick = actions.onMembers
        )
        Spacer(Modifier.height(8.dp))
        MoreRow(
            pal = pal, scale = scale, glyph = "\uD83C\uDFC5",
            title = "Class points this week", subtitle = "From your I did it ticks, resets Mondays",
            trailing = points.toString()
        )
        Spacer(Modifier.height(8.dp))
        MoreRow(
            pal = pal, scale = scale, glyph = "\uD83D\uDD25",
            title = "I did it streak", subtitle = "Days in a row you ticked homework",
            trailing = if (streak == 1) "1 day" else streak.toString() + " days"
        )
        Spacer(Modifier.height(8.dp))
        MoreRow(
            pal = pal, scale = scale, glyph = "\u2699",
            title = "Settings", subtitle = "Profile, look, alerts, data and account",
            onClick = actions.onSettings
        )
        if (canAdmin) {
            Spacer(Modifier.height(8.dp))
            MoreRow(
                pal = pal, scale = scale, glyph = "\uD83D\uDEE1",
                title = "Admin", subtitle = "People, Reports, Roles and Subjects",
                accent = true, onClick = actions.onAdmin
            )
        }
        Spacer(Modifier.height(8.dp))
        MoreRow(
            pal = pal, scale = scale, glyph = "\uD83D\uDCE4",
            title = "Share the app", subtitle = "Send the install link to someone",
            onClick = actions.onShare
        )
        Spacer(Modifier.height(8.dp))
        MoreRow(
            pal = pal, scale = scale, glyph = "\u2713",
            title = "Mark all read", subtitle = "Clear the new dots on every board",
            onClick = actions.onMarkAllRead
        )
        Spacer(Modifier.height(24.dp))
    }
}

class MembersUiState {
    var members by mutableStateOf<List<Member>>(emptyList())
    var loading by mutableStateOf(true)
    var note by mutableStateOf<String?>(null)
}

@Composable
fun MembersScreen(
    pal: WcPalette,
    scale: Float,
    klass: String,
    myName: String,
    onOpen: (String) -> Unit,
    onClose: () -> Unit
) {
    val st = remember { MembersUiState() }
    LaunchedEffect(klass) {
        st.loading = true
        st.note = null
        try {
            val all = withContext(Dispatchers.IO) { Wc.adminMembers() }
            st.members = all.filter { it.klass == klass && !it.banned }.sortedBy { it.name.lowercase() }
        } catch (e: Exception) {
            st.note = "Could not load members: " + e.message
        }
        st.loading = false
    }
    BackHandler { onClose() }
    Box(modifier = Modifier.fillMaxSize().background(pal.bg)) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Members", color = pal.txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        klass + " \u00b7 " + st.members.size + " people",
                        color = pal.dim, fontSize = 11.5.sp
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
            val nt = st.note
            if (nt != null) {
                Text(nt, color = pal.danger, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
            }
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                if (st.loading) {
                    Text("Loading\u2026", color = pal.dim, fontSize = 13.sp)
                } else if (st.members.isEmpty()) {
                    Text("No members loaded yet.", color = pal.dim, fontSize = 13.sp)
                } else {
                    st.members.forEach { mem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(pal.strongBg, RoundedCornerShape(14.dp))
                                .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                                .clickable { onOpen(mem.name) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp).background(avatarBrush(mem.name), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(initials(mem.name), color = pal.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (mem.name == myName) mem.name + " (you)" else mem.name,
                                    color = pal.txt, fontSize = (13.5f * scale).sp, fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    if (mem.role == "member" || mem.role.isEmpty()) mem.klass else mem.klass + " \u00b7 " + mem.role,
                                    color = pal.dim, fontSize = (11f * scale).sp
                                )
                            }
                            Text("\u203A", color = pal.dim, fontSize = 18.sp)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

fun shareWestConnect(ctx: Context) {
    try {
        val send = Intent(Intent.ACTION_SEND)
        send.type = "text/plain"
        send.putExtra(Intent.EXTRA_SUBJECT, "WestConnect")
        send.putExtra(
            Intent.EXTRA_TEXT,
            "WestConnect, the class board for homework, matches and announcements. Get the app: https://github.com/amkderb/westconnect-android/releases/latest"
        )
        ctx.startActivity(Intent.createChooser(send, "Share WestConnect"))
    } catch (e: Exception) {
        Toast.makeText(ctx, "Could not open the share sheet", Toast.LENGTH_SHORT).show()
    }
}

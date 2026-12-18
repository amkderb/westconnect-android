package com.ace.westconnect

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PostCard2Actions(
val onReact: (String) -> Unit,
val onDone: () -> Unit,
val onComments: () -> Unit,
val onDelete: () -> Unit,
val onVote: (Int) -> Unit,
val canPin: Boolean = false,
val onPin: () -> Unit = {},
val onSave: () -> Unit = {},
val onEdit: () -> Unit = {},
val onShowReactions: (String) -> Unit = {},
val onShowDone: () -> Unit = {},
val onAuthor: () -> Unit = {},
val onHandIn: () -> Unit = {}
)

@Composable
fun PostCard2(
pal: WcPalette, scale: Float,
p: Post, me: Member,
actions: PostCard2Actions,
isNew: Boolean = false, saved: Boolean = false,
streak: Int = 0, commentCount: Int = 0
) {
val ts = scale
val onReact = actions.onReact
val onDone = actions.onDone
val onComments = actions.onComments
val onDelete = actions.onDelete
val onVote = actions.onVote
val canPin = actions.canPin
val onPin = actions.onPin
val onSave = actions.onSave
val onEdit = actions.onEdit
val onShowReactions = actions.onShowReactions
val onShowDone = actions.onShowDone
val onAuthor = actions.onAuthor
val onHandIn = actions.onHandIn
val ctx = LocalContext.current
var menuOpen by remember { mutableStateOf(false) }
Column(
modifier = Modifier
.fillMaxWidth()
.padding(vertical = 5.dp)
.background(pal.cardSolid, RoundedCornerShape(18.dp))
.border(1.dp, if (p.pinned) Color(0x73FFB02E) else pal.line, RoundedCornerShape(18.dp))
.padding(14.dp)
) {
Row(verticalAlignment = Alignment.CenterVertically) {
Box(
modifier = Modifier.size(28.dp).background(avatarBrush(p.author), CircleShape).clickable { onAuthor() },
contentAlignment = Alignment.Center
) {
Text(initials(p.author), color = pal.onAccent,
fontSize = (11f * ts).sp, fontWeight = FontWeight.Bold)
}
Spacer(Modifier.width(8.dp))
if (p.pinned) {
Text(
"pinned",
color = Color(0xFFFFB02E),
fontSize = (9.5f * ts).sp,
fontWeight = FontWeight.Bold,
modifier = Modifier
.background(Color(0x24FFB02E), RoundedCornerShape(999.dp))
.border(1.dp, Color(0x59FFB02E), RoundedCornerShape(999.dp))
.padding(horizontal = 6.dp, vertical = 2.dp)
)
Spacer(Modifier.width(6.dp))
}
Text(p.author, color = pal.txt, fontSize = (13f * ts).sp,
fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.SemiBold,
modifier = Modifier.weight(1f).clickable { onAuthor() })
if (isNew) {
Box(modifier = Modifier.padding(start = 6.dp, end = 6.dp).size(7.dp).background(pal.accent, CircleShape))
}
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
if (Wc.looksLikeAudio(p.fileUrl, p.fileName)) {
AudioNoteRow(pal = pal, scale = ts, url = p.fileUrl, label = "Voice note")
} else {
AttachmentView(pal = pal, ts = ts, p = p)
}
}
if (p.poll.isNotEmpty()) {
Spacer(Modifier.height(10.dp))
val total = p.votes.values.sum()
val underline = if (pal.underlineLinks) TextDecoration.Underline else null
p.poll.forEachIndexed { i, label ->
val n = p.votes[i] ?: 0
val pct = if (total == 0) 0 else (n * 100) / total
val mine = p.myVote == i
Box(
modifier = Modifier
.fillMaxWidth()
.padding(vertical = 3.dp)
.clip(RoundedCornerShape(12.dp))
.background(if (mine) pal.accent.copy(alpha = 0.18f) else pal.chipBg)
.border(
1.dp,
if (mine) pal.accent.copy(alpha = 0.7f) else pal.line,
RoundedCornerShape(12.dp)
)
.clickable { onVote(i) }
) {
Box(
modifier = Modifier
.fillMaxWidth((pct.coerceIn(0, 100)) / 100f)
.height(40.dp)
.background(pal.accent.copy(alpha = if (mine) 0.30f else 0.14f))
)
Row(
modifier = Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 12.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text(
label,
color = if (mine) pal.accentText else pal.txt,
fontSize = (12.5f * ts).sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis,
textDecoration = underline,
modifier = Modifier.weight(1f)
)
Spacer(Modifier.width(8.dp))
Text(
n.toString() + " (" + pct + "%)",
color = if (mine) pal.accentText else pal.dim,
fontSize = (11.5f * ts).sp,
fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal
)
}
}
}
Spacer(Modifier.height(4.dp))
Text(if (total == 1) "1 vote" else total.toString() + " votes", color = pal.dim, fontSize = (11f * ts).sp)
}
Spacer(Modifier.height(10.dp))
val isAnnouncement = p.board == "announcements"
val thumb = Wc.EMOJIS.firstOrNull() ?: "\uD83D\uDC4D"
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(6.dp),
verticalAlignment = Alignment.CenterVertically
) {
val thumbCount = p.counts[thumb] ?: 0
Chip(
pal = pal,
text = thumb + if (thumbCount > 0) " " + thumbCount else "",
on = p.myReaction == thumb,
onClick = { onReact(thumb) },
scale = ts,
onLongClick = { onShowReactions(thumb) }
)
Chip(
pal = pal,
text = "\uD83D\uDCAC" + (if (commentCount > 0) " " + commentCount else " Comments"),
on = false,
onClick = onComments,
scale = ts
)
val doneText = (if (isAnnouncement) "I'm in" else "I did it") +
(if (p.myDone) " \u2713" else "") +
(if (streak > 0) " \u00b7 " + streak + "d" else "")
Chip(
pal = pal,
text = doneText,
on = p.myDone,
onClick = onDone,
scale = ts,
onLongClick = { onShowDone() }
)
Box {
Chip(
pal = pal,
text = "\u22EF",
on = menuOpen,
onClick = { menuOpen = true },
scale = ts
)
DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
Row(
modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
horizontalArrangement = Arrangement.spacedBy(6.dp),
verticalAlignment = Alignment.CenterVertically
) {
Wc.EMOJIS.forEach { e ->
if (e != thumb) {
val n = p.counts[e] ?: 0
Chip(
pal = pal,
text = e + if (n > 0) " " + n else "",
on = p.myReaction == e,
onClick = { menuOpen = false; onReact(e) },
scale = ts,
onLongClick = { menuOpen = false; onShowReactions(e) }
)
}
}
}
DropdownMenuItem(
text = { Text(if (saved) "Unsave" else "Save", color = pal.txt, fontSize = 13.sp) },
onClick = { menuOpen = false; onSave() }
)
DropdownMenuItem(
text = { Text("Share", color = pal.txt, fontSize = 13.sp) },
onClick = {
menuOpen = false
try {
val boardLabel = BOARDS.firstOrNull { it.first == p.board }?.second ?: p.board
val send = Intent(Intent.ACTION_SEND)
send.type = "text/plain"
send.putExtra(Intent.EXTRA_SUBJECT, "WestConnect: " + p.author)
send.putExtra(
Intent.EXTRA_TEXT,
p.body + "\n\n" + "by " + p.author + " \u00b7 " + boardLabel + " \u00b7 WestConnect"
)
ctx.startActivity(Intent.createChooser(send, "Share post"))
} catch (e: Exception) {
Toast.makeText(ctx, "Could not open the share sheet", Toast.LENGTH_SHORT).show()
}
}
)
if (p.uid == me.uid) {
DropdownMenuItem(
text = { Text("Edit", color = pal.txt, fontSize = 13.sp) },
onClick = { menuOpen = false; onEdit() }
)
}
if (canPin) {
DropdownMenuItem(
text = { Text(if (p.pinned) "Unpin" else "Pin", color = pal.accentText, fontSize = 13.sp) },
onClick = { menuOpen = false; onPin() }
)
}
if (p.uid == me.uid) {
DropdownMenuItem(
text = { Text("Delete", color = pal.dangerText, fontSize = 13.sp) },
onClick = { menuOpen = false; onDelete() }
)
}
if (p.due != null && p.myDone) {
DropdownMenuItem(
text = { Text("Hand in photo", color = pal.txt, fontSize = 13.sp) },
onClick = { menuOpen = false; onHandIn() }
)
}
}
}
}
if (p.doneNames.size >= 2) {
Spacer(Modifier.height(6.dp))
val names = p.doneNames
val label = if (names.size <= 2) names.joinToString(", ") else names.take(2).joinToString(", ") + " +" + (names.size - 2)
Text(
label,
color = pal.dim,
fontSize = (11f * ts).sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis,
modifier = Modifier.fillMaxWidth().clickable { onShowDone() }
)
}
}
}

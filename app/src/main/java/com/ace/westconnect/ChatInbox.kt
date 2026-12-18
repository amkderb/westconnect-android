package com.ace.westconnect

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

@Composable
fun DmInboxTight(
    pal: WcPalette,
    scale: Float,
    me: Member,
    onClose: () -> Unit,
    initialOpen: Subject? = null
) {
    val ctx = LocalContext.current
    val st = remember { DmUiState().also { if (initialOpen != null) it.open = initialOpen } }
    var tick by remember { mutableStateOf(0) }
    var seenTick by remember { mutableStateOf(0) }
    var showArchived by remember { mutableStateOf(false) }
    val open = st.open
    if (open != null) {
        DmThreadScreen(
            pal = pal, scale = scale, subject = open, me = me,
            onBack = {
                st.open = null
                tick = tick + 1
                seenTick = seenTick + 1
            }
        )
        return
    }
    LaunchedEffect(me.klass, tick) {
        while (true) {
            try {
                val list = withContext(Dispatchers.IO) { SubjectsApi.subjects(me.klass) }
                st.subjects = list
                st.note = null
                try {
                    val ids = list.map { it.id }
                    val last = withContext(Dispatchers.IO) { DmApi.lastMessages(ids) }
                    st.previews = last
                    for (s in list) {
                        val lm = last[s.id]
                        if (lm != null) DmNudge.schedule(ctx, s, lm, dmIsHelper(s, me))
                    }
                } catch (e: Exception) {
                    st.previews = emptyMap()
                }
            } catch (e: Exception) {
                st.subjects = emptyList()
                st.previews = emptyMap()
                st.note = DmApi.errorLine(e)
            }
            st.loading = false
            delay(4000)
        }
    }
    BackHandler { onClose() }
    val archivedSet = DmPrefs.archived(ctx)
    val mutedSet = DmPrefs.muted(ctx)
    val answeredSet = DmPrefs.answered(ctx)
    val shown = st.subjects.filter { showArchived == archivedSet.contains(it.id) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (showArchived) "Archived" else "Subjects",
                        color = pal.txt, fontSize = 15.5.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (showArchived) "Hidden chats" else "Tap a subject to message its helper \u00b7 " + me.klass,
                        color = pal.dim, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            if (showArchived) pal.accent.copy(alpha = 0.2f) else pal.chipBg,
                            RoundedCornerShape(10.dp)
                        )
                        .border(
                            1.dp,
                            if (showArchived) pal.accent.copy(alpha = 0.55f) else pal.line,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { showArchived = !showArchived },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Archive,
                        contentDescription = if (showArchived) "Show subjects" else "Archived",
                        tint = if (showArchived) pal.accentText else pal.txt,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(pal.strongBg, RoundedCornerShape(10.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = pal.txt,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            val note = st.note
            if (note != null) {
                Text(
                    note,
                    color = if (note == "Subjects are not set up yet") pal.dim else pal.danger,
                    fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            if (st.loading && st.subjects.isEmpty() && note == null) {
                Text("Loading subjects\u2026", color = pal.dim, fontSize = 12.5.sp)
            }
            if (!st.loading && shown.isEmpty() && note == null) {
                Text(
                    if (showArchived) "No archived chats." else "No subjects for " + me.klass + " yet.",
                    color = pal.dim, fontSize = 12.5.sp
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                items(shown, key = { it.id }) { s ->
                    val rawLast = st.previews[s.id]
                    val cleared = DmPrefs.clearedTime(ctx, s.id)
                    val last = if (rawLast != null && cleared.isNotEmpty() && rawLast.created <= cleared) null else rawLast
                    val unread = seenTick >= 0 && SubjectSeen.unread(ctx, s.id, last)
                    val answered = answeredSet.contains(s.id) || (last?.answered == true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .background(pal.cardSolid, RoundedCornerShape(14.dp))
                            .border(1.dp, pal.line, RoundedCornerShape(14.dp))
                            .clickable { st.open = s }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    s.name, color = pal.txt, fontSize = (14f * scale).sp,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (unread) {
                                    Spacer(Modifier.width(5.dp))
                                    Box(modifier = Modifier.size(7.dp).background(pal.accent, CircleShape))
                                }
                                if (answered) {
                                    Spacer(Modifier.width(5.dp))
                                    Text("\u2713", color = pal.accentText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    dmWithLabel(s) + (if (mutedSet.contains(s.id)) " \u00b7 muted" else ""),
                                    color = pal.dim, fontSize = (10.5f * scale).sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(1.dp))
                            Text(
                                dmPreview(last),
                                color = if (last == null) pal.dim else pal.txt,
                                fontSize = (11.5f * scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text("\u203A", color = pal.dim, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

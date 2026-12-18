package com.ace.westconnect

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale

@Composable
fun VoiceNoteButton(pal: WcPalette, scale: Float = 1f, onRecorded: (PickedFile) -> Unit) {
    val ctx = LocalContext.current
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableStateOf(0) }
    var noteErr by remember { mutableStateOf<String?>(null) }
    var wantStart by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var filePath by remember { mutableStateOf("") }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) wantStart = true else noteErr = "Microphone permission is needed"
    }
    fun stopIt() {
        val r = recorder
        recorder = null
        recording = false
        try {
            r?.stop()
        } catch (e: Exception) {
        }
        try {
            r?.release()
        } catch (e: Exception) {
        }
        try {
            val f = File(filePath)
            if (f.exists()) {
                val bytes = f.readBytes()
                if (bytes.isNotEmpty()) {
                    val name = "voice-" + System.currentTimeMillis() + ".m4a"
                    onRecorded(PickedFile(name, "audio/mp4", bytes))
                }
                f.delete()
            }
        } catch (e: Exception) {
            noteErr = "Could not read the recording"
        }
    }
    LaunchedEffect(wantStart) {
        if (wantStart) {
            wantStart = false
            noteErr = null
            try {
                val f = File(ctx.cacheDir, "voice_rec_" + System.currentTimeMillis() + ".m4a")
                filePath = f.absolutePath
                val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()
                r.setAudioSource(MediaRecorder.AudioSource.MIC)
                r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                r.setAudioEncodingBitRate(64000)
                r.setAudioSamplingRate(44100)
                r.setOutputFile(f.absolutePath)
                r.prepare()
                r.start()
                recorder = r
                seconds = 0
                recording = true
            } catch (e: Exception) {
                try {
                    recorder?.release()
                } catch (ex: Exception) {
                }
                recorder = null
                recording = false
                noteErr = "Could not start recording"
            }
        }
    }
    LaunchedEffect(recording) {
        if (recording) {
            while (recording && seconds < 60) {
                delay(1000)
                if (recording) seconds = seconds + 1
            }
            if (recording) stopIt()
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Chip(
            pal = pal,
            text = if (recording) "\u25A0 " + seconds + "s" else "\u25CF Rec",
            on = recording,
            onClick = {
                if (recording) {
                    stopIt()
                } else {
                    val granted = try {
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    } catch (e: Exception) {
                        false
                    }
                    if (granted) {
                        wantStart = true
                    } else {
                        try {
                            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } catch (e: Exception) {
                            noteErr = "Could not ask for the microphone"
                        }
                    }
                }
            },
            scale = scale
        )
        val err = noteErr
        if (err != null) {
            Text(err, color = pal.danger, fontSize = 10.sp)
        }
    }
}

@Composable
fun CommentAttachment(pal: WcPalette, ts: Float, url: String, name: String?) {
    val ctx = LocalContext.current
    val label = name ?: "file"
    if (Wc.looksLikeAudio(url, name)) {
        Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            AudioNoteRow(pal = pal, scale = ts, url = url, label = "Voice note")
        }
    } else if (Wc.looksLikeImage(url, name)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).clickable { openUrl(ctx, url) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThumbImage(pal = pal, url = url, sizeDp = 54)
            Spacer(Modifier.width(8.dp))
            Text(label, color = pal.accentText, fontSize = (12f * ts).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        Text(
            label + " (tap to open)", color = pal.accentText, fontSize = (12f * ts).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp).clickable { openUrl(ctx, url) }
        )
    }
}

@Composable
fun ThumbImage(pal: WcPalette, url: String, sizeDp: Int = 54) {
    var bmp by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) {
        bmp = withContext(Dispatchers.IO) { Wc.fetchImage(url) }
    }
    val b = bmp
    Box(
        modifier = Modifier.size(sizeDp.dp).clip(RoundedCornerShape(10.dp))
            .background(pal.chipBg).border(1.dp, pal.line, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (b != null) {
            Image(
                bitmap = b.asImageBitmap(), contentDescription = "Hand-in",
                contentScale = ContentScale.Crop, modifier = Modifier.size(sizeDp.dp)
            )
        } else {
            Text("\uD83D\uDCF7", color = pal.dim, fontSize = 16.sp)
        }
    }
}

@Composable
fun DoneSheet(
    pal: WcPalette, scale: Float,
    title: String, names: List<String>, loading: Boolean,
    handins: List<Comment>, onClose: () -> Unit
) {
    val ts = scale
    BackHandler { onClose() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() }
    ) {
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 460.dp)
                .background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title, color = pal.txt, fontSize = (16f * ts).sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.clickable { onClose() }.padding(6.dp)) {
                    Text("Close", color = pal.dim, fontSize = (12.5f * ts).sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (loading) {
                    Text("Loading\u2026", color = pal.dim, fontSize = (12.5f * ts).sp)
                } else if (names.isEmpty()) {
                    Text("Nobody yet.", color = pal.dim, fontSize = (12.5f * ts).sp)
                } else {
                    names.forEach { n ->
                        Text(
                            n, color = pal.txt, fontSize = (13.5f * ts).sp,
                            fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                        )
                    }
                }
                if (handins.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Handed in", color = pal.dim, fontSize = 11.5.sp)
                    Spacer(Modifier.height(4.dp))
                    handins.forEach { c ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val fu = c.fileUrl
                            if (fu != null) ThumbImage(pal = pal, url = fu, sizeDp = 54)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(c.author, color = pal.txt, fontSize = (13f * ts).sp, fontWeight = FontWeight.SemiBold)
                                Text(c.body, color = pal.dim, fontSize = (11.5f * ts).sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun MemberSheet(
    pal: WcPalette, scale: Float,
    name: String, member: Member?, recent: List<Post>, onClose: () -> Unit,
    myKlass: String = "", onMessageAbout: (Subject) -> Unit = {}
) {
    val ts = scale
    var helperSubjects by remember { mutableStateOf<List<Subject>>(emptyList()) }
    val klas = (member?.klass ?: "").ifEmpty { myKlass }
    LaunchedEffect(name, member?.uid, klas) {
        if (klas.isNotEmpty()) {
            try {
                val all = withContext(Dispatchers.IO) { SubjectsApi.subjects(klas) }
                val uid = member?.uid ?: ""
                helperSubjects = all.filter { s ->
                    if (uid.isNotEmpty() && s.helperUid.isNotEmpty()) s.helperUid == uid
                    else s.helperName.trim().isNotEmpty() &&
                        s.helperName.trim().equals(name.trim(), ignoreCase = true)
                }
            } catch (e: Exception) {
                helperSubjects = emptyList()
            }
        } else {
            helperSubjects = emptyList()
        }
    }
    BackHandler { onClose() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() }
    ) {
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 480.dp)
                .background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(40.dp).background(avatarBrush(name), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(initials(name), color = pal.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, color = pal.txt, fontSize = (16f * ts).sp, fontWeight = FontWeight.Bold)
                    val klass = member?.klass ?: ""
                    val role = member?.role ?: ""
                    Text(
                        (if (klass.isNotEmpty()) klass else "class unknown") +
                            (if (role.isNotEmpty()) " \u00b7 " + roleName(role) else ""),
                        color = pal.dim, fontSize = (11.5f * ts).sp
                    )
                }
                Box(modifier = Modifier.clickable { onClose() }.padding(6.dp)) {
                    Text("Close", color = pal.dim, fontSize = (12.5f * ts).sp)
                }
            }
            if (helperSubjects.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Message about", color = pal.dim, fontSize = 11.5.sp)
                Spacer(Modifier.height(4.dp))
                helperSubjects.forEach { s ->
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            .background(pal.accent.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                            .border(1.dp, pal.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .clickable { onMessageAbout(s) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            "Message about " + s.name,
                            color = pal.accentText,
                            fontSize = (13f * ts).sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Recent posts", color = pal.dim, fontSize = 11.5.sp)
            Spacer(Modifier.height(4.dp))
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (recent.isEmpty()) {
                    Text("No posts on this board.", color = pal.dim, fontSize = (12.5f * ts).sp)
                }
                recent.forEach { p ->
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .background(pal.cardSolid, RoundedCornerShape(12.dp))
                            .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            p.body, color = pal.txt, fontSize = (12.5f * ts).sp,
                            maxLines = 3, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        val boardLabel = BOARDS.firstOrNull { it.first == p.board }?.second ?: p.board
                        Text(boardLabel + " \u00b7 " + whenText(p.created), color = pal.dim, fontSize = 10.5.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun CommentsSheet2(
    pal: WcPalette, scale: Float,
    post: Post, comments: List<Comment>, draft: String,
    onDraft: (String) -> Unit, onClose: () -> Unit, onSend: () -> Unit,
    onVoice: (PickedFile) -> Unit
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
                .height(480.dp)
                .background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Comments", color = pal.txt, fontSize = (16f * ts).sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.clickable { onClose() }.padding(6.dp)) {
                    Text("Close", color = pal.dim, fontSize = (12.5f * ts).sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(post.author + ": " + post.body, color = pal.dim, fontSize = (11.5f * ts).sp, maxLines = 2)
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(comments) { c ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(
                            c.author, color = pal.txt, fontSize = (12f * ts).sp,
                            fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.SemiBold
                        )
                        Text(
                            c.body, color = pal.txt, fontSize = (13.5f * ts).sp,
                            fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.Normal
                        )
                        val fu = c.fileUrl
                        if (fu != null) {
                            CommentAttachment(pal = pal, ts = ts, url = fu, name = c.fileName)
                        }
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
                Spacer(Modifier.width(4.dp))
                VoiceNoteButton(pal = pal, scale = 1f) { vf -> onVoice(vf) }
                Spacer(Modifier.width(4.dp))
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

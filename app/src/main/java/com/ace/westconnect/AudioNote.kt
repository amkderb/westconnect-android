package com.ace.westconnect

import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun audioTime(ms: Int): String {
    val total = if (ms < 0) 0 else ms / 1000
    val m = total / 60
    val s = total % 60
    return m.toString() + ":" + padded(s)
}

object AudioBus {
    var key by mutableStateOf<String?>(null)
    var playing by mutableStateOf(false)
    var posMs by mutableStateOf(0)
    var durMs by mutableStateOf(0)
    var failed by mutableStateOf(false)
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val mp = player ?: return
            try {
                if (mp.isPlaying) {
                    posMs = mp.currentPosition
                    durMs = mp.duration.coerceAtLeast(0)
                }
            } catch (e: Exception) {
            }
            handler.postDelayed(this, 250)
        }
    }

    fun toggle(url: String) {
        if (key == url) {
            if (playing) pause() else resume()
            return
        }
        stopAndRelease()
        try {
            val full = Wc.publicUrl(url)
            val mp = MediaPlayer()
            mp.setDataSource(full)
            mp.setOnPreparedListener { p ->
                try {
                    durMs = p.duration.coerceAtLeast(0)
                    p.start()
                    playing = true
                    failed = false
                    posMs = 0
                    handler.removeCallbacks(tick)
                    handler.post(tick)
                } catch (e: Exception) {
                    fail()
                }
            }
            mp.setOnCompletionListener { p ->
                handler.removeCallbacks(tick)
                try {
                    p.seekTo(0)
                } catch (e: Exception) {
                }
                playing = false
                posMs = 0
            }
            mp.setOnErrorListener { _, _, _ ->
                fail()
                true
            }
            player = mp
            key = url
            playing = false
            failed = false
            posMs = 0
            durMs = 0
            mp.prepareAsync()
        } catch (e: Exception) {
            fail()
        }
    }

    private fun pause() {
        try {
            player?.pause()
        } catch (e: Exception) {
        }
        playing = false
        handler.removeCallbacks(tick)
    }

    private fun resume() {
        try {
            val p = player ?: throw RuntimeException("no player")
            if (!p.isPlaying) p.start()
            playing = true
            failed = false
            handler.removeCallbacks(tick)
            handler.post(tick)
        } catch (e: Exception) {
            fail()
        }
    }

    private fun fail() {
        val k = key
        stopAndRelease()
        if (k != null) {
            key = k
            failed = true
        }
    }

    fun stopAndRelease() {
        handler.removeCallbacks(tick)
        try {
            player?.stop()
        } catch (e: Exception) {
        }
        try {
            player?.release()
        } catch (e: Exception) {
        }
        player = null
        playing = false
        key = null
        posMs = 0
        durMs = 0
        failed = false
    }

    fun releaseIf(url: String) {
        if (key == url) stopAndRelease()
    }
}

@Composable
fun AudioNoteRow(pal: WcPalette, scale: Float, url: String, label: String = "Voice note") {
    val active = AudioBus.key == url
    val isPlaying = active && AudioBus.playing
    val pos = if (active) AudioBus.posMs else 0
    val dur = if (active) AudioBus.durMs else 0
    val frac = if (dur > 0) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
    val err = active && AudioBus.failed
    DisposableEffect(url) {
        onDispose { AudioBus.releaseIf(url) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(pal.chipBg, RoundedCornerShape(12.dp))
            .border(1.dp, pal.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(pal.accent.copy(alpha = 0.2f), CircleShape)
                .border(1.dp, pal.accent.copy(alpha = 0.5f), CircleShape)
                .clickable { AudioBus.toggle(url) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (isPlaying) "\u23F8" else "\u25B6",
                color = pal.accentText,
                fontSize = (14f * scale).sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (label.isBlank()) "Voice note" else label,
                color = pal.txt,
                fontSize = (12.5f * scale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier.fillMaxWidth().height(4.dp)
                    .background(pal.line, RoundedCornerShape(999.dp))
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(frac).height(4.dp)
                        .background(pal.accent, RoundedCornerShape(999.dp))
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (err) "Could not play this note"
                else audioTime(pos) + " / " + (if (dur > 0) audioTime(dur) else "--:--"),
                color = if (err) pal.danger else pal.dim,
                fontSize = (10.5f * scale).sp
            )
        }
    }
}

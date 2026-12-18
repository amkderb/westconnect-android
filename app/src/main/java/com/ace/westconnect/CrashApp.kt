package com.ace.westconnect

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashLog {
    private const val PREFS = "westconnect_crash"
    private const val KEY = "last_crash"
    private const val FILE_NAME = "crash.txt"

    fun write(ctx: Context, text: String) {
        try {
            File(ctx.filesDir, FILE_NAME).writeText(text)
        } catch (e: Throwable) {
        }
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, text).apply()
        } catch (e: Throwable) {
        }
    }

    fun read(ctx: Context): String? {
        val fromFile = try {
            val f = File(ctx.filesDir, FILE_NAME)
            if (f.exists()) f.readText() else null
        } catch (e: Throwable) {
            null
        }
        if (!fromFile.isNullOrBlank()) return fromFile
        val fromPrefs = try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        } catch (e: Throwable) {
            null
        }
        if (!fromPrefs.isNullOrBlank()) return fromPrefs
        return null
    }

    fun clear(ctx: Context) {
        try {
            File(ctx.filesDir, FILE_NAME).delete()
        } catch (e: Throwable) {
        }
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
        } catch (e: Throwable) {
        }
    }
}

class CrashApp : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
                override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
                override fun onActivityStarted(activity: android.app.Activity) {}
                override fun onActivityResumed(activity: android.app.Activity) {
                    WcBadge.refreshFromLocalAsync(applicationContext)
                }
                override fun onActivityPaused(activity: android.app.Activity) {
                    WcBadge.refreshFromLocalAsync(applicationContext)
                }
                override fun onActivityStopped(activity: android.app.Activity) {}
                override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
                override fun onActivityDestroyed(activity: android.app.Activity) {}
            })
        } catch (e: Throwable) {
        }
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                val pw = PrintWriter(sw)
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.UK).format(Date())
                pw.println("WestConnect " + Wc.VERSION + " crash at " + stamp)
                pw.println("thread: " + thread.name)
                pw.println(error.toString())
                error.printStackTrace(pw)
                pw.flush()
                CrashLog.write(applicationContext, sw.toString())
            } catch (ignored: Throwable) {
            }
            if (prev != null) {
                prev.uncaughtException(thread, error)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(1)
            }
        }
    }
}

@Composable
fun CrashScreen(text: String, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0E16))
            .padding(18.dp)
    ) {
        Text("Crashed last time", color = Color(0xFFEEF1F7), fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Copy or share this text and send it over.", color = Color(0xFF8B93A7), fontSize = 12.5.sp)
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF111623), RoundedCornerShape(14.dp))
                .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(14.dp))
        ) {
            SelectionContainer {
                Text(
                    text,
                    color = Color(0xFFDDE3F0),
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(Color(0xFF1B2233), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                    .clickable { clip.setText(AnnotatedString(text)) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) { Text("Copy", color = Color(0xFFEEF1F7), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(Color(0xFF1B2233), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                    .clickable {
                        try {
                            val send = Intent(Intent.ACTION_SEND)
                            send.type = "text/plain"
                            send.putExtra(Intent.EXTRA_TEXT, text)
                            ctx.startActivity(Intent.createChooser(send, "Share crash text"))
                        } catch (e: Throwable) {
                        }
                    }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) { Text("Share", color = Color(0xFFEEF1F7), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF6F8CFF), RoundedCornerShape(14.dp))
                .clickable { onDone() }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) { Text("Continue", color = Color(0xFF08101F), fontSize = 14.5.sp, fontWeight = FontWeight.Bold) }
    }
}

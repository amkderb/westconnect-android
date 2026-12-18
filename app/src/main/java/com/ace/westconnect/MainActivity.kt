package com.ace.westconnect
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
fun prefStr(p: SharedPreferences, k: String, d: String): String {
return try { p.getString(k, d) ?: d } catch (e: Exception) { d }
}
fun prefBool(p: SharedPreferences, k: String, d: Boolean): Boolean {
return try { p.getBoolean(k, d) } catch (e: Exception) { d }
}
fun prefIntOrNull(p: SharedPreferences, k: String): Int? {
return try { if (p.contains(k)) p.getInt(k, 0) else null } catch (e: Exception) { null }
}
fun prefSet(p: SharedPreferences, k: String): Set<String> {
return try { p.getStringSet(k, emptySet<String>())?.toSet() ?: emptySet<String>() } catch (e: Exception) { emptySet<String>() }
}
fun prefLong(p: SharedPreferences, k: String): Long {
return try { p.getLong(k, 0L) } catch (e: Exception) { 0L }
}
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
val highContrast: Boolean = false,
val flatBackground: Boolean = false,
val underlineLinks: Boolean = false,
val lessMotion: Boolean = false,
val fontFamily: FontFamily = FontFamily.SansSerif,
val pageTop: Color = Color(0xFF0E1426),
val sheetBg: Color = Color(0xFF0D111A)
) {
val grad: Brush get() = Brush.linearGradient(listOf(accent, accent2))
val pageBg: Brush get() = if (flatBackground) SolidColor(bg) else Brush.verticalGradient(
listOf(if (dark) pageTop else bg, bg, bg)
)
val sheet: Color get() = if (dark) sheetBg else Color(0xFFFFFFFF)
val chipBg: Color get() = if (dark) Color(0x0DFFFFFF) else Color(0x0D0E1426)
val strongBg: Color get() = if (dark) Color(0x0FFFFFFF) else Color(0x0D0E1426)
val fieldBg: Color get() = if (dark) Color(0x0DFFFFFF) else Color(0xFFEAEEF7)
val outline: Color get() = when {
highContrast -> if (dark) Color(0xB3FFFFFF) else Color(0xB3000000)
dark -> Color(0x3DFFFFFF)
else -> Color(0x33000000)
}
val accentText: Color get() = if (dark) lightenColor(accent, 0.5f) else shade(accent, 0.38f)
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
fun mixColor(a: Color, b: Color, f: Float): Color = Color(
red = a.red + (b.red - a.red) * f,
green = a.green + (b.green - a.green) * f,
blue = a.blue + (b.blue - a.blue) * f,
alpha = 1f
)
fun lightenColor(c: Color, f: Float): Color = mixColor(c, Color(1f, 1f, 1f, 1f), f)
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
fun fontFamilyFor(key: String): FontFamily = when (key) {
"serif" -> FontFamily.Serif
"mono" -> FontFamily.Monospace
else -> FontFamily.SansSerif
}
fun paletteFor(
theme: String, accentKey: String, highContrast: Boolean = false,
customAccent: Int? = null, customBg: Int? = null,
typeface: String = "sans", flatBackground: Boolean = false,
underlineLinks: Boolean = false, lessMotion: Boolean = false,
pureBlack: Boolean = false
): WcPalette {
val preset = accentPair(accentKey)
val pair = if (customAccent != null) {
val c = Color(customAccent)
c to lightenColor(c, 0.22f)
} else preset
val family = fontFamilyFor(typeface)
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
highContrast = highContrast,
flatBackground = flatBackground,
underlineLinks = underlineLinks,
lessMotion = lessMotion,
fontFamily = family
)
} else {
val base = if (pureBlack) Color(0xFF000000) else (customBg?.let { Color(it) } ?: Color(0xFF080A10))
WcPalette(
dark = true,
bg = base,
cardSolid = if (pureBlack) Color(0xFF0B0B0B) else if (customBg != null) mixColor(base, Color(1f, 1f, 1f, 1f), 0.06f) else Color(0xFF101522),
line = if (highContrast) Color(0x66FFFFFF) else Color(0x17FFFFFF),
txt = if (highContrast) Color(0xFFFFFFFF) else Color(0xFFEEF1F7),
dim = if (highContrast) Color(0xFFC9D1E3) else Color(0xFF8B93A7),
accent = pair.first,
accent2 = pair.second,
highContrast = highContrast,
flatBackground = flatBackground,
underlineLinks = underlineLinks,
lessMotion = lessMotion,
fontFamily = family,
pageTop = if (pureBlack) Color(0xFF000000) else if (customBg != null) mixColor(base, Color(1f, 1f, 1f, 1f), 0.04f) else Color(0xFF0E1426),
sheetBg = if (pureBlack) Color(0xFF0B0B0B) else if (customBg != null) mixColor(base, Color(1f, 1f, 1f, 1f), 0.025f) else Color(0xFF0D111A)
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
class LookPrefs(
val theme: String, val accent: String, val textSize: String,
val bold: Boolean, val bigButtons: Boolean, val highContrast: Boolean,
val refreshOnResume: Boolean, val customAccent: Int?, val customBg: Int?,
val typeface: String, val underlineLinks: Boolean, val flatBackground: Boolean, val lessMotion: Boolean,
val onTheme: (String) -> Unit, val onAccent: (String) -> Unit, val onTextSize: (String) -> Unit,
val onBold: (Boolean) -> Unit, val onBigButtons: (Boolean) -> Unit, val onHighContrast: (Boolean) -> Unit,
val onRefreshOnResume: (Boolean) -> Unit, val onCustomAccent: (Int?) -> Unit, val onCustomBg: (Int?) -> Unit,
val onTypeface: (String) -> Unit, val onUnderlineLinks: (Boolean) -> Unit,
val onFlatBackground: (Boolean) -> Unit, val onLessMotion: (Boolean) -> Unit,
val pureBlack: Boolean, val onPureBlack: (Boolean) -> Unit
)

class AlertsPrefs(
val dueReminders: Boolean, val onDueReminders: (Boolean) -> Unit,
val newPostAlerts: Boolean, val onNewPostAlerts: (Boolean) -> Unit,
val newPostInterval: Int, val onNewPostInterval: (Int) -> Unit,
val quietEnabled: Boolean, val onQuietEnabled: (Boolean) -> Unit,
val quietFrom: Int, val onQuietFrom: (Int) -> Unit,
val quietTo: Int, val onQuietTo: (Int) -> Unit
)

class SettingsUiState {
var tab by mutableStateOf("Profile")
var copied by mutableStateOf(false)
var clearedNote by mutableStateOf<String?>(null)
var editStage by mutableStateOf<String?>(null)
var nameDraft by mutableStateOf("")
var profileBusy by mutableStateOf(false)
var profileError by mutableStateOf<String?>(null)
var showClaim by mutableStateOf(false)
var claimCode by mutableStateOf("")
var claimBusy by mutableStateOf(false)
var claimError by mutableStateOf<String?>(null)
}
class MainActivity : ComponentActivity() {
private var resumeTick by mutableStateOf(0)
private var firstResume = true
override fun onResume() {
super.onResume()
if (firstResume) firstResume = false else resumeTick++
}
override fun onCreate(savedInstanceState: Bundle?) {
super.onCreate(savedInstanceState)
try { Wc.attach(applicationContext) } catch (e: Exception) { }
setContent {
val crashCtx = LocalContext.current
var crashText by remember { mutableStateOf(CrashLog.read(crashCtx)) }
val shownCrash = crashText
if (shownCrash != null) {
CrashScreen(text = shownCrash, onDone = { CrashLog.clear(crashCtx); crashText = null })
return@setContent
}
val ctx = LocalContext.current
val prefs = remember { ctx.getSharedPreferences("westconnect_prefs", Context.MODE_PRIVATE) }
val configuration = LocalConfiguration.current
val systemDark = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
val savedTheme = prefStr(prefs, "theme", "dark")
var theme by remember { mutableStateOf(if (savedTheme == "light" || savedTheme == "system") savedTheme else "dark") }
val savedAccent = prefStr(prefs, "accent", "blue")
var accent by remember { mutableStateOf(if (ACCENTS.any { it.first == savedAccent }) savedAccent else "blue") }
val savedTextSize = prefStr(prefs, "text_size", "normal")
var textSize by remember { mutableStateOf(if (savedTextSize == "small" || savedTextSize == "large") savedTextSize else "normal") }
var bold by remember { mutableStateOf(prefBool(prefs, "bold_text", false)) }
var bigButtons by remember { mutableStateOf(prefBool(prefs, "big_buttons", false)) }
var highContrast by remember { mutableStateOf(prefBool(prefs, "high_contrast", false)) }
var refreshOnResume by remember { mutableStateOf(prefBool(prefs, "refresh_on_resume", true)) }
var customAccent by remember { mutableStateOf<Int?>(prefIntOrNull(prefs, "custom_accent")) }
var customBg by remember { mutableStateOf<Int?>(prefIntOrNull(prefs, "custom_bg")) }
val savedTypeface = prefStr(prefs, "typeface", "sans")
var typeface by remember { mutableStateOf(if (savedTypeface == "serif" || savedTypeface == "mono") savedTypeface else "sans") }
var underlineLinks by remember { mutableStateOf(prefBool(prefs, "underline_links", false)) }
var flatBackground by remember { mutableStateOf(prefBool(prefs, "flat_background", false)) }
var lessMotion by remember { mutableStateOf(prefBool(prefs, "less_motion", false)) }
var pureBlack by remember { mutableStateOf(prefBool(prefs, "pure_black", false)) }
val useDark = when (theme) {
"light" -> false
"system" -> systemDark
else -> true
}
val pal = remember(useDark, accent, highContrast, bold, bigButtons, customAccent, customBg, typeface, underlineLinks, flatBackground, lessMotion, pureBlack) {
try {
paletteFor(
if (useDark) "dark" else "light", accent, highContrast,
customAccent = customAccent,
customBg = customBg,
typeface = typeface,
flatBackground = flatBackground,
underlineLinks = underlineLinks,
lessMotion = lessMotion,
pureBlack = pureBlack
).copy(bold = bold, bigButtons = bigButtons, highContrast = highContrast)
} catch (e: Exception) {
paletteFor("dark", "blue")
}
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
val family = pal.fontFamily
MaterialTheme(colorScheme = scheme) {
CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = family)) {
Box(modifier = Modifier.fillMaxSize().background(pal.pageBg)) {
val look = LookPrefs(
theme = theme, accent = accent, textSize = textSize,
bold = bold, bigButtons = bigButtons, highContrast = highContrast,
refreshOnResume = refreshOnResume, customAccent = customAccent, customBg = customBg,
typeface = typeface, underlineLinks = underlineLinks, flatBackground = flatBackground, lessMotion = lessMotion,
onTheme = { theme = it; prefs.edit().putString("theme", it).apply() },
onAccent = {
accent = it
customAccent = null
prefs.edit().putString("accent", it).remove("custom_accent").apply()
},
onTextSize = { textSize = it; prefs.edit().putString("text_size", it).apply() },
onBold = { bold = it; prefs.edit().putBoolean("bold_text", it).apply() },
onBigButtons = { bigButtons = it; prefs.edit().putBoolean("big_buttons", it).apply() },
onHighContrast = { highContrast = it; prefs.edit().putBoolean("high_contrast", it).apply() },
onRefreshOnResume = {
refreshOnResume = it; prefs.edit().putBoolean("refresh_on_resume", it).apply()
},
onCustomAccent = {
customAccent = it
if (it == null) prefs.edit().remove("custom_accent").apply()
else prefs.edit().putInt("custom_accent", it).apply()
},
onCustomBg = {
customBg = it
if (it == null) prefs.edit().remove("custom_bg").apply()
else prefs.edit().putInt("custom_bg", it).apply()
},
onTypeface = { typeface = it; prefs.edit().putString("typeface", it).apply() },
onUnderlineLinks = { underlineLinks = it; prefs.edit().putBoolean("underline_links", it).apply() },
onFlatBackground = { flatBackground = it; prefs.edit().putBoolean("flat_background", it).apply() },
onLessMotion = { lessMotion = it; prefs.edit().putBoolean("less_motion", it).apply() },
pureBlack = pureBlack,
onPureBlack = { pureBlack = it; prefs.edit().putBoolean("pure_black", it).apply() }
)
App(pal = pal, scale = scale, look = look, resumeTick = resumeTick) // App
} // page box
} // text style provider
} // material theme
} // set content
} // on create
} // activity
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
data class ComposerDraft(val body: String, val tag: String?, val due: String?, val time: String?)
fun readComposerDraft(p: SharedPreferences, board: String): ComposerDraft? {
return try {
val raw = p.getString("draft_" + board, null) ?: return null
val o = JSONObject(raw)
val body = o.optString("body", "")
val tag = if (o.isNull("tag")) null else o.optString("tag", "").ifEmpty { null }
val due = if (o.isNull("due")) null else o.optString("due", "").ifEmpty { null }
val time = if (o.isNull("time")) null else o.optString("time", "").ifEmpty { null }
if (body.trim().isEmpty()) null else ComposerDraft(body, tag, due, time)
} catch (e: Exception) {
null
}
}
fun writeComposerDraft(p: SharedPreferences, board: String, body: String, tag: String?, due: String?, time: String?) {
try {
val o = JSONObject()
o.put("body", body)
o.put("tag", tag ?: JSONObject.NULL)
o.put("due", due ?: JSONObject.NULL)
o.put("time", time ?: JSONObject.NULL)
p.edit().putString("draft_" + board, o.toString()).apply()
} catch (e: Exception) {
}
}
fun clearComposerDraft(p: SharedPreferences, board: String) {
try {
p.edit().remove("draft_" + board).apply()
} catch (e: Exception) {
}
}
fun isOfflineError(e: Exception): Boolean {
var c: Throwable? = e
while (c != null) {
if (c is UnknownHostException || c is ConnectException || c is SocketTimeoutException || c is IOException) return true
c = c.cause
}
return false
}
fun birthdayNamesToday(members: List<Member>): List<String> {
val out = ArrayList<String>()
try {
val now = Calendar.getInstance()
val month = now.get(Calendar.MONTH) + 1
val day = now.get(Calendar.DAY_OF_MONTH)
for (m in members) {
val b = m.birthday ?: continue
val parts = b.trim().split("-")
var mo: Int? = null
var dy: Int? = null
if (parts.size >= 3) {
mo = parts[1].toIntOrNull()
dy = parts[2].take(2).toIntOrNull()
} else if (parts.size == 2) {
mo = parts[0].toIntOrNull()
dy = parts[1].take(2).toIntOrNull()
}
if (mo == month && dy == day && m.name.isNotEmpty() && !out.contains(m.name)) out.add(m.name)
}
} catch (e: Exception) {
}
return out
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(
pal: WcPalette, scale: Float,
look: LookPrefs, resumeTick: Int
) {
val scope = rememberCoroutineScope()
val appCtx = LocalContext.current
val prefs = remember { appCtx.getSharedPreferences("westconnect_prefs", Context.MODE_PRIVATE) }
var member by remember { mutableStateOf<Member?>(null) }
var roles by remember { mutableStateOf<List<Role>>(emptyList()) }
var posts by remember { mutableStateOf<List<Post>>(emptyList()) }
var board by remember { mutableStateOf("announcements") }
var busy by remember { mutableStateOf(false) }
var note by remember { mutableStateOf<String?>(null) }
var name by remember { mutableStateOf("") }
var secret by remember { mutableStateOf("") }
var useCode by remember { mutableStateOf(false) }
var signupMode by remember { mutableStateOf(false) }
var suName by remember { mutableStateOf("") }
var suClass by remember { mutableStateOf(CLASSES.first()) }
var suPass by remember { mutableStateOf("") }
var suKey by remember { mutableStateOf("") }
var suBday by remember { mutableStateOf<String?>(null) }
var recoveryName by remember { mutableStateOf("") }
var recoveryCode by remember { mutableStateOf<String?>(null) }
var showComposer by remember { mutableStateOf(false) }
var showSettings by remember { mutableStateOf(false) }
var showAdmin by remember { mutableStateOf(false) }
var openComments by remember { mutableStateOf<Post?>(null) }
var comments by remember { mutableStateOf<List<Comment>>(emptyList()) }
var commentDraft by remember { mutableStateOf("") }
var composerBusy by remember { mutableStateOf(false) }
var composerError by remember { mutableStateOf<String?>(null) }
var query by remember { mutableStateOf("") }
var tourStep by remember { mutableStateOf(-1) }
var savedIds by remember { mutableStateOf(prefSet(prefs, "saved_posts")) }
var savedOnly by remember { mutableStateOf(false) }
var savedFetched by remember { mutableStateOf<List<Post>>(emptyList()) }
var newIds by remember { mutableStateOf<Set<String>>(emptySet()) }
var boardDots by remember { mutableStateOf<Set<String>>(emptySet()) }
var dueReminders by remember { mutableStateOf(prefBool(prefs, "due_reminders", true)) }
var newPostAlerts by remember { mutableStateOf(NewPostAlerts.isEnabled(appCtx)) }
var newPostInterval by remember { mutableStateOf(NewPostAlerts.intervalMin(appCtx)) }
var offlineNote by remember { mutableStateOf<String?>(null) }
var sortMode by remember { mutableStateOf(0) }
var tagFilter by remember { mutableStateOf<String?>(null) }
var editingPost by remember { mutableStateOf<Post?>(null) }
var undoPost by remember { mutableStateOf<Post?>(null) }
var undoVisible by remember { mutableStateOf(false) }
var refreshing by remember { mutableStateOf(false) }
var showBirthdayPrompt by remember { mutableStateOf(false) }
var namesTitle by remember { mutableStateOf<String?>(null) }
var namesList by remember { mutableStateOf<List<String>>(emptyList()) }
var namesLoading by remember { mutableStateOf(false) }
var sessionChecked by remember { mutableStateOf(false) }
var composerDraft by remember { mutableStateOf<ComposerDraft?>(null) }
var composerBridge by remember { mutableStateOf<ComposerBridge?>(null) }
var pendingPosts by remember { mutableStateOf<List<PendingPost>>(emptyList()) }
var flushingPending by remember { mutableStateOf(false) }
var birthdayNames by remember { mutableStateOf<List<String>>(emptyList()) }
var quietEnabled by remember { mutableStateOf(QuietHours.isEnabled(appCtx)) }
var quietFrom by remember { mutableStateOf(QuietHours.fromHour(appCtx)) }
var quietTo by remember { mutableStateOf(QuietHours.toHour(appCtx)) }
var showStudy by remember { mutableStateOf(false) }
var showSubjects by remember { mutableStateOf(false) }
var subjectStart by remember { mutableStateOf<Subject?>(null) }
var subjectsUnread by remember { mutableStateOf(0) }
var studyTick by remember { mutableStateOf(0) }
var openMember by remember { mutableStateOf<String?>(null) }
var namesIsDone by remember { mutableStateOf(false) }
var doneHandins by remember { mutableStateOf<List<Comment>>(emptyList()) }
var classMembers by remember { mutableStateOf<List<Member>>(emptyList()) }
var classPoints by remember { mutableStateOf(0) }
var streakTick by remember { mutableStateOf(0) }
var handInPostId by remember { mutableStateOf<String?>(null) }
val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
prefs.edit().putBoolean("notif_asked", true).apply()
}
val handInLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
try {
if (uri != null) {
val who = member
val postId = handInPostId
if (who != null && postId != null) {
scope.launch {
try {
val picked = withContext(Dispatchers.IO) { readPickedImage(appCtx, uri) }
if (picked == null) {
note = "Could not attach that photo (5 MB max)"
} else {
val url = withContext(Dispatchers.IO) { Wc.uploadAttachment(picked.bytes, picked.name, picked.mime, who.klass) }
withContext(Dispatchers.IO) { Wc.addComment(postId, who.name, "handed in", url, picked.name) }
note = "Handed in \u2713"
val cs = withContext(Dispatchers.IO) { Wc.comments(postId) }
if (namesIsDone) doneHandins = cs.filter { it.fileUrl != null && it.body.trim().lowercase().startsWith("handed in") }
}
} catch (e: Exception) {
note = "Could not hand in: " + e.message
}
}
}
}
} catch (e: Exception) {
}
handInPostId = null
}
fun askNotifOnce() {
try {
if (Build.VERSION.SDK_INT >= 33) {
val granted = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
if (!granted && !prefBool(prefs, "notif_asked", false)) {
prefs.edit().putBoolean("notif_asked", true).apply()
notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
}
}
} catch (e: Exception) {
}
}
fun maybeShowTour() {
if (!prefBool(prefs, "tour_seen", false)) tourStep = 0
}
fun rememberMemberUids(id: String) {
try {
val key = "member_uids_" + id
val cur = (prefs.getStringSet(key, emptySet<String>()) ?: emptySet<String>()).toMutableSet()
val u = Wc.uid
if (!u.isNullOrEmpty()) cur.add(u)
prefs.edit().putStringSet(key, cur).apply()
Wc.uidAliases = cur.toSet()
} catch (e: Exception) {
Wc.uidAliases = emptySet()
}
}
fun addPending(target: String, text: String, tag: String?, dueDate: String?, dueTime: String?, poll: List<String>, attachment: PickedFile?) {
try {
val who = member ?: return
val id = System.currentTimeMillis().toString() + "_" + (System.nanoTime() % 10000L).toString()
val item = PendingPost(
id = id, klass = who.klass, board = target, body = text, tag = tag,
due = dueDate, dueTime = dueTime, poll = poll,
fileName = attachment?.name, mime = attachment?.mime, attachmentPath = null
)
PendingStore.add(appCtx, item, attachment?.bytes)
pendingPosts = PendingStore.read(appCtx)
} catch (e: Exception) {
}
}
fun flushPending() {
val who = member ?: return
if (flushingPending) return
val all = PendingStore.read(appCtx)
val mine = all.filter { it.klass == who.klass }
if (mine.isEmpty()) return
flushingPending = true
scope.launch {
try {
var changed = false
for (item in mine) {
try {
var url: String? = null
var name: String? = null
if (item.fileName != null && item.attachmentPath != null) {
val f = java.io.File(item.attachmentPath)
if (f.exists()) {
val bytes = withContext(Dispatchers.IO) { f.readBytes() }
url = withContext(Dispatchers.IO) {
Wc.uploadAttachment(bytes, item.fileName, item.mime ?: "application/octet-stream", who.klass)
}
name = item.fileName
}
}
withContext(Dispatchers.IO) {
Wc.post(who, item.board, item.body, item.tag, item.due, item.dueTime, item.poll, url, name)
}
PendingStore.remove(appCtx, item.id, item.attachmentPath)
changed = true
} catch (e: Exception) {
break
}
}
pendingPosts = PendingStore.read(appCtx)
if (changed) {
offlineNote = null
try {
val fresh = withContext(Dispatchers.IO) { Wc.posts(who.klass, if (board == "calendar") "due" else board) }
posts = fresh
} catch (e: Exception) {
}
}
} finally {
flushingPending = false
}
}
}
fun load(m: Member, b: String) {
val fb = if (b == "calendar") "due" else b
val cacheKey = "posts_cache_" + m.klass + "_" + fb
val cacheTimeKey = "posts_cache_time_" + m.klass + "_" + fb
scope.launch {
try {
val loaded = withContext(Dispatchers.IO) { Wc.posts(m.klass, fb) }
posts = loaded
note = null
offlineNote = null
try {
prefs.edit()
.putString(cacheKey, Wc.postsToJson(loaded))
.putLong(cacheTimeKey, System.currentTimeMillis())
.apply()
} catch (ce: Exception) {
}
val markerKey = "seen_board_" + fb
val old = try { prefs.getString(markerKey, null) } catch (ce: Exception) { null }
val newest = loaded.map { it.created }.filter { it.isNotEmpty() }.maxOrNull()
val fresh = HashSet<String>()
if (old != null) {
for (p in loaded) {
if (p.created.isNotEmpty() && p.created > old) fresh.add(p.id)
}
}
newIds = fresh
if (newest != null && (old == null || newest > old)) {
prefs.edit().putString(markerKey, newest).apply()
}
val dots = HashSet<String>()
for (p in loaded) {
if (p.board != fb && p.board != "due" && p.created.isNotEmpty()) {
val seen = try { prefs.getString("seen_board_" + p.board, null) } catch (ce: Exception) { null }
if (seen != null && p.created > seen) dots.add(p.board)
}
}
boardDots = dots
if (DueReminders.isEnabled(appCtx)) {
withContext(Dispatchers.IO) { DueReminders.rescheduleAll(appCtx, loaded) }
}
try {
DueWidgetCache.write(appCtx, m.klass, fb, loaded)
DueWidget.refresh(appCtx)
} catch (e: Exception) {
}
try {
val classList = withContext(Dispatchers.IO) {
try { Wc.adminMembers().filter { it.klass == m.klass } } catch (e: Exception) { emptyList<Member>() }
}
classMembers = classList
birthdayNames = birthdayNamesToday(classList)
} catch (e: Exception) {
}
try {
classPoints = Batch6Store.syncClassPoints(appCtx, m.klass, loaded)
} catch (e: Exception) {
}
flushPending()
} catch (e: Exception) {
val cachedRaw = try { prefs.getString(cacheKey, null) } catch (ce: Exception) { null }
val cached = if (cachedRaw != null) Wc.postsFromJson(cachedRaw) else emptyList()
if (cached.isNotEmpty()) {
posts = cached
newIds = emptySet()
val savedAt = prefLong(prefs, cacheTimeKey)
val stamp = if (savedAt > 0L) SimpleDateFormat("d MMM, HH:mm", Locale.UK).format(Date(savedAt)) else ""
offlineNote = if (stamp.isEmpty()) "Offline - last saved earlier" else "Offline - last saved " + stamp
note = null
} else {
offlineNote = null
note = "Could not load: " + e.message
}
} finally {
refreshing = false
}
}
}
fun refresh() {
val who = member ?: return
load(who, board)
}
LaunchedEffect(member?.uid, member?.klass, member?.name) {
val who = member
if (who != null) {
if (who.id.isNotEmpty()) rememberMemberUids(who.id)
prefs.edit().putString("member_class", who.klass).putString("member_name", who.name).apply()
Wc.persistSession(appCtx)
NewPostAlerts.onSignedIn(appCtx)
pendingPosts = PendingStore.read(appCtx)
}
}
LaunchedEffect(resumeTick) {
if (resumeTick > 0 && look.refreshOnResume) {
val who = member
if (who != null) load(who, board)
}
}
LaunchedEffect(Unit) {
if (member == null && !prefBool(prefs, "signed_out", false)) {
try {
val had = withContext(Dispatchers.IO) { Wc.restoreSession(appCtx) }
if (had) {
var row = withContext(Dispatchers.IO) { Wc.me(Wc.uid ?: "") }
if (row == null) {
val ok = withContext(Dispatchers.IO) { Wc.refreshSession(appCtx) }
if (ok) row = withContext(Dispatchers.IO) { Wc.me(Wc.uid ?: "") }
}
if (row != null && !row.banned) {
val freshRoles = withContext(Dispatchers.IO) { Wc.loadRoles() }
roles = freshRoles
member = row
if (row.id.isNotEmpty()) rememberMemberUids(row.id)
maybeShowTour()
load(row, board)
}
}
} catch (e: Exception) {
}
}
sessionChecked = true
}
LaunchedEffect(undoPost, undoVisible) {
if (undoVisible && undoPost != null) {
delay(5000)
undoVisible = false
}
}
LaunchedEffect(savedOnly, savedIds) {
if (savedOnly) {
val who = member
if (who != null && savedIds.isNotEmpty()) {
try {
savedFetched = withContext(Dispatchers.IO) { Wc.postsByIds(who.klass, savedIds.toList()) }
} catch (e: Exception) {
savedFetched = emptyList()
}
} else {
savedFetched = emptyList()
}
} else {
savedFetched = emptyList()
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
if (!sessionChecked) {
Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
Text("Loading\u2026", color = pal.dim, fontSize = 14.sp)
}
return
}
if (recoveryCode != null) {
RecoveryCard(
pal = pal,
code = recoveryCode ?: "",
busy = busy,
note = note,
onContinue = {
val who = recoveryName
val klass = suClass
if (!busy) {
scope.launch {
busy = true
note = null
try {
try {
withContext(Dispatchers.IO) { Wc.requestJoin(who, klass) }
} catch (e: Exception) {
}
val row = withContext(Dispatchers.IO) { Wc.me(Wc.uid ?: "") }
if (row == null) {
note = "Signed up but the profile did not load"
} else if (row.banned) {
note = "This account is banned"
} else {
roles = withContext(Dispatchers.IO) { Wc.loadRoles() }
recoveryCode = null
recoveryName = ""
signupMode = false
suPass = ""
suKey = ""
suName = ""
name = ""
prefs.edit().putBoolean("signed_out", false).apply()
member = row
if (row.id.isNotEmpty()) rememberMemberUids(row.id)
maybeShowTour()
load(row, board)
}
} catch (e: Exception) {
note = "Could not reach the board: " + e.message
}
busy = false
}
}
}
)
return
}
if (signupMode) {
SignUp(
pal = pal,
form = SignUpForm(
name = suName, onName = { suName = it },
klass = suClass, onClass = { suClass = it },
password = suPass, onPassword = { suPass = it },
passcode = suKey, onPasscode = { suKey = it },
birthday = suBday, onBirthday = { suBday = it }
),
busy = busy, note = note,
onGo = {
val cleanName = suName.trim()
if (cleanName.isEmpty()) {
note = "Enter your name"
} else if (!passwordMissing(suPass).isEmpty()) {
note = "Password does not meet the rules yet"
} else if (!Regex("^\\d{4,6}$").matches(suKey)) {
note = "Passcode, 4 to 6 digits"
} else {
scope.launch {
busy = true
note = null
try {
val res = withContext(Dispatchers.IO) { Wc.signUp(cleanName, suClass, suPass, suKey) }
when (res) {
"name_taken" -> note = "That name is taken, add a letter"
"not_signed_in" -> note = "Connection lost, try again"
"" -> note = "Could not create the account"
else -> {
val bday = suBday
if (bday != null) {
try {
withContext(Dispatchers.IO) { Wc.setMyBirthday(bday) }
} catch (e: Exception) {
}
}
prefs.edit().putBoolean("birthday_asked", true).apply()
recoveryName = cleanName
recoveryCode = res
}
}
} catch (e: Exception) {
note = "Could not reach the board: " + e.message
}
busy = false
}
}
},
onBack = {
signupMode = false
note = null
suPass = ""
suKey = ""
suBday = null
}
)
return
}
SignIn(
pal = pal,
name = name, onName = { name = it },
secret = secret, onSecret = { secret = it },
useCode = useCode, onToggle = { useCode = !useCode },
busy = busy, note = note,
onGo = {
val cleanName = name.trim()
if (cleanName.isEmpty()) {
note = "Enter your name"
} else if (secret.isEmpty()) {
note = if (useCode) "Enter your passcode" else "Enter your password"
} else if (useCode && !Regex("^\\d{4,6}$").matches(secret)) {
note = "Passcode, 4 to 6 digits"
} else {
scope.launch {
busy = true
note = null
try {
val res = withContext(Dispatchers.IO) { Wc.login(cleanName, secret, useCode) }
if (res == "ok" || res == "moved") {
val row = withContext(Dispatchers.IO) { Wc.me(Wc.uid ?: "") }
if (row == null) {
note = "Signed in but the profile did not load"
} else if (row.banned) {
note = "This account is banned"
} else {
roles = withContext(Dispatchers.IO) { Wc.loadRoles() }
prefs.edit().putBoolean("signed_out", false).apply()
member = row
if (row.id.isNotEmpty()) rememberMemberUids(row.id)
if (row.birthday.isNullOrBlank() && !prefBool(prefs, "birthday_asked", false)) {
prefs.edit().putBoolean("birthday_asked", true).apply()
showBirthdayPrompt = true
}
maybeShowTour()
load(row, board)
}
} else {
note = when (res) {
"wrong_password" -> "Wrong password"
"wrong_code" -> "Wrong passcode"
"no_member" -> "No account called " + cleanName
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
},
onSignUp = {
signupMode = true
note = null
suName = name
suClass = CLASSES.first()
suPass = ""
suKey = ""
suBday = null
}
)
return
}
val streakNow = remember(streakTick, m.id) { Batch6Store.streak(appCtx) }
LaunchedEffect(m.klass, m.uid, showSubjects) {
    if (!showSubjects) {
        while (true) {
            try {
                val list = withContext(Dispatchers.IO) { SubjectsApi.subjects(m.klass) }
                val last = withContext(Dispatchers.IO) { DmApi.lastMessages(list.map { it.id }) }
                subjectsUnread = list.count { s -> SubjectSeen.unread(appCtx, s.id, last[s.id]) }
            } catch (e: Exception) {
            }
            delay(15000)
        }
    }
}
Column(modifier = Modifier.fillMaxSize()) {
Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
val examNow = remember(studyTick, m.klass) { Batch6Store.soonestExam(appCtx, m.klass) }
val lessonNow = remember(studyTick, m.klass) { Batch6Store.nextLessonToday(appCtx, m.klass) }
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
.clickable {
composerError = null
editingPost = null
composerBridge = ComposerBridge()
composerDraft = readComposerDraft(prefs, if (board == "due" || board == "calendar") "general" else board)
showComposer = true
}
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
Spacer(Modifier.height(8.dp))
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
horizontalArrangement = Arrangement.spacedBy(8.dp),
verticalAlignment = Alignment.CenterVertically
) {
if (examNow != null) {
val eNow = examNow
Box(
modifier = Modifier
.background(pal.accent.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
.border(1.dp, pal.accent.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
.padding(horizontal = 10.dp, vertical = 5.dp)
) { Text(examChipText(eNow), color = pal.accentText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
}
if (lessonNow != null) {
Text("Today: " + lessonNow, color = pal.dim, fontSize = 11.5.sp)
}
Text("Class points this week: " + classPoints, color = pal.dim, fontSize = 11.5.sp)
}
Spacer(Modifier.height(12.dp))
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
.padding(horizontal = 12.dp),
horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
BOARDS.forEach { (id, label) ->
val on = !savedOnly && id == board
val hasDot = id in boardDots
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
.clickable {
savedOnly = false
board = id
query = ""
tagFilter = null
if (id == "due" && dueReminders) askNotifOnce()
load(m, id)
}
.padding(horizontal = 14.dp, vertical = 8.dp)
) {
Row(verticalAlignment = Alignment.CenterVertically) {
Text(label, color = if (on) pal.accentText else pal.dim,
fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
if (hasDot) {
Spacer(Modifier.width(5.dp))
Box(modifier = Modifier.size(6.dp).background(pal.accent, CircleShape))
}
}
}
}
Box(
modifier = Modifier
.background(if (!savedOnly && board == "calendar") pal.accent.copy(alpha = 0.20f) else pal.chipBg, RoundedCornerShape(999.dp))
.border(1.dp, if (!savedOnly && board == "calendar") pal.accent.copy(alpha = 0.55f) else pal.line, RoundedCornerShape(999.dp))
.clickable {
savedOnly = false
board = "calendar"
query = ""
tagFilter = null
load(m, "calendar")
}
.padding(horizontal = 14.dp, vertical = 8.dp)
) {
Text("Calendar", color = if (!savedOnly && board == "calendar") pal.accentText else pal.dim, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
}
Box(
modifier = Modifier
.background(
if (savedOnly) pal.accent.copy(alpha = 0.20f) else pal.chipBg,
RoundedCornerShape(999.dp)
)
.border(
1.dp,
if (savedOnly) pal.accent.copy(alpha = 0.55f) else pal.line,
RoundedCornerShape(999.dp)
)
.clickable { savedOnly = !savedOnly; query = "" }
.padding(horizontal = 14.dp, vertical = 8.dp)
) {
Text(if (savedIds.isEmpty()) "Saved" else "Saved " + savedIds.size,
color = if (savedOnly) pal.accentText else pal.dim,
fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
}
Box(
modifier = Modifier
.background(pal.chipBg, RoundedCornerShape(999.dp))
.border(1.dp, pal.line, RoundedCornerShape(999.dp))
.clickable {
try {
val nowIso = Instant.now().toString()
val ed = prefs.edit()
for ((id, _) in BOARDS) {
if (id != "due") ed.putString("seen_board_" + id, nowIso)
}
ed.apply()
boardDots = emptySet()
newIds = emptySet()
} catch (e: Exception) {
}
}
.padding(horizontal = 14.dp, vertical = 8.dp)
) {
Text("Mark all read", color = pal.dim, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
}
Box(
modifier = Modifier
.background(pal.accent.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
.border(1.dp, pal.accent.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
.clickable { showStudy = true }
.padding(horizontal = 14.dp, vertical = 8.dp)
) {
Text("Study", color = pal.accentText, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
}
Box(
modifier = Modifier
.background(pal.accent.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
.border(1.dp, pal.accent.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
.clickable { showSubjects = true }
.padding(horizontal = 14.dp, vertical = 8.dp)
) {
Row(verticalAlignment = Alignment.CenterVertically) {
Text(if (subjectsUnread > 0) "Subjects " + subjectsUnread else "Subjects", color = pal.accentText, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
if (subjectsUnread > 0) {
Spacer(Modifier.width(5.dp))
Box(modifier = Modifier.size(6.dp).background(pal.accent, CircleShape))
}
}
}
}
if (birthdayNames.isNotEmpty()) {
Spacer(Modifier.height(8.dp))
Box(
modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
.background(pal.accent.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
.border(1.dp, pal.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
.padding(horizontal = 12.dp, vertical = 8.dp)
) {
Text(
"Happy birthday, " + birthdayNames.joinToString(" & ") + "!",
color = pal.accentText,
fontSize = 12.5.sp,
fontWeight = FontWeight.SemiBold
)
}
}
Spacer(Modifier.height(10.dp))
Row(
modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
verticalAlignment = Alignment.CenterVertically
) {
OutlinedTextField(
value = query,
onValueChange = { query = it.take(60) },
singleLine = true,
placeholder = { Text("Search posts", color = pal.dim, fontSize = 13.sp) },
textStyle = TextStyle(fontSize = 13.5.sp, color = pal.txt),
trailingIcon = {
if (query.isNotEmpty()) {
Text(
"\u00d7",
color = pal.dim,
fontSize = 20.sp,
fontWeight = FontWeight.Bold,
modifier = Modifier
.clickable { query = "" }
.padding(horizontal = 10.dp, vertical = 4.dp)
)
}
},
modifier = Modifier.weight(1f),
shape = RoundedCornerShape(14.dp),
colors = outlinedColors(pal)
)
Spacer(Modifier.width(8.dp))
val sortLabel = when (sortMode) {
1 -> "Due soonest"
2 -> "Most reactions"
else -> "Newest"
}
Chip(
pal = pal,
text = sortLabel,
on = false,
onClick = { sortMode = (sortMode + 1) % 3 },
scale = scale
)
}
val presentTags = posts.mapNotNull { it.tag?.trim()?.lowercase() }.filter { it.isNotEmpty() }.distinct().sorted()
if (presentTags.isNotEmpty() || tagFilter != null) {
Spacer(Modifier.height(8.dp))
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
horizontalArrangement = Arrangement.spacedBy(6.dp),
verticalAlignment = Alignment.CenterVertically
) {
presentTags.forEach { t ->
Chip(
pal = pal,
text = t,
on = tagFilter == t,
onClick = { tagFilter = if (tagFilter == t) null else t },
scale = scale
)
}
}
}
Box(modifier = Modifier.fillMaxWidth().height(1.dp).padding(top = 12.dp)
.background(pal.line))
note?.let {
Text(it, color = pal.danger, fontSize = 12.sp,
modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}
offlineNote?.let {
Text(it, color = pal.dim, fontSize = 11.5.sp,
modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
}
}
val needle = query.trim().lowercase()
val basePosts = if (savedOnly) {
val localSaved = posts.filter { it.id in savedIds }
val extraSaved = savedFetched.filter { p -> p.id in savedIds && localSaved.none { it.id == p.id } }
(localSaved + extraSaved).filter { p ->
if (board == "due" || board == "calendar") p.due != null else p.board == board
}
} else posts
val shown = basePosts
.filter { p ->
(tagFilter == null || (p.tag ?: "").trim().lowercase() == tagFilter) &&
(needle.isEmpty() || p.body.lowercase().contains(needle) ||
p.author.lowercase().contains(needle) ||
(p.tag ?: "").lowercase().contains(needle))
}
.sortedWith(
when (sortMode) {
1 -> compareByDescending<Post> { it.pinned }
.thenBy { if (it.due == null) 1 else 0 }
.thenBy { it.due ?: "9999-12-31" }
.thenBy { it.dueTime ?: "99:99" }
2 -> compareByDescending<Post> { it.pinned }
.thenByDescending { p -> p.counts.values.sum() }
else -> compareByDescending<Post> { it.pinned }
.thenByDescending { it.created }
}
)
val canPinPosts = hasPerm(m, roles, "pin_posts")
val boardPending = pendingPosts.filter { it.klass == m.klass && (if (board == "due" || board == "calendar") it.due != null else it.board == board) }
Box(modifier = Modifier.fillMaxSize()) {
PullToRefreshBox(
isRefreshing = refreshing,
onRefresh = { refreshing = true; refresh() },
modifier = Modifier.fillMaxSize()
) {
if (board == "calendar") {
CalendarScreen(pal = pal, scale = scale, posts = posts)
} else {
LazyColumn(
modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
) {
items(boardPending) { pp ->
PendingCard(pal = pal, scale = scale, p = pp, author = m.name)
}
items(shown) { p ->
PostCard2(
pal = pal, scale = scale,
p = p, me = m,
isNew = p.id in newIds,
saved = p.id in savedIds,
streak = streakNow,
actions = PostCard2Actions(
onSave = {
val next = savedIds.toMutableSet()
if (p.id in next) next.remove(p.id) else next.add(p.id)
savedIds = next
prefs.edit().putStringSet("saved_posts", next).apply()
},
onReact = { emoji -> act { Wc.setReaction(p.id, emoji, p.myReaction == emoji) } },
onDone = {
if (!p.myDone) {
DueReminders.cancel(appCtx, p.id)
Batch6Store.markDoneToday(appCtx)
streakTick = streakTick + 1
}
act { Wc.setDone(p.id, m.name, p.myDone) }
},
onAuthor = { openMember = p.author },
onHandIn = {
handInPostId = p.id
try { handInLauncher.launch(arrayOf("image/*")) } catch (e: Exception) { note = "No image picker on this phone" }
},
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
onDelete = {
undoPost = p
undoVisible = true
DueReminders.cancel(appCtx, p.id)
val next = savedIds.toMutableSet()
if (next.remove(p.id)) {
savedIds = next
prefs.edit().putStringSet("saved_posts", next).apply()
}
act { Wc.deletePost(p.id) }
},
onEdit = {
composerError = null
composerBridge = ComposerBridge()
composerDraft = null
editingPost = p
showComposer = true
},
onShowReactions = { emoji ->
namesIsDone = false
namesTitle = "Reacted " + emoji
namesList = emptyList()
namesLoading = true
scope.launch {
try {
namesList = withContext(Dispatchers.IO) { Wc.reactionNames(p.id, emoji) }
} catch (e: Exception) {
namesList = emptyList()
}
namesLoading = false
}
},
onShowDone = {
namesIsDone = true
namesTitle = if (p.board == "announcements") "I'm in" else "I did it"
namesList = emptyList()
doneHandins = emptyList()
namesLoading = true
scope.launch {
try {
namesList = withContext(Dispatchers.IO) { Wc.doneNames(p.id) }
} catch (e: Exception) {
namesList = p.doneNames
}
try {
val cs = withContext(Dispatchers.IO) { Wc.comments(p.id) }
doneHandins = cs.filter { it.fileUrl != null && it.body.trim().lowercase().startsWith("handed in") }
} catch (e: Exception) {
doneHandins = emptyList()
}
namesLoading = false
}
},
onVote = { choice -> act { Wc.vote(p.id, choice, p.myVote == choice) } },
canPin = canPinPosts,
onPin = { act { Wc.setPinned(p.id, !p.pinned) } }
)
)
}
if (shown.isEmpty() && boardPending.isEmpty()) {
item {
Column(
modifier = Modifier.fillMaxWidth().padding(28.dp),
horizontalAlignment = Alignment.CenterHorizontally
) {
Text(
when {
savedOnly -> if (savedIds.isEmpty()) "No posts saved yet. Tap Save on a post to keep it." else "No saved posts on this board."
posts.isEmpty() -> "Nothing on this board yet."
else -> if (tagFilter != null) "No posts with tag \"" + tagFilter + "\"" else "No posts match \"" + query.trim() + "\""
},
color = pal.dim, fontSize = 13.sp
)
}
}
}
}
}
}
if (undoVisible && undoPost != null) {
Row(
modifier = Modifier
.align(Alignment.BottomCenter)
.padding(16.dp)
.background(pal.strongBg, RoundedCornerShape(14.dp))
.border(1.dp, pal.line, RoundedCornerShape(14.dp))
.padding(horizontal = 14.dp, vertical = 10.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text("Post deleted", color = pal.txt, fontSize = 13.sp)
Spacer(Modifier.width(14.dp))
Text(
"Undo",
color = pal.accentText,
fontSize = 13.sp,
fontWeight = FontWeight.Bold,
modifier = Modifier.clickable {
undoVisible = false
val p = undoPost
undoPost = null
if (p != null) {
scope.launch {
try {
withContext(Dispatchers.IO) {
Wc.post(m, p.board, p.body, p.tag, p.due, p.dueTime, p.poll, p.fileUrl, p.fileName)
}
refresh()
} catch (e: Exception) {
note = "Couldn't restore"
}
}
}
}
)
}
}
}
}
val cm = openComments
if (cm != null) {
CommentsSheet2(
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
},
onVoice = { vf ->
scope.launch {
try {
val url = withContext(Dispatchers.IO) { Wc.uploadAttachment(vf.bytes, vf.name, vf.mime, m.klass) }
withContext(Dispatchers.IO) { Wc.addComment(cm.id, m.name, "voice note", url, vf.name) }
comments = withContext(Dispatchers.IO) { Wc.comments(cm.id) }
} catch (e: Exception) {
note = "Could not send voice note: " + e.message
}
}
}
)
}
val nt = namesTitle
if (nt != null) {
if (namesIsDone) {
DoneSheet(
pal = pal, scale = scale,
title = nt, names = namesList, loading = namesLoading,
handins = doneHandins,
onClose = { namesTitle = null }
)
} else {
NamesSheet(
pal = pal, scale = scale,
title = nt, names = namesList, loading = namesLoading,
onClose = { namesTitle = null }
)
}
}
if (showBirthdayPrompt && member != null) {
BirthdayPickerSheet(
pal = pal,
title = "Add your birthday",
initial = null,
showSkip = true,
onSave = { date ->
showBirthdayPrompt = false
member = member?.copy(birthday = date)
scope.launch {
try {
withContext(Dispatchers.IO) { Wc.setMyBirthday(date) }
} catch (e: Exception) {
}
}
},
onSkip = { showBirthdayPrompt = false },
onClose = { showBirthdayPrompt = false }
)
}
if (showComposer) {
val composerTarget = if (board == "due" || board == "calendar") "general" else board
ComposerV2(
pal = pal,
klass = m.klass,
busy = composerBusy,
error = composerError,
editing = editingPost != null,
initialBody = editingPost?.body ?: composerDraft?.body ?: "",
initialTag = editingPost?.tag ?: composerDraft?.tag,
initialDueDate = editingPost?.due ?: composerDraft?.due,
initialDueTime = editingPost?.dueTime ?: composerDraft?.time,
bridge = composerBridge,
onClose = {
if (!composerBusy) {
val b = composerBridge
val text = b?.body ?: ""
if (editingPost == null && text.trim().isNotEmpty()) {
writeComposerDraft(prefs, composerTarget, text, b?.tag, b?.dueDate, b?.dueTime)
composerDraft = ComposerDraft(text, b?.tag, b?.dueDate, b?.dueTime)
} else if (editingPost == null) {
clearComposerDraft(prefs, composerTarget)
composerDraft = null
}
showComposer = false
composerError = null
editingPost = null
}
},
onSend = { text, tag, dueDate, dueTime, poll, attachment ->
if (text.isNotEmpty() && !composerBusy) {
val editing = editingPost
val target = composerTarget
composerBusy = true
composerError = null
scope.launch {
try {
if (editing != null) {
withContext(Dispatchers.IO) {
Wc.editPost(editing.id, text, tag, dueDate, dueTime)
}
} else {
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
clearComposerDraft(prefs, target)
composerDraft = null
}
editingPost = null
showComposer = false
refresh()
} catch (e: Exception) {
if (editing == null && isOfflineError(e)) {
addPending(target, text, tag, dueDate, dueTime, poll, attachment)
clearComposerDraft(prefs, target)
composerDraft = null
editingPost = null
showComposer = false
composerError = null
offlineNote = "No connection \u00b7 saved, sending when you're back online"
} else {
composerError = (if (editing != null) "Could not save: " else "Could not post: ") + e.message
}
}
composerBusy = false
}
}
}
)
}
if (showSettings) {
val alerts = AlertsPrefs(
dueReminders = dueReminders,
onDueReminders = { on ->
dueReminders = on
prefs.edit().putBoolean("due_reminders", on).apply()
DueReminders.setEnabled(appCtx, on)
if (on) {
askNotifOnce()
scope.launch {
try {
withContext(Dispatchers.IO) { DueReminders.rescheduleAll(appCtx, posts) }
} catch (e: Exception) {
}
}
} else {
scope.launch {
try {
withContext(Dispatchers.IO) { DueReminders.cancelAll(appCtx) }
} catch (e: Exception) {
}
}
}
},
newPostAlerts = newPostAlerts,
onNewPostAlerts = { on ->
newPostAlerts = on
NewPostAlerts.setEnabled(appCtx, on)
if (on) askNotifOnce()
},
newPostInterval = newPostInterval,
onNewPostInterval = { mins ->
newPostInterval = mins
NewPostAlerts.setIntervalMin(appCtx, mins)
},
quietEnabled = quietEnabled,
onQuietEnabled = { on ->
quietEnabled = on
QuietHours.setEnabled(appCtx, on)
},
quietFrom = quietFrom,
onQuietFrom = {
quietFrom = it
QuietHours.setFromHour(appCtx, it)
},
quietTo = quietTo,
onQuietTo = {
quietTo = it
QuietHours.setToHour(appCtx, it)
}
)
SettingsSheetB(
pal = pal,
member = m,
roles = roles,
look = look,
alerts = alerts,
onMemberUpdate = { updated ->
val prev = member
member = updated
if (prev != null && updated.klass != prev.klass) load(updated, board)
},
onShowTour = {
showSettings = false
prefs.edit().putBoolean("tour_seen", false).apply()
tourStep = 0
},
onClose = { showSettings = false },
onSignOut = {
showSettings = false
NewPostAlerts.cancel(appCtx)
prefs.edit().putBoolean("signed_out", true).remove("member_class").remove("member_name").apply()
val cacheKeys = prefs.all.keys.filter { it.startsWith("posts_cache_") }
if (cacheKeys.isNotEmpty()) {
val ed = prefs.edit()
for (k in cacheKeys) ed.remove(k)
ed.apply()
}
PendingStore.clear(appCtx)
pendingPosts = emptyList()
val draftKeys = prefs.all.keys.filter { it.startsWith("draft_") }
if (draftKeys.isNotEmpty()) {
val ed = prefs.edit()
for (k in draftKeys) ed.remove(k)
ed.apply()
}
DueWidgetCache.clearAll(appCtx)
DueWidget.refresh(appCtx)
composerDraft = null
composerBridge = null
birthdayNames = emptyList()
offlineNote = null
showAdmin = false
openComments = null
showComposer = false
composerBusy = false
composerError = null
posts = emptyList()
board = "announcements"
query = ""
tagFilter = null
sortMode = 0
editingPost = null
undoPost = null
undoVisible = false
showBirthdayPrompt = false
namesTitle = null
namesIsDone = false
doneHandins = emptyList()
showStudy = false
showSubjects = false
subjectStart = null
subjectsUnread = 0
openMember = null
classMembers = emptyList()
classPoints = 0
savedOnly = false
savedFetched = emptyList()
newIds = emptySet()
boardDots = emptySet()
tourStep = -1
secret = ""
note = null
roles = emptyList()
member = null
signupMode = false
suName = ""
suClass = CLASSES.first()
suPass = ""
suKey = ""
suBday = null
recoveryName = ""
recoveryCode = null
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
if (showStudy) {
StudyHubScreen(
pal = pal, scale = scale,
klass = m.klass,
onClose = { showStudy = false; studyTick = studyTick + 1 }
)
}
if (showSubjects) {
DmInboxScreen(
pal = pal, scale = scale,
me = m,
initialOpen = subjectStart,
onClose = { showSubjects = false; subjectStart = null }
)
}
val om = openMember
if (om != null) {
MemberSheet(
pal = pal, scale = scale,
name = om,
member = classMembers.firstOrNull { it.name == om },
recent = posts.filter { it.author == om }.take(8),
onClose = { openMember = null },
myKlass = m.klass,
onMessageAbout = { subj ->
openMember = null
subjectStart = subj
showSubjects = true
}
)
}
if (tourStep >= 0) {
val tourCards = listOf(
TourCard(
"The boards",
"The pills under the header switch boards: Announcements, Homework, Matches, Lost & found and General. Due gathers every post with a due date."
),
TourCard(
"Posting",
"Tap Post at the top right. The two pills under the box set a tag and a due date, and the \u22ef button adds a poll or a file."
),
TourCard(
"Reactions and replies",
"Tap an emoji to react, Comments to read and reply, I did it to tick off homework (I'm in on Announcements), Share to send a post to another app."
),
TourCard(
"Admin",
if (canManage(m, roles)) "The Admin button at the top opens People, Reports and Roles for your class."
else "If you are made a helper, sub-admin or admin, an Admin button appears at the top for people, reports and roles."
),
TourCard(
"Settings",
"The gear opens Settings: Look for theme, accent, text size and accessibility, Profile to change your name, and Account to claim admin with a code or sign out."
)
)
TourOverlay(
pal = pal,
cards = tourCards,
step = tourStep,
onStep = { tourStep = it },
onDone = {
prefs.edit().putBoolean("tour_seen", true).apply()
tourStep = -1
}
)
}
}
@Composable
fun DueCalendarBox(
pal: WcPalette,
year: Int,
month: Int,
selected: String?,
onPrev: () -> Unit,
onNext: () -> Unit,
onPick: (Int) -> Unit,
onCancel: () -> Unit
) {
val today = Calendar.getInstance()
val cal = Calendar.getInstance()
cal.set(year, month, 1)
val title = SimpleDateFormat("MMMM yyyy", Locale.UK).format(cal.time)
val offset = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
val weeks = (offset + days + 6) / 7
val headers = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
Box(
modifier = Modifier
.fillMaxSize()
.background(Color(0x99000000))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) { onCancel() },
contentAlignment = Alignment.Center
) {
Column(
modifier = Modifier
.fillMaxWidth()
.padding(horizontal = 16.dp)
.background(pal.sheet, RoundedCornerShape(20.dp))
.border(1.dp, pal.line, RoundedCornerShape(20.dp))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) {}
.padding(16.dp)
) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically
) {
Box(
modifier = Modifier
.size(34.dp)
.background(pal.chipBg, RoundedCornerShape(10.dp))
.border(1.dp, pal.line, RoundedCornerShape(10.dp))
.clickable { onPrev() },
contentAlignment = Alignment.Center
) { Text("\u2039", color = pal.txt, fontSize = 18.sp) }
Text(
title,
color = pal.txt,
fontSize = 14.5.sp,
fontWeight = FontWeight.SemiBold,
textAlign = TextAlign.Center,
modifier = Modifier.weight(1f)
)
Box(
modifier = Modifier
.size(34.dp)
.background(pal.chipBg, RoundedCornerShape(10.dp))
.border(1.dp, pal.line, RoundedCornerShape(10.dp))
.clickable { onNext() },
contentAlignment = Alignment.Center
) { Text("\u203A", color = pal.txt, fontSize = 18.sp) }
}
Spacer(Modifier.height(10.dp))
Row(modifier = Modifier.fillMaxWidth()) {
headers.forEach { h ->
Text(
h,
color = pal.dim,
fontSize = 11.sp,
textAlign = TextAlign.Center,
modifier = Modifier.weight(1f)
)
}
}
Spacer(Modifier.height(6.dp))
for (w in 0 until weeks) {
Row(modifier = Modifier.fillMaxWidth()) {
for (dow in 0 until 7) {
val cell = w * 7 + dow
val day = cell - offset + 1
Box(
modifier = Modifier
.weight(1f)
.height(38.dp),
contentAlignment = Alignment.Center
) {
if (day in 1..days) {
val stamp = year.toString() + "-" + padded(month + 1) + "-" + padded(day)
val isSel = selected == stamp
val isToday = today.get(Calendar.YEAR) == year &&
today.get(Calendar.MONTH) == month &&
today.get(Calendar.DAY_OF_MONTH) == day
val bg = if (isSel) pal.accent else Color.Transparent
val border = when {
isSel -> pal.accent
isToday -> pal.accent.copy(alpha = 0.8f)
else -> Color.Transparent
}
Box(
modifier = Modifier
.size(34.dp)
.background(bg, CircleShape)
.border(1.dp, border, CircleShape)
.clickable { onPick(day) },
contentAlignment = Alignment.Center
) {
Text(
day.toString(),
color = when {
isSel -> pal.onAccent
isToday -> pal.accentText
else -> pal.txt
},
fontSize = 12.5.sp,
fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Normal
)
} // day text
} // day circle
} // day box
} // day cell
} // day loop
} // week loop
Spacer(Modifier.height(8.dp))
Box(
modifier = Modifier
.fillMaxWidth()
.clickable { onCancel() }
.padding(8.dp),
contentAlignment = Alignment.Center
) { Text("Cancel", color = pal.dim, fontSize = 13.sp) }
}
}
}
@Composable
fun StepBtn(pal: WcPalette, label: String, onClick: () -> Unit) {
Box(
modifier = Modifier
.size(32.dp)
.background(pal.chipBg, CircleShape)
.border(1.dp, pal.line, CircleShape)
.clickable { onClick() },
contentAlignment = Alignment.Center
) { Text(label, color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}
@Composable
fun TimeChoiceBox(
pal: WcPalette,
hour: Int,
minute: Int,
onHour: (Int) -> Unit,
onMinute: (Int) -> Unit,
onCancel: () -> Unit,
onOk: () -> Unit
) {
Box(
modifier = Modifier
.fillMaxSize()
.background(Color(0x99000000))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) { onCancel() },
contentAlignment = Alignment.Center
) {
Column(
modifier = Modifier
.fillMaxWidth()
.padding(horizontal = 24.dp)
.background(pal.sheet, RoundedCornerShape(20.dp))
.border(1.dp, pal.line, RoundedCornerShape(20.dp))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) {}
.padding(18.dp)
) {
Text("Due time", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(12.dp))
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.spacedBy(12.dp)
) {
Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
Text("Hour", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
StepBtn(pal, "\u2212") { onHour((hour + 23) % 24) }
Text(padded(hour), color = pal.txt, fontSize = 20.sp, fontWeight = FontWeight.Bold)
StepBtn(pal, "+") { onHour((hour + 1) % 24) }
}
}
Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
Text("Minute", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
StepBtn(pal, "\u2212") { onMinute((minute + 55) % 60) }
Text(padded(minute), color = pal.txt, fontSize = 20.sp, fontWeight = FontWeight.Bold)
StepBtn(pal, "+") { onMinute((minute + 5) % 60) }
}
}
}
Spacer(Modifier.height(14.dp))
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
Box(
modifier = Modifier
.weight(1f)
.background(pal.strongBg, RoundedCornerShape(14.dp))
.border(1.dp, pal.line, RoundedCornerShape(14.dp))
.clickable { onCancel() }
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) { Text("Back", color = pal.txt, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold) }
Box(
modifier = Modifier
.weight(1f)
.background(pal.accent, RoundedCornerShape(14.dp))
.clickable { onOk() }
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) { Text("Set time", color = pal.onAccent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
}
}
}
}
@Composable
fun RgbPicker(
pal: WcPalette,
title: String,
r: Int, g: Int, b: Int,
onR: (Int) -> Unit, onG: (Int) -> Unit, onB: (Int) -> Unit,
onReset: (() -> Unit)? = null
) {
Column {
Row(verticalAlignment = Alignment.CenterVertically) {
Box(
modifier = Modifier
.size(28.dp)
.background(Color(r / 255f, g / 255f, b / 255f, 1f), RoundedCornerShape(8.dp))
.border(1.dp, pal.outline, RoundedCornerShape(8.dp))
)
Spacer(Modifier.width(8.dp))
Text(title, color = pal.dim, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
Text(
String.format(Locale.UK, "#%02X%02X%02X", r, g, b),
color = pal.txt,
fontSize = 11.5.sp,
fontWeight = FontWeight.SemiBold
)
if (onReset != null) {
Spacer(Modifier.width(6.dp))
Text(
"Reset",
color = pal.accentText,
fontSize = 11.5.sp,
modifier = Modifier.clickable { onReset() }.padding(4.dp)
)
}
}
Spacer(Modifier.height(2.dp))
Row(verticalAlignment = Alignment.CenterVertically) {
Text("R", color = pal.dim, fontSize = 11.sp, modifier = Modifier.width(14.dp))
Slider(
value = r.toFloat(),
onValueChange = { onR(it.roundToInt().coerceIn(0, 255)) },
valueRange = 0f..255f,
colors = SliderDefaults.colors(
thumbColor = Color(1f, g / 255f, b / 255f, 1f),
activeTrackColor = pal.accent,
inactiveTrackColor = pal.line
),
modifier = Modifier.weight(1f)
)
Text(r.toString(), color = pal.dim, fontSize = 10.5.sp, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
}
Row(verticalAlignment = Alignment.CenterVertically) {
Text("G", color = pal.dim, fontSize = 11.sp, modifier = Modifier.width(14.dp))
Slider(
value = g.toFloat(),
onValueChange = { onG(it.roundToInt().coerceIn(0, 255)) },
valueRange = 0f..255f,
colors = SliderDefaults.colors(
thumbColor = Color(r / 255f, 1f, b / 255f, 1f),
activeTrackColor = pal.accent,
inactiveTrackColor = pal.line
),
modifier = Modifier.weight(1f)
)
Text(g.toString(), color = pal.dim, fontSize = 10.5.sp, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
}
Row(verticalAlignment = Alignment.CenterVertically) {
Text("B", color = pal.dim, fontSize = 11.sp, modifier = Modifier.width(14.dp))
Slider(
value = b.toFloat(),
onValueChange = { onB(it.roundToInt().coerceIn(0, 255)) },
valueRange = 0f..255f,
colors = SliderDefaults.colors(
thumbColor = Color(r / 255f, g / 255f, 1f, 1f),
activeTrackColor = pal.accent,
inactiveTrackColor = pal.line
),
modifier = Modifier.weight(1f)
)
Text(b.toString(), color = pal.dim, fontSize = 10.5.sp, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
}
}
}
@Composable
fun RoleDetailSheet(
pal: WcPalette,
scale: Float,
role: Role,
editRoles: Boolean,
existingNames: List<String>,
busy: Boolean,
error: String?,
onClose: () -> Unit,
onSave: (String, Map<String, Boolean>, String?) -> Unit
) {
var name by remember(role.name) { mutableStateOf(role.name) }
var klass by remember(role.name) { mutableStateOf(role.klass) }
var perms by remember(role.name) { mutableStateOf(role.perms) }
var localError by remember(role.name) { mutableStateOf<String?>(null) }
BackHandler { if (!busy) onClose() }
Box(
modifier = Modifier
.fillMaxSize()
.background(Color(0x99000000))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) { if (!busy) onClose() }
) {
Column(
modifier = Modifier
.align(Alignment.BottomCenter)
.fillMaxWidth()
.heightIn(max = 620.dp)
.background(pal.sheet, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
.border(1.dp, pal.line, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) {}
.verticalScroll(rememberScrollState())
.padding(18.dp)
) {
Row(verticalAlignment = Alignment.CenterVertically) {
Text(
if (editRoles) "Edit " + roleName(role.name) else roleName(role.name),
color = pal.txt,
fontSize = 16.sp,
fontWeight = FontWeight.Bold,
modifier = Modifier.weight(1f)
)
Box(
modifier = Modifier
.background(pal.strongBg, RoundedCornerShape(12.dp))
.border(1.dp, pal.line, RoundedCornerShape(12.dp))
.clickable(enabled = !busy) { onClose() }
.padding(horizontal = 10.dp, vertical = 6.dp)
) { Text("Back", color = pal.txt, fontSize = 12.5.sp) }
}
Spacer(Modifier.height(10.dp))
if (editRoles) {
Text("Name", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(4.dp))
OutlinedTextField(
value = name,
onValueChange = { name = it.take(18); localError = null },
singleLine = true,
enabled = !busy,
modifier = Modifier.fillMaxWidth(),
shape = RoundedCornerShape(12.dp),
colors = outlinedColors(pal)
)
Spacer(Modifier.height(10.dp))
Text("Which class", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
Chip(
pal = pal,
text = "All classes",
on = klass == null,
onClick = { if (!busy) klass = null }
)
CLASSES.forEach { c ->
Chip(
pal = pal,
text = c,
on = klass == c,
onClick = { if (!busy) klass = c }
)
}
}
Spacer(Modifier.height(12.dp))
PERMS.forEach { p ->
ToggleRow(
pal = pal,
title = p.label,
checked = perms[p.key] == true,
onChange = { on ->
if (!busy) {
val next = HashMap<String, Boolean>()
perms.forEach { (k, v) -> if (v) next[k] = true }
if (on) next[p.key] = true else next.remove(p.key)
perms = next
}
},
subtitle = p.desc
)
}
} else {
Text("Which class", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(2.dp))
Text(
if (klass == null) "all classes" else klass + " only",
color = pal.txt,
fontSize = 13.sp
)
Spacer(Modifier.height(10.dp))
Text("What it can do", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(2.dp))
Text(permSummary(perms), color = pal.txt, fontSize = 13.sp)
}
val err = localError ?: error
if (err != null) {
Spacer(Modifier.height(8.dp))
Text(err, color = pal.danger, fontSize = 12.5.sp)
}
if (busy) {
Spacer(Modifier.height(6.dp))
Text("Saving\u2026", color = pal.dim, fontSize = 12.sp)
}
if (editRoles) {
Spacer(Modifier.height(12.dp))
Button(
onClick = {
val clean = name.trim().lowercase()
val bad = when {
clean.isEmpty() -> "Give it a name"
clean.any { it.isWhitespace() } -> "One word, no spaces"
clean != role.name && existingNames.contains(clean) -> "That role already exists"
else -> null
}
if (bad != null) {
localError = bad
} else {
localError = null
onSave(clean, perms, klass)
}
},
enabled = !busy,
modifier = Modifier.fillMaxWidth().height(46.dp),
shape = RoundedCornerShape(14.dp),
colors = ButtonDefaults.buttonColors(
containerColor = pal.accent,
contentColor = pal.onAccent
)
) { Text(if (busy) "Saving\u2026" else "Save the role", fontWeight = FontWeight.Bold) }
}
Spacer(Modifier.height(6.dp))
Box(
modifier = Modifier.fillMaxWidth()
.clickable(enabled = !busy) { onClose() }
.padding(8.dp),
contentAlignment = Alignment.Center
) { Text("Back to roles", color = pal.dim, fontSize = 13.sp) }
}
}
}

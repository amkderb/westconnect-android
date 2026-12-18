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
underlineLinks: Boolean = false, lessMotion: Boolean = false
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
val base = customBg?.let { Color(it) } ?: Color(0xFF080A10)
WcPalette(
dark = true,
bg = base,
cardSolid = if (customBg != null) mixColor(base, Color(1f, 1f, 1f, 1f), 0.06f) else Color(0xFF101522),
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
pageTop = if (customBg != null) mixColor(base, Color(1f, 1f, 1f, 1f), 0.04f) else Color(0xFF0E1426),
sheetBg = if (customBg != null) mixColor(base, Color(1f, 1f, 1f, 1f), 0.025f) else Color(0xFF0D111A)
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
Wc.attach(applicationContext)
setContent {
val ctx = LocalContext.current
val prefs = remember { ctx.getSharedPreferences("westconnect_prefs", Context.MODE_PRIVATE) }
val configuration = LocalConfiguration.current
val systemDark = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
var theme by remember { mutableStateOf(prefs.getString("theme", "dark") ?: "dark") }
var accent by remember { mutableStateOf(prefs.getString("accent", "blue") ?: "blue") }
var textSize by remember { mutableStateOf(prefs.getString("text_size", "normal") ?: "normal") }
var bold by remember { mutableStateOf(prefs.getBoolean("bold_text", false)) }
var bigButtons by remember { mutableStateOf(prefs.getBoolean("big_buttons", false)) }
var highContrast by remember { mutableStateOf(prefs.getBoolean("high_contrast", false)) }
var refreshOnResume by remember { mutableStateOf(prefs.getBoolean("refresh_on_resume", true)) }
var customAccent by remember { mutableStateOf<Int?>(if (prefs.contains("custom_accent")) prefs.getInt("custom_accent", 0) else null) }
var customBg by remember { mutableStateOf<Int?>(if (prefs.contains("custom_bg")) prefs.getInt("custom_bg", 0) else null) }
var typeface by remember { mutableStateOf(prefs.getString("typeface", "sans") ?: "sans") }
var underlineLinks by remember { mutableStateOf(prefs.getBoolean("underline_links", false)) }
var flatBackground by remember { mutableStateOf(prefs.getBoolean("flat_background", false)) }
var lessMotion by remember { mutableStateOf(prefs.getBoolean("less_motion", false)) }
var pureBlack by remember { mutableStateOf(prefs.getBoolean("pure_black", false)) }
val useDark = when (theme) {
"light" -> false
"system" -> systemDark
else -> true
}
val pal = remember(useDark, accent, highContrast, bold, bigButtons, customAccent, customBg, typeface, underlineLinks, flatBackground, lessMotion, pureBlack) {
val basePal = paletteFor(
if (useDark) "dark" else "light", accent, highContrast,
customAccent = customAccent,
customBg = customBg,
typeface = typeface,
flatBackground = flatBackground,
underlineLinks = underlineLinks,
lessMotion = lessMotion
).copy(bold = bold, bigButtons = bigButtons, highContrast = highContrast)
if (useDark && pureBlack) basePal.copy(
bg = Color(0xFF000000), pageTop = Color(0xFF000000),
cardSolid = Color(0xFF0B0B0B), sheetBg = Color(0xFF0B0B0B), flatBackground = true
) else basePal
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
App(
pal = pal, scale = scale,
theme = theme, accent = accent, textSize = textSize,
bold = bold, bigButtons = bigButtons, highContrast = highContrast,
refreshOnResume = refreshOnResume, resumeTick = resumeTick,
customAccent = customAccent, customBg = customBg,
typeface = typeface, underlineLinks = underlineLinks,
flatBackground = flatBackground, lessMotion = lessMotion,
pureBlack = pureBlack, onPureBlack = { pureBlack = it; prefs.edit().putBoolean("pure_black", it).apply() },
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
onLessMotion = { lessMotion = it; prefs.edit().putBoolean("less_motion", it).apply() }
) // App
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(
pal: WcPalette, scale: Float,
theme: String, accent: String, textSize: String,
bold: Boolean, bigButtons: Boolean, highContrast: Boolean,
refreshOnResume: Boolean, resumeTick: Int,
customAccent: Int?, customBg: Int?,
typeface: String, underlineLinks: Boolean, flatBackground: Boolean, lessMotion: Boolean,
pureBlack: Boolean,
onTheme: (String) -> Unit, onAccent: (String) -> Unit, onTextSize: (String) -> Unit,
onPureBlack: (Boolean) -> Unit,
onBold: (Boolean) -> Unit, onBigButtons: (Boolean) -> Unit,
onHighContrast: (Boolean) -> Unit, onRefreshOnResume: (Boolean) -> Unit,
onCustomAccent: (Int?) -> Unit, onCustomBg: (Int?) -> Unit, onTypeface: (String) -> Unit,
onUnderlineLinks: (Boolean) -> Unit, onFlatBackground: (Boolean) -> Unit, onLessMotion: (Boolean) -> Unit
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
var savedIds by remember { mutableStateOf(prefs.getStringSet("saved_posts", emptySet<String>())?.toSet() ?: emptySet<String>()) }
var savedOnly by remember { mutableStateOf(false) }
var savedFetched by remember { mutableStateOf<List<Post>>(emptyList()) }
var newIds by remember { mutableStateOf<Set<String>>(emptySet()) }
var boardDots by remember { mutableStateOf<Set<String>>(emptySet()) }
var dueReminders by remember { mutableStateOf(prefs.getBoolean("due_reminders", true)) }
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
var pendingList by remember { mutableStateOf<List<PendingPost>>(emptyList()) }
var birthdayNames by remember { mutableStateOf<List<String>>(emptyList()) }
val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
prefs.edit().putBoolean("notif_asked", true).apply()
}
fun askNotifOnce() {
try {
if (Build.VERSION.SDK_INT >= 33) {
val granted = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
if (!granted && !prefs.getBoolean("notif_asked", false)) {
prefs.edit().putBoolean("notif_asked", true).apply()
notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
}
}
} catch (e: Exception) {
}
}
fun maybeShowTour() {
if (!prefs.getBoolean("tour_seen", false)) tourStep = 0
}
fun load(m: Member, b: String) {
val cacheKey = "posts_cache_" + m.klass + "_" + b
val cacheTimeKey = "posts_cache_time_" + m.klass + "_" + b
scope.launch {
try {
val loaded = withContext(Dispatchers.IO) { Wc.posts(m.klass, b) }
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
try {
WidgetDue.update(appCtx, loaded)
} catch (we: Exception) {
}
try {
birthdayNames = withContext(Dispatchers.IO) { Wc.birthdaysToday(m.klass) }
} catch (be: Exception) {
birthdayNames = emptyList()
}
val markerKey = "seen_board_" + b
val old = prefs.getString(markerKey, null)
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
if (p.board != b && p.board != "due" && p.created.isNotEmpty()) {
val seen = prefs.getString("seen_board_" + p.board, null)
if (seen != null && p.created > seen) dots.add(p.board)
}
}
boardDots = dots
if (DueReminders.isEnabled(appCtx)) {
withContext(Dispatchers.IO) { DueReminders.rescheduleAll(appCtx, loaded) }
}
try {
pendingList = withContext(Dispatchers.IO) { PendingPosts.all(appCtx) }.filter { it.klass == m.klass }
if (pendingList.isNotEmpty()) {
val sentCount = withContext(Dispatchers.IO) { PendingPosts.flush(appCtx, m.klass, m) }
pendingList = withContext(Dispatchers.IO) { PendingPosts.all(appCtx) }.filter { it.klass == m.klass }
if (sentCount > 0) load(m, b)
}
} catch (pe: Exception) {
}
} catch (e: Exception) {
try {
pendingList = PendingPosts.all(appCtx).filter { it.klass == m.klass }
} catch (pe2: Exception) {
}
val cachedRaw = try { prefs.getString(cacheKey, null) } catch (ce: Exception) { null }
val cached = if (cachedRaw != null) Wc.postsFromJson(cachedRaw) else emptyList()
if (cached.isNotEmpty()) {
posts = cached
newIds = emptySet()
val savedAt = try { prefs.getLong(cacheTimeKey, 0L) } catch (ce: Exception) { 0L }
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
prefs.edit().putString("member_class", who.klass).putString("member_name", who.name).apply()
Wc.persistSession(appCtx)
NewPostAlerts.onSignedIn(appCtx)
}
}
LaunchedEffect(resumeTick) {
if (resumeTick > 0 && refreshOnResume) {
val who = member
if (who != null) load(who, board)
}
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
member = row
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
name = suName, onName = { suName = it },
klass = suClass, onClass = { suClass = it },
password = suPass, onPassword = { suPass = it },
passcode = suKey, onPasscode = { suKey = it },
birthday = suBday, onBirthday = { suBday = it },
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
member = row
if (row.birthday.isNullOrBlank() && !prefs.getBoolean("birthday_asked", false)) {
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
.clickable { composerError = null; editingPost = null; showComposer = true }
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
val stamp = nowMarker()
val ed = prefs.edit()
BOARDS.forEach { bd -> ed.putString("seen_board_" + bd.first, stamp) }
ed.apply()
newIds = emptySet()
boardDots = emptySet()
}
.padding(horizontal = 14.dp, vertical = 8.dp)
) {
Text("Mark all read", color = pal.dim, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
}
}
Spacer(Modifier.height(10.dp))
if (birthdayNames.isNotEmpty()) {
Box(
modifier = Modifier
.fillMaxWidth()
.padding(horizontal = 16.dp)
.background(pal.accent.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
.border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
.padding(horizontal = 12.dp, vertical = 8.dp)
) {
Text(
"\uD83C\uDF82 Happy birthday, " + birthdayNames.joinToString(" and ") + "!",
color = pal.accentText,
fontSize = 12.5.sp,
fontWeight = FontWeight.SemiBold
)
}
Spacer(Modifier.height(8.dp))
}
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
if (board == "due") p.due != null else p.board == board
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
val pendingTarget = if (board == "due") "general" else board
val pendingHere = if (savedOnly) emptyList<PendingPost>() else pendingList.filter { it.board == pendingTarget }
Box(modifier = Modifier.fillMaxSize()) {
PullToRefreshBox(
isRefreshing = refreshing,
onRefresh = { refreshing = true; refresh() },
modifier = Modifier.fillMaxSize()
) {
LazyColumn(
modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
) {
items(pendingHere) { pp ->
PendingCard(pal = pal, scale = scale, p = pp)
}
items(shown) { p ->
PostCard2(
pal = pal, scale = scale,
p = p, me = m,
isNew = p.id in newIds,
saved = p.id in savedIds,
onSave = {
val next = savedIds.toMutableSet()
if (p.id in next) next.remove(p.id) else next.add(p.id)
savedIds = next
prefs.edit().putStringSet("saved_posts", next).apply()
},
onReact = { emoji -> act { Wc.setReaction(p.id, emoji, p.myReaction == emoji) } },
onDone = {
if (!p.myDone) DueReminders.cancel(appCtx, p.id)
act { Wc.setDone(p.id, m.name, p.myDone) }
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
editingPost = p
showComposer = true
},
onShowReactions = { emoji ->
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
namesTitle = if (p.board == "announcements") "I'm in" else "I did it"
namesList = emptyList()
namesLoading = true
scope.launch {
try {
namesList = withContext(Dispatchers.IO) { Wc.doneNames(p.id) }
} catch (e: Exception) {
namesList = p.doneNames
}
namesLoading = false
}
},
onVote = { choice -> act { Wc.vote(p.id, choice, p.myVote == choice) } },
canPin = canPinPosts,
onPin = { act { Wc.setPinned(p.id, !p.pinned) } }
)
}
if (shown.isEmpty() && pendingHere.isEmpty()) {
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
val nt = namesTitle
if (nt != null) {
NamesSheet(
pal = pal, scale = scale,
title = nt, names = namesList, loading = namesLoading,
onClose = { namesTitle = null }
)
}
if (showBirthdayPrompt) {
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
val compTarget = if (board == "due") "general" else board
val compDraftKey = Drafts.key(m.klass, compTarget)
val compDraft = if (editingPost == null) Drafts.load(appCtx, compDraftKey) else null
Composer5(
pal = pal,
klass = m.klass,
busy = composerBusy,
error = composerError,
editing = editingPost != null,
initialBody = editingPost?.body ?: (compDraft?.body ?: ""),
initialTag = editingPost?.tag ?: compDraft?.tag,
initialDueDate = editingPost?.due ?: compDraft?.dueDate,
initialDueTime = editingPost?.dueTime ?: compDraft?.dueTime,
onDraftChange = { db, dt, dd, dtm ->
if (editingPost == null) Drafts.save(appCtx, compDraftKey, db, dt, dd, dtm)
},
onDiscardDraft = { Drafts.clear(appCtx, compDraftKey) },
onClose = {
if (!composerBusy) {
showComposer = false
composerError = null
editingPost = null
}
},
onSend = { text, tag, dueDate, dueTime, poll, attachment ->
if (text.isNotEmpty() && !composerBusy) {
val editing = editingPost
val target = compTarget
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
Drafts.clear(appCtx, Drafts.key(m.klass, target))
}
editingPost = null
showComposer = false
refresh()
} catch (e: Exception) {
if (editing == null && attachment == null && PendingPosts.isOfflineError(e)) {
val pp = PendingPost(
localId = java.util.UUID.randomUUID().toString(),
klass = m.klass, board = target, body = text,
tag = tag, dueDate = dueDate, dueTime = dueTime,
poll = poll, fileUrl = null, fileName = null
)
PendingPosts.add(appCtx, pp)
Drafts.clear(appCtx, Drafts.key(m.klass, target))
pendingList = pendingList + pp
editingPost = null
showComposer = false
composerError = null
} else if (editing == null && attachment != null && PendingPosts.isOfflineError(e)) {
composerError = "You're offline. Try again when you're back online - files can't wait in the queue."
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
SettingsSheet(
pal = pal,
member = m,
roles = roles,
theme = theme, accent = accent, textSize = textSize,
onTheme = onTheme, onAccent = onAccent, onTextSize = onTextSize,
bold = bold, onBold = onBold,
bigButtons = bigButtons, onBigButtons = onBigButtons,
highContrast = highContrast, onHighContrast = onHighContrast,
refreshOnResume = refreshOnResume, onRefreshOnResume = onRefreshOnResume,
customAccent = customAccent, customBg = customBg,
typeface = typeface, underlineLinks = underlineLinks,
flatBackground = flatBackground, lessMotion = lessMotion,
pureBlack = pureBlack, onPureBlack = onPureBlack,
onCustomAccent = onCustomAccent, onCustomBg = onCustomBg,
onTypeface = onTypeface, onUnderlineLinks = onUnderlineLinks,
onFlatBackground = onFlatBackground, onLessMotion = onLessMotion,
onMemberUpdate = { updated ->
val prev = member
member = updated
if (prev != null && updated.klass != prev.klass) load(updated, board)
},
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
onShowTour = {
showSettings = false
prefs.edit().putBoolean("tour_seen", false).apply()
tourStep = 0
},
onClose = { showSettings = false },
onSignOut = {
showSettings = false
NewPostAlerts.cancel(appCtx)
Wc.clearSession(appCtx)
prefs.edit().remove("member_class").remove("member_name").apply()
PendingPosts.clearAll(appCtx)
val cacheKeys = prefs.all.keys.filter { it.startsWith("posts_cache_") || it.startsWith("draft_") }
if (cacheKeys.isNotEmpty()) {
val ed = prefs.edit()
for (k in cacheKeys) ed.remove(k)
ed.apply()
}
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
savedOnly = false
savedFetched = emptyList()
newIds = emptySet()
boardDots = emptySet()
pendingList = emptyList()
birthdayNames = emptyList()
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
fun SettingsSheet(
pal: WcPalette,
member: Member,
roles: List<Role>,
theme: String, accent: String, textSize: String,
onTheme: (String) -> Unit, onAccent: (String) -> Unit, onTextSize: (String) -> Unit,
bold: Boolean, onBold: (Boolean) -> Unit,
bigButtons: Boolean, onBigButtons: (Boolean) -> Unit,
highContrast: Boolean, onHighContrast: (Boolean) -> Unit,
refreshOnResume: Boolean, onRefreshOnResume: (Boolean) -> Unit,
customAccent: Int?, customBg: Int?,
typeface: String, underlineLinks: Boolean, flatBackground: Boolean, lessMotion: Boolean,
pureBlack: Boolean, onPureBlack: (Boolean) -> Unit,
onCustomAccent: (Int?) -> Unit, onCustomBg: (Int?) -> Unit, onTypeface: (String) -> Unit,
onUnderlineLinks: (Boolean) -> Unit, onFlatBackground: (Boolean) -> Unit, onLessMotion: (Boolean) -> Unit,
onMemberUpdate: (Member) -> Unit,
dueReminders: Boolean,
onDueReminders: (Boolean) -> Unit,
newPostAlerts: Boolean,
onNewPostAlerts: (Boolean) -> Unit,
newPostInterval: Int,
onNewPostInterval: (Int) -> Unit,
onShowTour: () -> Unit,
onClose: () -> Unit, onSignOut: () -> Unit
) {
val ctx = LocalContext.current
val clip = LocalClipboardManager.current
val scope = rememberCoroutineScope()
val prefs = remember { ctx.getSharedPreferences("westconnect_prefs", Context.MODE_PRIVATE) }
var quietOn by remember { mutableStateOf(prefs.getBoolean("quiet_hours_on", false)) }
var quietFrom by remember { mutableStateOf(prefs.getInt("quiet_from", 22)) }
var quietTo by remember { mutableStateOf(prefs.getInt("quiet_to", 6)) }
var tab by remember { mutableStateOf("Profile") }
var copied by remember { mutableStateOf(false) }
var clearedNote by remember { mutableStateOf<String?>(null) }
var editStage by remember { mutableStateOf<String?>(null) }
var nameDraft by remember(member.name) { mutableStateOf(member.name) }
var profileBusy by remember { mutableStateOf(false) }
var profileError by remember { mutableStateOf<String?>(null) }
var showClaim by remember { mutableStateOf(false) }
var claimCode by remember { mutableStateOf("") }
var claimBusy by remember { mutableStateOf(false) }
var claimError by remember { mutableStateOf<String?>(null) }
val canManageMembers = isSuper(member) || canEditRoles(member, roles)
val accentColor = customAccent?.let { Color(it) } ?: accentPair(accent).first
var accR by remember(accentColor) { mutableStateOf((accentColor.red * 255f).roundToInt().coerceIn(0, 255)) }
var accG by remember(accentColor) { mutableStateOf((accentColor.green * 255f).roundToInt().coerceIn(0, 255)) }
var accB by remember(accentColor) { mutableStateOf((accentColor.blue * 255f).roundToInt().coerceIn(0, 255)) }
val darkBgColor = customBg?.let { Color(it) } ?: Color(0xFF080A10)
var bgR by remember(darkBgColor) { mutableStateOf((darkBgColor.red * 255f).roundToInt().coerceIn(0, 255)) }
var bgG by remember(darkBgColor) { mutableStateOf((darkBgColor.green * 255f).roundToInt().coerceIn(0, 255)) }
var bgB by remember(darkBgColor) { mutableStateOf((darkBgColor.blue * 255f).roundToInt().coerceIn(0, 255)) }
BackHandler {
if (showClaim && !claimBusy) {
showClaim = false
claimError = null
claimCode = ""
} else if (editStage != null && !profileBusy) {
editStage = null
profileError = null
} else if (!profileBusy) {
onClose()
}
}
Box(
modifier = Modifier
.fillMaxSize()
.background(Color(0x99000000))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) { if (!profileBusy) onClose() }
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
Text("Settings", color = pal.txt, fontSize = 17.sp, fontWeight = FontWeight.Bold,
modifier = Modifier.weight(1f))
Box(
modifier = Modifier.clickable { if (!profileBusy) onClose() }.padding(6.dp)
) { Text("Close", color = pal.dim, fontSize = 12.5.sp) }
}
Spacer(Modifier.height(12.dp))
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
listOf("Profile", "Look", "Alerts", "Data", "Account").forEach { name ->
Chip(pal = pal, text = name, on = tab == name, onClick = {
tab = name
editStage = null
profileError = null
})
}
}
Spacer(Modifier.height(16.dp))
when (tab) {
"Profile" -> {
Column {
Text("Profile", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(10.dp))
InfoRow(
pal,
"Name",
member.name,
hint = if (editStage == "name") "editing" else "edit",
onClick = {
if (!profileBusy) {
profileError = null
nameDraft = member.name
editStage = if (editStage == "name") null else "name"
}
}
)
if (editStage == "name") {
Spacer(Modifier.height(8.dp))
OutlinedTextField(
value = nameDraft,
onValueChange = { nameDraft = it.take(24); profileError = null },
singleLine = true,
placeholder = { Text("Your name", color = pal.dim) },
modifier = Modifier.fillMaxWidth(),
shape = RoundedCornerShape(12.dp),
colors = outlinedColors(pal)
)
val pe0 = profileError
if (pe0 != null) {
Spacer(Modifier.height(6.dp))
Text(pe0, color = pal.danger, fontSize = 12.sp)
}
Spacer(Modifier.height(8.dp))
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
Box(
modifier = Modifier
.weight(1f)
.background(pal.accent, RoundedCornerShape(12.dp))
.clickable(enabled = !profileBusy) {
val clean = nameDraft.trim()
if (clean.length < 2 || clean.length > 30) {
profileError = "Name needs 2 to 30 characters"
} else {
profileBusy = true
profileError = null
scope.launch {
try {
val res = withContext(Dispatchers.IO) { Wc.setMyName(clean) }
when (res) {
"ok" -> {
onMemberUpdate(member.copy(name = clean))
editStage = null
}
"bad_name" -> profileError = "Name needs 2 to 30 characters"
"not_signed_in" -> profileError = "Sign in again to change your name"
"no_member" -> profileError = "No member account on this phone"
else -> profileError = "Could not save your name: " + res
}
} catch (e: Exception) {
profileError = "Could not save your name: " + e.message
}
profileBusy = false
}
}
}
.padding(vertical = 11.dp),
contentAlignment = Alignment.Center
) { Text(if (profileBusy) "Saving\u2026" else "Save", color = pal.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
Box(
modifier = Modifier
.weight(1f)
.background(pal.strongBg, RoundedCornerShape(12.dp))
.border(1.dp, pal.line, RoundedCornerShape(12.dp))
.clickable(enabled = !profileBusy) {
editStage = null
profileError = null
nameDraft = member.name
}
.padding(vertical = 11.dp),
contentAlignment = Alignment.Center
) { Text("Cancel", color = pal.txt, fontSize = 13.sp) }
}
}
Spacer(Modifier.height(8.dp))
InfoRow(
pal,
"Class",
member.klass,
hint = if (canManageMembers) (if (editStage == "class") "picking" else "change") else null,
onClick = if (canManageMembers) ({
if (!profileBusy) {
profileError = null
editStage = if (editStage == "class") null else "class"
}
}) else null
)
if (editStage == "class" && canManageMembers) {
Spacer(Modifier.height(6.dp))
Text("Pick your class", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(4.dp))
(CLASSES + member.klass).distinct().forEach { c ->
val isCurrent = c == member.klass
Row(
modifier = Modifier
.fillMaxWidth()
.padding(vertical = 3.dp)
.background(if (isCurrent) pal.accent.copy(alpha = 0.16f) else pal.chipBg, RoundedCornerShape(12.dp))
.border(1.dp, if (isCurrent) pal.accent.copy(alpha = 0.55f) else pal.line, RoundedCornerShape(12.dp))
.clickable(enabled = !profileBusy) {
if (isCurrent) {
editStage = null
} else {
profileBusy = true
profileError = null
val roleClass = roles.firstOrNull { it.name == member.role }?.klass
val losesRole = roleClass != null && roleClass != c
scope.launch {
try {
withContext(Dispatchers.IO) { Wc.setMemberClass(member.uid, c, losesRole) }
onMemberUpdate(member.copy(klass = c, role = if (losesRole) "member" else member.role))
editStage = null
} catch (e: Exception) {
profileError = "Could not change the class: " + e.message
}
profileBusy = false
}
}
}
.padding(horizontal = 12.dp, vertical = 10.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text(
c,
color = if (isCurrent) pal.accentText else pal.txt,
fontSize = 13.sp,
fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
modifier = Modifier.weight(1f)
)
if (isCurrent) Text("current", color = pal.dim, fontSize = 11.sp)
}
}
}
Spacer(Modifier.height(8.dp))
InfoRow(
pal,
"Role",
roleName(member.role),
hint = if (canManageMembers) (if (editStage == "role") "picking" else "change") else null,
onClick = if (canManageMembers) ({
if (!profileBusy) {
profileError = null
editStage = if (editStage == "role") null else "role"
}
}) else null
)
if (editStage == "role" && canManageMembers) {
Spacer(Modifier.height(6.dp))
Text("Pick your role", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(4.dp))
roles.forEach { r ->
val isCurrent = r.name == member.role
val wrongClass = r.klass != null && r.klass != member.klass
val adminOnly = r.name == "admin" && !isSuper(member)
val blocked = wrongClass || adminOnly
Row(
modifier = Modifier
.fillMaxWidth()
.padding(vertical = 3.dp)
.background(if (isCurrent) pal.accent.copy(alpha = 0.16f) else pal.chipBg, RoundedCornerShape(12.dp))
.border(1.dp, if (isCurrent) pal.accent.copy(alpha = 0.55f) else pal.line, RoundedCornerShape(12.dp))
.clickable(enabled = !profileBusy && !blocked) {
if (isCurrent) {
editStage = null
} else {
profileBusy = true
profileError = null
scope.launch {
try {
withContext(Dispatchers.IO) { Wc.setMemberRole(member.uid, r.name) }
onMemberUpdate(member.copy(role = r.name))
editStage = null
} catch (e: Exception) {
profileError = "Could not change your role: " + e.message
}
profileBusy = false
}
}
}
.padding(horizontal = 12.dp, vertical = 10.dp),
verticalAlignment = Alignment.CenterVertically
) {
Column(modifier = Modifier.weight(1f)) {
Text(
roleName(r.name),
color = if (isCurrent) pal.accentText else if (blocked) pal.dim else pal.txt,
fontSize = 13.sp,
fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
)
Spacer(Modifier.height(2.dp))
Text(
permSummary(r.perms) + (if (r.klass != null) " \u00b7 " + r.klass + " only" else ""),
color = pal.dim,
fontSize = 11.sp
)
}
if (isCurrent) {
Text("current", color = pal.dim, fontSize = 11.sp)
} else if (adminOnly) {
Text("admin only", color = pal.dim, fontSize = 11.sp)
} else if (wrongClass) {
Text(r.klass ?: "", color = pal.dim, fontSize = 11.sp)
}
}
}
}
val pe = profileError
if (pe != null && editStage != "name") {
Spacer(Modifier.height(6.dp))
Text(pe, color = pal.danger, fontSize = 12.sp)
}
if (profileBusy && editStage != "name") {
Spacer(Modifier.height(6.dp))
Text("Saving\u2026", color = pal.dim, fontSize = 12.sp)
}
Spacer(Modifier.height(14.dp))
Box(
modifier = Modifier
.fillMaxWidth()
.background(pal.strongBg, RoundedCornerShape(14.dp))
.border(1.dp, pal.line, RoundedCornerShape(14.dp))
.clickable {
clip.setText(AnnotatedString(member.name + " \u00b7 " + member.klass))
copied = true
}
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) {
Text("Copy account details", color = pal.txt, fontSize = 13.5.sp,
fontWeight = FontWeight.SemiBold)
}
if (copied) {
Spacer(Modifier.height(6.dp))
Text("Copied name and class to the clipboard", color = pal.dim, fontSize = 11.5.sp)
}
Spacer(Modifier.height(20.dp))
SignOutBox(pal, onSignOut)
}
}
"Look" -> {
Column {
Text("Theme", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
Chip(pal = pal, text = "Dark", on = theme != "light" && theme != "system", onClick = { onTheme("dark") })
Chip(pal = pal, text = "Light", on = theme == "light", onClick = { onTheme("light") })
Chip(pal = pal, text = "Follow the phone", on = theme == "system", onClick = { onTheme("system") })
}
Spacer(Modifier.height(8.dp))
ToggleRow(
pal = pal,
title = "Pure black",
checked = pureBlack,
onChange = onPureBlack,
subtitle = "True black background and cards in dark mode"
)
Spacer(Modifier.height(16.dp))
Text("Accent colour", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(8.dp))
Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
ACCENTS.forEach { pair ->
val key = pair.first
val color = pair.second
val selected = customAccent == null && (if (accent.isEmpty()) "blue" else accent) == key
Box(
modifier = Modifier
.size(34.dp)
.background(color, CircleShape)
.border(
if (selected) 3.dp else 1.dp,
if (selected) pal.txt else pal.line,
CircleShape
)
.clickable { onAccent(key) },
contentAlignment = Alignment.Center
) {
if (selected) {
Text("\u2713", color = pal.onAccent, fontSize = 14.sp,
fontWeight = FontWeight.Bold)
}
}
}
}
Spacer(Modifier.height(10.dp))
RgbPicker(
pal = pal,
title = "Custom accent",
r = accR, g = accG, b = accB,
onR = { v ->
accR = v
onCustomAccent(Color(v / 255f, accG / 255f, accB / 255f, 1f).toArgb())
},
onG = { v ->
accG = v
onCustomAccent(Color(accR / 255f, v / 255f, accB / 255f, 1f).toArgb())
},
onB = { v ->
accB = v
onCustomAccent(Color(accR / 255f, accG / 255f, v / 255f, 1f).toArgb())
},
onReset = if (customAccent != null) ({ onCustomAccent(null) }) else null
)
Spacer(Modifier.height(12.dp))
RgbPicker(
pal = pal,
title = "Dark background",
r = bgR, g = bgG, b = bgB,
onR = { v ->
bgR = v
onCustomBg(Color(v / 255f, bgG / 255f, bgB / 255f, 1f).toArgb())
},
onG = { v ->
bgG = v
onCustomBg(Color(bgR / 255f, v / 255f, bgB / 255f, 1f).toArgb())
},
onB = { v ->
bgB = v
onCustomBg(Color(bgR / 255f, bgG / 255f, v / 255f, 1f).toArgb())
},
onReset = if (customBg != null) ({ onCustomBg(null) }) else null
)
Spacer(Modifier.height(16.dp))
Text("Typeface", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
listOf("sans" to "Sans", "serif" to "Serif", "mono" to "Mono").forEach { pair ->
val key = pair.first
val label = pair.second
Chip(pal = pal, text = label, on = typeface == key, onClick = { onTypeface(key) })
}
}
Spacer(Modifier.height(16.dp))
Text("Text size", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
listOf("small" to "Small", "normal" to "Normal", "large" to "Large").forEach { pair ->
val key = pair.first
val label = pair.second
val selected = (if (textSize.isEmpty()) "normal" else textSize) == key
Chip(pal = pal, text = label, on = selected, onClick = { onTextSize(key) })
}
}
Spacer(Modifier.height(18.dp))
Text("Display", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(4.dp))
ToggleRow(
pal = pal,
title = "Bold text",
checked = bold,
onChange = onBold,
subtitle = "Post body and names in bold"
)
ToggleRow(
pal = pal,
title = "Bigger buttons",
checked = bigButtons,
onChange = onBigButtons,
subtitle = "More padding on chips and buttons"
)
ToggleRow(
pal = pal,
title = "High contrast",
checked = highContrast,
onChange = onHighContrast,
subtitle = "Brighter text and stronger borders"
)
Spacer(Modifier.height(10.dp))
Text("Accessibility", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(4.dp))
ToggleRow(
pal = pal,
title = "Underline links",
checked = underlineLinks,
onChange = onUnderlineLinks,
subtitle = "Underline attachment and poll labels"
)
ToggleRow(
pal = pal,
title = "Flat background",
checked = flatBackground,
onChange = onFlatBackground,
subtitle = "Solid page colour instead of the gradient"
)
ToggleRow(
pal = pal,
title = "Less motion",
checked = lessMotion,
onChange = onLessMotion,
subtitle = "Turn off loading spinners"
)
}
}
"Alerts" -> {
Column {
Text("Alerts", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(10.dp))
ToggleRow(
pal = pal,
title = "Refresh when I come back to the app",
checked = refreshOnResume,
onChange = onRefreshOnResume,
subtitle = "Reload the current board when you return to WestConnect"
)
ToggleRow(
pal = pal,
title = "Remind me about due work",
checked = dueReminders,
onChange = onDueReminders,
subtitle = "Notify me 1 hour before and at the due time"
)
ToggleRow(
pal = pal,
title = "Tell me when something new lands",
checked = newPostAlerts,
onChange = onNewPostAlerts,
subtitle = "Check every " + newPostInterval.toString() + " min while signed in"
)
Spacer(Modifier.height(8.dp))
Text("How often to check", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
listOf(30, 15, 10, 5, 2).forEach { mins ->
Chip(
pal = pal,
text = mins.toString() + " min",
on = newPostInterval == mins,
onClick = { onNewPostInterval(mins) }
)
}
}
Spacer(Modifier.height(16.dp))
ToggleRow(
pal = pal,
title = "Silent hours",
checked = quietOn,
onChange = { on ->
quietOn = on
prefs.edit().putBoolean("quiet_hours_on", on).apply()
},
subtitle = "No notifications from " + padded(quietFrom) + ":00 to " + padded(quietTo) + ":00"
)
if (quietOn) {
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically
) {
Text("From", color = pal.dim, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
StepBtn(pal, "\u2212") {
quietFrom = (quietFrom + 23) % 24
prefs.edit().putInt("quiet_from", quietFrom).apply()
}
Spacer(Modifier.width(8.dp))
Text(padded(quietFrom) + ":00", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.width(8.dp))
StepBtn(pal, "+") {
quietFrom = (quietFrom + 1) % 24
prefs.edit().putInt("quiet_from", quietFrom).apply()
}
}
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically
) {
Text("To", color = pal.dim, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
StepBtn(pal, "\u2212") {
quietTo = (quietTo + 23) % 24
prefs.edit().putInt("quiet_to", quietTo).apply()
}
Spacer(Modifier.width(8.dp))
Text(padded(quietTo) + ":00", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.width(8.dp))
StepBtn(pal, "+") {
quietTo = (quietTo + 1) % 24
prefs.edit().putInt("quiet_to", quietTo).apply()
}
}
}
Spacer(Modifier.height(16.dp))
Text("Signed-in account", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier
.fillMaxWidth()
.background(pal.chipBg, RoundedCornerShape(12.dp))
.border(1.dp, pal.line, RoundedCornerShape(12.dp))
.padding(horizontal = 12.dp, vertical = 10.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text(
member.name,
color = pal.txt,
fontSize = 13.sp,
fontWeight = if (pal.bold) FontWeight.Bold else FontWeight.Medium,
modifier = Modifier.weight(1f)
)
Text("read only", color = pal.dim, fontSize = 11.sp)
}
}
}
"Data" -> {
Column {
Text("Data", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(12.dp))
Box(
modifier = Modifier
.fillMaxWidth()
.background(pal.strongBg, RoundedCornerShape(14.dp))
.border(1.dp, pal.line, RoundedCornerShape(14.dp))
.clickable {
Wc.clearImageCache()
clearedNote = "Image cache cleared"
Toast.makeText(ctx, "Image cache cleared", Toast.LENGTH_SHORT).show()
}
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) {
Text("Clear image cache", color = pal.txt, fontSize = 13.5.sp,
fontWeight = FontWeight.SemiBold)
}
val cn = clearedNote
if (cn != null) {
Spacer(Modifier.height(6.dp))
Text(cn, color = pal.dim, fontSize = 11.5.sp)
}
Spacer(Modifier.height(12.dp))
Box(
modifier = Modifier
.fillMaxWidth()
.background(pal.strongBg, RoundedCornerShape(14.dp))
.border(1.dp, pal.line, RoundedCornerShape(14.dp))
.clickable {
try {
val send = android.content.Intent(android.content.Intent.ACTION_SEND)
send.type = "text/plain"
send.putExtra(
android.content.Intent.EXTRA_TEXT,
"WestConnect - our class board, Android app: https://github.com/amkderb/westconnect-android/releases/latest"
)
ctx.startActivity(android.content.Intent.createChooser(send, "Share WestConnect"))
} catch (e: Exception) {
Toast.makeText(ctx, "Could not open the share sheet", Toast.LENGTH_SHORT).show()
}
}
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) {
Text("Share WestConnect", color = pal.txt, fontSize = 13.5.sp,
fontWeight = FontWeight.SemiBold)
}
Spacer(Modifier.height(12.dp))
Box(
modifier = Modifier
.fillMaxWidth()
.background(pal.strongBg, RoundedCornerShape(14.dp))
.border(1.dp, pal.line, RoundedCornerShape(14.dp))
.clickable { onShowTour() }
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) {
Text("Show the tour again", color = pal.txt, fontSize = 13.5.sp,
fontWeight = FontWeight.SemiBold)
}
Spacer(Modifier.height(18.dp))
Text("App version", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(4.dp))
Text(
"WestConnect " + Wc.VERSION,
color = pal.txt,
fontSize = 13.sp,
fontWeight = FontWeight.SemiBold
)
}
}
else -> {
Column {
Text("Account", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(10.dp))
Text(
"Your account and its posts live on the WestConnect server. " +
"Signing out clears this phone back to the sign-in screen.",
color = pal.dim,
fontSize = 12.5.sp,
lineHeight = 18.sp
)
if (member.role != "admin") {
Spacer(Modifier.height(12.dp))
ActionWideButton(pal, "Claim admin", enabled = !profileBusy && !claimBusy) {
claimError = null
claimCode = ""
showClaim = true
}
Spacer(Modifier.height(6.dp))
Text(
"Have an admin code? Type it to make this phone an admin.",
color = pal.dim,
fontSize = 11.5.sp,
lineHeight = 16.sp
)
}
Spacer(Modifier.height(18.dp))
SignOutBox(pal, onSignOut)
Spacer(Modifier.height(12.dp))
ActionWideButton(pal, "Delete my account", danger = true, enabled = !profileBusy) {
if (!profileBusy) {
profileError = null
editStage = if (editStage == "delete") null else "delete"
}
}
if (editStage == "delete") {
Spacer(Modifier.height(10.dp))
Text(
"Delete your account for good? Your posts stay.",
color = pal.txt,
fontSize = 13.5.sp,
fontWeight = FontWeight.SemiBold
)
val pe = profileError
if (pe != null) {
Spacer(Modifier.height(6.dp))
Text(pe, color = pal.danger, fontSize = 12.5.sp)
}
Spacer(Modifier.height(10.dp))
Button(
onClick = {
if (!profileBusy) {
profileBusy = true
profileError = null
scope.launch {
try {
withContext(Dispatchers.IO) { Wc.deleteMember(member.uid) }
profileBusy = false
editStage = null
onSignOut()
} catch (e: Exception) {
profileError = "Could not delete your account: " + e.message
profileBusy = false
}
}
}
},
enabled = !profileBusy,
modifier = Modifier.fillMaxWidth().height(46.dp),
shape = RoundedCornerShape(14.dp),
colors = ButtonDefaults.buttonColors(
containerColor = pal.danger,
contentColor = Color.White
)
) { Text(if (profileBusy) "Deleting\u2026" else "Delete my account", fontWeight = FontWeight.Bold) }
Spacer(Modifier.height(6.dp))
Box(
modifier = Modifier.fillMaxWidth()
.clickable(enabled = !profileBusy) {
editStage = null
profileError = null
}
.padding(8.dp),
contentAlignment = Alignment.Center
) { Text("Cancel", color = pal.dim, fontSize = 13.sp) }
}
}
}
}
}
if (showClaim) {
Box(
modifier = Modifier
.fillMaxSize()
.background(Color(0x99000000))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) { if (!claimBusy) { showClaim = false; claimError = null; claimCode = "" } },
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
Text("Claim admin", color = pal.txt, fontSize = 16.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(4.dp))
Text(
"Type the admin code to make this phone an admin.",
color = pal.dim,
fontSize = 12.sp
)
Spacer(Modifier.height(12.dp))
PasswordField(
pal = pal,
value = claimCode,
onValueChange = { claimCode = it.take(64); claimError = null },
placeholder = "Admin code",
modifier = Modifier.fillMaxWidth()
)
val ce = claimError
if (ce != null) {
Spacer(Modifier.height(8.dp))
Text(ce, color = pal.danger, fontSize = 12.5.sp)
}
Spacer(Modifier.height(14.dp))
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
Box(
modifier = Modifier
.weight(1f)
.background(pal.strongBg, RoundedCornerShape(12.dp))
.border(1.dp, pal.line, RoundedCornerShape(12.dp))
.clickable(enabled = !claimBusy) {
showClaim = false
claimError = null
claimCode = ""
}
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) { Text("Cancel", color = pal.txt, fontSize = 13.sp) }
Box(
modifier = Modifier
.weight(1f)
.background(pal.accent, RoundedCornerShape(12.dp))
.clickable(enabled = !claimBusy) {
val code = claimCode.trim()
if (code.isEmpty()) {
claimError = "Type the code first"
} else if (!claimBusy) {
claimBusy = true
claimError = null
scope.launch {
try {
val res = withContext(Dispatchers.IO) { Wc.claimAdmin(code) }
if (res == "ok") {
claimBusy = false
showClaim = false
claimCode = ""
onMemberUpdate(member.copy(role = "admin"))
Toast.makeText(ctx, "You are an admin now", Toast.LENGTH_SHORT).show()
} else {
claimError = when (res) {
"wrong_code" -> "Wrong code"
"no_member" -> "No member account on this phone"
"not_signed_in" -> "Sign in first"
else -> "Could not claim: $res"
}
claimBusy = false
}
} catch (e: Exception) {
claimError = "Could not check the code: " + e.message
claimBusy = false
}
}
}
}
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) { Text(if (claimBusy) "Checking\u2026" else "Claim", color = pal.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
}
}
}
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

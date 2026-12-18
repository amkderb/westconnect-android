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

@Composable
fun SettingsSheetB(
pal: WcPalette,
member: Member,
roles: List<Role>,
look: LookPrefs,
alerts: AlertsPrefs,
onMemberUpdate: (Member) -> Unit,
onShowTour: () -> Unit,
onClose: () -> Unit,
onSignOut: () -> Unit
) {
val ctx = LocalContext.current
val ui = remember { SettingsUiState() }
val canManageMembers = isSuper(member) || canEditRoles(member, roles)
BackHandler {
if (ui.showClaim && !ui.claimBusy) {
ui.showClaim = false
ui.claimError = null
ui.claimCode = ""
} else if (ui.editStage != null && !ui.profileBusy) {
ui.editStage = null
ui.profileError = null
} else if (!ui.profileBusy) {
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
) { if (!ui.profileBusy) onClose() }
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
modifier = Modifier.clickable { if (!ui.profileBusy) onClose() }.padding(6.dp)
) { Text("Close", color = pal.dim, fontSize = 12.5.sp) }
}
Spacer(Modifier.height(12.dp))
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
listOf("Profile", "Look", "Alerts", "Data", "Account").forEach { name ->
Chip(pal = pal, text = name, on = ui.tab == name, onClick = {
ui.tab = name
ui.editStage = null
ui.profileError = null
})
}
}
Spacer(Modifier.height(16.dp))
when (ui.tab) {
"Profile" -> ProfileTabB(pal, member, roles, ui, canManageMembers, onMemberUpdate, onSignOut)
"Look" -> LookTabB(pal, look)
"Alerts" -> AlertsTabB(pal, member, look, alerts)
"Data" -> DataTabB(pal, ui, ctx, onShowTour)
else -> AccountTabB(pal, member, ui, ctx, onMemberUpdate, onSignOut)
}
}
}
if (ui.showClaim) {
ClaimAdminDialogB(pal, member, ui, ctx, onMemberUpdate)
}
}

@Composable
fun ProfileTabB(
pal: WcPalette,
member: Member,
roles: List<Role>,
ui: SettingsUiState,
canManageMembers: Boolean,
onMemberUpdate: (Member) -> Unit,
onSignOut: () -> Unit
) {
val clip = LocalClipboardManager.current
val scope = rememberCoroutineScope()
val editStage = ui.editStage
val profileBusy = ui.profileBusy
val profileError = ui.profileError
val nameDraft = ui.nameDraft
val copied = ui.copied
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
ui.profileError = null
ui.nameDraft = member.name
ui.editStage = if (ui.editStage == "name") null else "name"
}
}
)
if (editStage == "name") {
Spacer(Modifier.height(8.dp))
OutlinedTextField(
value = nameDraft,
onValueChange = { ui.nameDraft = it.take(24); ui.profileError = null },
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
ui.profileError = "Name needs 2 to 30 characters"
} else {
ui.profileBusy = true
ui.profileError = null
scope.launch {
try {
val res = withContext(Dispatchers.IO) { Wc.setMyName(clean) }
when (res) {
"ok" -> {
onMemberUpdate(member.copy(name = clean))
ui.editStage = null
}
"bad_name" -> ui.profileError = "Name needs 2 to 30 characters"
"not_signed_in" -> ui.profileError = "Sign in again to change your name"
"no_member" -> ui.profileError = "No member account on this phone"
else -> ui.profileError = "Could not save your name: " + res
}
} catch (e: Exception) {
ui.profileError = "Could not save your name: " + e.message
}
ui.profileBusy = false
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
ui.editStage = null
ui.profileError = null
ui.nameDraft = member.name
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
ui.profileError = null
ui.editStage = if (ui.editStage == "class") null else "class"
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
ui.editStage = null
} else {
ui.profileBusy = true
ui.profileError = null
val roleClass = roles.firstOrNull { it.name == member.role }?.klass
val losesRole = roleClass != null && roleClass != c
scope.launch {
try {
withContext(Dispatchers.IO) { Wc.setMemberClass(member.uid, c, losesRole) }
onMemberUpdate(member.copy(klass = c, role = if (losesRole) "member" else member.role))
ui.editStage = null
} catch (e: Exception) {
ui.profileError = "Could not change the class: " + e.message
}
ui.profileBusy = false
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
ui.profileError = null
ui.editStage = if (ui.editStage == "role") null else "role"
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
ui.editStage = null
} else {
ui.profileBusy = true
ui.profileError = null
scope.launch {
try {
withContext(Dispatchers.IO) { Wc.setMemberRole(member.uid, r.name) }
onMemberUpdate(member.copy(role = r.name))
ui.editStage = null
} catch (e: Exception) {
ui.profileError = "Could not change your role: " + e.message
}
ui.profileBusy = false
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
ui.copied = true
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

@Composable
fun LookTabB(pal: WcPalette, look: LookPrefs) {
val accentColor = look.customAccent?.let { Color(it) } ?: accentPair(look.accent).first
var accR by remember(accentColor) { mutableStateOf((accentColor.red * 255f).roundToInt().coerceIn(0, 255)) }
var accG by remember(accentColor) { mutableStateOf((accentColor.green * 255f).roundToInt().coerceIn(0, 255)) }
var accB by remember(accentColor) { mutableStateOf((accentColor.blue * 255f).roundToInt().coerceIn(0, 255)) }
val darkBgColor = look.customBg?.let { Color(it) } ?: Color(0xFF080A10)
var bgR by remember(darkBgColor) { mutableStateOf((darkBgColor.red * 255f).roundToInt().coerceIn(0, 255)) }
var bgG by remember(darkBgColor) { mutableStateOf((darkBgColor.green * 255f).roundToInt().coerceIn(0, 255)) }
var bgB by remember(darkBgColor) { mutableStateOf((darkBgColor.blue * 255f).roundToInt().coerceIn(0, 255)) }
Column {
Text("Theme", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
Chip(pal = pal, text = "Dark", on = look.theme != "light" && look.theme != "system", onClick = { look.onTheme("dark") })
Chip(pal = pal, text = "Light", on = look.theme == "light", onClick = { look.onTheme("light") })
Chip(pal = pal, text = "Follow the phone", on = look.theme == "system", onClick = { look.onTheme("system") })
}
Spacer(Modifier.height(16.dp))
Text("Accent colour", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(8.dp))
Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
ACCENTS.forEach { pair ->
val key = pair.first
val color = pair.second
val selected = look.customAccent == null && (if (look.accent.isEmpty()) "blue" else look.accent) == key
Box(
modifier = Modifier
.size(34.dp)
.background(color, CircleShape)
.border(
if (selected) 3.dp else 1.dp,
if (selected) pal.txt else pal.line,
CircleShape
)
.clickable { look.onAccent(key) },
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
look.onCustomAccent(Color(v / 255f, accG / 255f, accB / 255f, 1f).toArgb())
},
onG = { v ->
accG = v
look.onCustomAccent(Color(accR / 255f, v / 255f, accB / 255f, 1f).toArgb())
},
onB = { v ->
accB = v
look.onCustomAccent(Color(accR / 255f, accG / 255f, v / 255f, 1f).toArgb())
},
onReset = if (look.customAccent != null) ({ look.onCustomAccent(null) }) else null
)
Spacer(Modifier.height(12.dp))
RgbPicker(
pal = pal,
title = "Dark background",
r = bgR, g = bgG, b = bgB,
onR = { v ->
bgR = v
look.onCustomBg(Color(v / 255f, bgG / 255f, bgB / 255f, 1f).toArgb())
},
onG = { v ->
bgG = v
look.onCustomBg(Color(bgR / 255f, v / 255f, bgB / 255f, 1f).toArgb())
},
onB = { v ->
bgB = v
look.onCustomBg(Color(bgR / 255f, bgG / 255f, v / 255f, 1f).toArgb())
},
onReset = if (look.customBg != null) ({ look.onCustomBg(null) }) else null
)
Spacer(Modifier.height(16.dp))
Text("Typeface", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
listOf("sans" to "Sans", "serif" to "Serif", "mono" to "Mono").forEach { pair ->
val key = pair.first
val label = pair.second
Chip(pal = pal, text = label, on = look.typeface == key, onClick = { look.onTypeface(key) })
}
}
Spacer(Modifier.height(16.dp))
Text("Text size", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(6.dp))
Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
listOf("small" to "Small", "normal" to "Normal", "large" to "Large").forEach { pair ->
val key = pair.first
val label = pair.second
val selected = (if (look.textSize.isEmpty()) "normal" else look.textSize) == key
Chip(pal = pal, text = label, on = selected, onClick = { look.onTextSize(key) })
}
}
Spacer(Modifier.height(18.dp))
Text("Display", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(4.dp))
ToggleRow(
pal = pal,
title = "Bold text",
checked = look.bold,
onChange = look.onBold,
subtitle = "Post body and names in bold"
)
ToggleRow(
pal = pal,
title = "Bigger buttons",
checked = look.bigButtons,
onChange = look.onBigButtons,
subtitle = "More padding on chips and buttons"
)
ToggleRow(
pal = pal,
title = "High contrast",
checked = look.highContrast,
onChange = look.onHighContrast,
subtitle = "Brighter text and stronger borders"
)
ToggleRow(
pal = pal,
title = "Pure black",
checked = look.pureBlack,
onChange = look.onPureBlack,
subtitle = "True black page and near-black cards in dark mode"
)
Spacer(Modifier.height(10.dp))
Text("Accessibility", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(4.dp))
ToggleRow(
pal = pal,
title = "Underline links",
checked = look.underlineLinks,
onChange = look.onUnderlineLinks,
subtitle = "Underline attachment and poll labels"
)
ToggleRow(
pal = pal,
title = "Flat background",
checked = look.flatBackground,
onChange = look.onFlatBackground,
subtitle = "Solid page colour instead of the gradient"
)
ToggleRow(
pal = pal,
title = "Less motion",
checked = look.lessMotion,
onChange = look.onLessMotion,
subtitle = "Turn off loading spinners"
)
}
}

@Composable
fun AlertsTabB(pal: WcPalette, member: Member, look: LookPrefs, alerts: AlertsPrefs) {
Column {
Text("Alerts", color = pal.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(10.dp))
ToggleRow(
pal = pal,
title = "Refresh when I come back to the app",
checked = look.refreshOnResume,
onChange = look.onRefreshOnResume,
subtitle = "Reload the current board when you return to WestConnect"
)
ToggleRow(
pal = pal,
title = "Remind me about due work",
checked = alerts.dueReminders,
onChange = alerts.onDueReminders,
subtitle = "Notify me 1 hour before and at the due time"
)
ToggleRow(
pal = pal,
title = "Tell me when something new lands",
checked = alerts.newPostAlerts,
onChange = alerts.onNewPostAlerts,
subtitle = "Check every " + alerts.newPostInterval.toString() + " min while signed in"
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
on = alerts.newPostInterval == mins,
onClick = { alerts.onNewPostInterval(mins) }
)
}
}
Spacer(Modifier.height(12.dp))
ToggleRow(
pal = pal,
title = "Silent hours",
checked = alerts.quietEnabled,
onChange = alerts.onQuietEnabled,
subtitle = "No notifications between these hours"
)
if (alerts.quietEnabled) {
Spacer(Modifier.height(6.dp))
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.spacedBy(12.dp)
) {
Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
Text("From", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(4.dp))
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
StepBtn(pal, "\u2212") { alerts.onQuietFrom((alerts.quietFrom + 23) % 24) }
Text(padded(alerts.quietFrom) + ":00", color = pal.txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
StepBtn(pal, "+") { alerts.onQuietFrom((alerts.quietFrom + 1) % 24) }
}
}
Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
Text("To", color = pal.dim, fontSize = 11.5.sp)
Spacer(Modifier.height(4.dp))
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
StepBtn(pal, "\u2212") { alerts.onQuietTo((alerts.quietTo + 23) % 24) }
Text(padded(alerts.quietTo) + ":00", color = pal.txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
StepBtn(pal, "+") { alerts.onQuietTo((alerts.quietTo + 1) % 24) }
}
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

@Composable
fun DataTabB(pal: WcPalette, ui: SettingsUiState, ctx: Context, onShowTour: () -> Unit) {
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
ui.clearedNote = "Image cache cleared"
Toast.makeText(ctx, "Image cache cleared", Toast.LENGTH_SHORT).show()
}
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) {
Text("Clear image cache", color = pal.txt, fontSize = 13.5.sp,
fontWeight = FontWeight.SemiBold)
}
val cn = ui.clearedNote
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
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) {
Text("Share WestConnect", color = pal.txt, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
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

@Composable
fun AccountTabB(
pal: WcPalette,
member: Member,
ui: SettingsUiState,
ctx: Context,
onMemberUpdate: (Member) -> Unit,
onSignOut: () -> Unit
) {
val scope = rememberCoroutineScope()
val editStage = ui.editStage
val profileBusy = ui.profileBusy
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
ActionWideButton(pal, "Claim admin", enabled = !profileBusy && !ui.claimBusy) {
ui.claimError = null
ui.claimCode = ""
ui.showClaim = true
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
ui.profileError = null
ui.editStage = if (ui.editStage == "delete") null else "delete"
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
val pe = ui.profileError
if (pe != null) {
Spacer(Modifier.height(6.dp))
Text(pe, color = pal.danger, fontSize = 12.5.sp)
}
Spacer(Modifier.height(10.dp))
Button(
onClick = {
if (!profileBusy) {
ui.profileBusy = true
ui.profileError = null
scope.launch {
try {
withContext(Dispatchers.IO) { Wc.deleteMember(member.uid) }
ui.profileBusy = false
ui.editStage = null
onSignOut()
} catch (e: Exception) {
ui.profileError = "Could not delete your account: " + e.message
ui.profileBusy = false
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
ui.editStage = null
ui.profileError = null
}
.padding(8.dp),
contentAlignment = Alignment.Center
) { Text("Cancel", color = pal.dim, fontSize = 13.sp) }
}
}
}

@Composable
fun ClaimAdminDialogB(
pal: WcPalette,
member: Member,
ui: SettingsUiState,
ctx: Context,
onMemberUpdate: (Member) -> Unit
) {
val scope = rememberCoroutineScope()
Box(
modifier = Modifier
.fillMaxSize()
.background(Color(0x99000000))
.clickable(
interactionSource = remember { MutableInteractionSource() },
indication = null
) { if (!ui.claimBusy) { ui.showClaim = false; ui.claimError = null; ui.claimCode = "" } },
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
value = ui.claimCode,
onValueChange = { ui.claimCode = it.take(64); ui.claimError = null },
placeholder = "Admin code",
modifier = Modifier.fillMaxWidth()
)
val ce = ui.claimError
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
.clickable(enabled = !ui.claimBusy) {
ui.showClaim = false
ui.claimError = null
ui.claimCode = ""
}
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) { Text("Cancel", color = pal.txt, fontSize = 13.sp) }
Box(
modifier = Modifier
.weight(1f)
.background(pal.accent, RoundedCornerShape(12.dp))
.clickable(enabled = !ui.claimBusy) {
val code = ui.claimCode.trim()
if (code.isEmpty()) {
ui.claimError = "Type the code first"
} else if (!ui.claimBusy) {
ui.claimBusy = true
ui.claimError = null
scope.launch {
try {
val res = withContext(Dispatchers.IO) { Wc.claimAdmin(code) }
if (res == "ok") {
ui.claimBusy = false
ui.showClaim = false
ui.claimCode = ""
onMemberUpdate(member.copy(role = "admin"))
Toast.makeText(ctx, "You are an admin now", Toast.LENGTH_SHORT).show()
} else {
ui.claimError = when (res) {
"wrong_code" -> "Wrong code"
"no_member" -> "No member account on this phone"
"not_signed_in" -> "Sign in first"
else -> "Could not claim: $res"
}
ui.claimBusy = false
}
} catch (e: Exception) {
ui.claimError = "Could not check the code: " + e.message
ui.claimBusy = false
}
}
}
}
.padding(vertical = 12.dp),
contentAlignment = Alignment.Center
) { Text(if (ui.claimBusy) "Checking\u2026" else "Claim", color = pal.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
}
}
}
}

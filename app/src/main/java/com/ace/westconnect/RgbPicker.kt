package com.ace.westconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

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

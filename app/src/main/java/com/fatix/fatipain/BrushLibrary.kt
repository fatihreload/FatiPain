package com.fatix.fatipain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.engine.*

private class Preset(val group: String, val name: String, val brush: Brush)

private fun preset(group: String, name: String, type: BrushType, size: Float, change: (Brush) -> Brush = { it }) =
    Preset(group, name, change(defaultBrush(type).copy(size = size)))

// name|type|size|flow|hardness|spacing|flat|nib|scatter, 0 keeps the default
private val presets = listOf(
    "Pensil" to "HB Pencil|Pencil|8;2B Pencil|Pencil|12|.85|.5;6B Pencil|Pencil|22|1|.3;Technical Pencil|Pencil|4|1|.9;Coarse Pencil|Pencil|18|.9|.6|.3|0|0|.25;Old Pencil|Charcoal|14|.8;Cloth Shader|Charcoal|90|.2|.1;Scratch Shader|Charcoal|70|.8|.6|.25|.15|70|.6",
    "Pulpen" to "Solid Pen|Pen|10|0|.95;Fine Tip|Pen|3;Soft Pen|Pen|16|.8|.3;Tapered Inker|Ink|24;Manga Inker|Ink|14;Dry Inker|Ink|22|.9|.9|.2|0|0|.12;Leaky Pen|Pen|8|0|0|.6|0|0|.5;Torn Ink|Charcoal|24|1|.9|.12|0|0|.3",
    "Kaligrafi" to "Right Slant|Pen|30|0|0|.02|.2|-45;Left Slant|Pen|30|0|0|.02|.2|45;Soft Taper|Ink|34|0|.4|.02|.4|-35;Oval Lettering|Pen|44|0|0|.02|.65|-30;Chalk Signage|Charcoal|36|1|.9|.04|.3|-45;Split Nib|Oil|34|1|.95|.02|.15|-45",
    "Marker" to "Marker|Marker|30;Chisel Marker|Marker|42|0|0|.03|.3|-45;Soft Marker|Marker|40|.5|.2;Dry Marker|Marker|32|.8|.8|.25|.5|0|.1",
    "Cat" to "Cat Minyak|Oil|48;Kuas Kering|Oil|54|.5|.9|.15|0|0|.1;Akrilik|Acrylic|42;Akrilik Tebal|Acrylic|60|1|.95|.03;Kuas Pipih|Oil|56|.9|.8|.03|.25|0",
    "Cat Air" to "Cat Air|Watercolor|60;Basah Lembut|Watercolor|120|.06|.2;Tepi Basah|Watercolor|50|.25|.9;Percik Air|Watercolor|30|.5|.8|.7|0|0|2",
    "Penyemprot" to "Airbrush|Airbrush|100;Airbrush Halus|Airbrush|220|.04;Semprot Butir|Charcoal|40|.6|.8|.35|0|0|1.5;Percikan|Pen|14|0|0|.9|0|0|3.5").flatMap { (group, list) ->
    list.split(';').map { entry ->
        val v = entry.split('|')
        fun n(i: Int) = v.getOrNull(i)?.toFloat() ?: 0f
        val d = defaultBrush(BrushType.valueOf(v[1]))
        fun or(i: Int, other: Float) = if (n(i) != 0f) n(i) else other
        Preset(group, v[0], d.copy(size = n(2), flow = or(3, d.flow), hardness = or(4, d.hardness),
            spacing = or(5, d.spacing), flat = or(6, 1f), nib = n(7), scatter = n(8)))
    }
}

/** A real stroke painted by the engine: a wave, light at both ends. */
internal fun sample(brush: Brush, color: Int): Bitmap {
    val engine = DrawingEngine()
    engine.reset(360, 100)
    engine.begin(brush.copy(size = (brush.size * 0.6f).coerceIn(3f, 46f), stabilizer = 0f), color)
    for (i in 0..90) {
        val t = i / 90f
        engine.point(30 + 300 * t, 50 - 24 * sin(t * 2 * PI.toFloat()), 0.1f + 0.9f * sin(t * PI.toFloat()))
    }
    engine.end()
    return Bitmap.createBitmap(360, 100, Bitmap.Config.ARGB_8888).also { engine.render(Canvas(it), true, false) }
}

@Composable
fun BrushLibrary(studio: StudioViewModel) {
    val prefs = LocalContext.current.getSharedPreferences("brushes", Context.MODE_PRIVATE)
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())!!.toSet()) }
    var group by remember { mutableStateOf("Pensil") }
    TextButton({ studio.dialog = "brush" }) { Text("⚙ Editor kuas") }
    Row {
    Column(Modifier.width(104.dp)) {
        (listOf("Favorit") + presets.map { it.group }.distinct()).forEach {
            FilterChip(group == it, { group = it }, { Text(it) })
        }
    }
    Column(Modifier.weight(1f)) {
    presets.filter { if (group == "Favorit") it.name in favorites else it.group == group }.forEach { p ->
        val ink = MaterialTheme.colorScheme.onSurface
        val chosen = if (studio.brush == p.brush) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent
        Row(Modifier.fillMaxWidth().background(chosen).clickable {
            studio.type = p.brush.type
            studio.brush = p.brush
            studio.tool = Tool.Brush
        }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.labelSmall)
            val color = ink.toArgb()
            val picture = remember(p.name, color) { sample(p.brush, color).asImageBitmap() }
            Image(picture, p.name, Modifier.fillMaxWidth().height(36.dp))
            }
            TextButton({
                favorites = if (p.name in favorites) favorites - p.name else favorites + p.name
                prefs.edit().putStringSet("favorites", favorites).apply()
            }) { Text(if (p.name in favorites) "♥" else "♡") }
        }
    }
    }
    }
    HorizontalDivider()
}

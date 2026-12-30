package com.fatix.fatipain

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.engine.*

private class Preset(val group: String, val name: String, val brush: Brush)

private fun preset(group: String, name: String, type: BrushType, size: Float, change: (Brush) -> Brush = { it }) =
    Preset(group, name, change(defaultBrush(type).copy(size = size)))

private val presets = listOf(
    preset("Pensil", "HB Pencil", BrushType.Pencil, 6f),
    preset("Pensil", "6B Pencil", BrushType.Pencil, 14f) { it.copy(flow = 0.95f, hardness = 0.4f) },
    preset("Pensil", "Technical Pencil", BrushType.Pencil, 3f) { it.copy(pressureSize = false) },
    preset("Pensil", "Cloth Shader", BrushType.Charcoal, 90f) { it.copy(flow = 0.25f) },
    preset("Pulpen", "Solid Pen", BrushType.Pen, 8f) { it.copy(pressureSize = false) },
    preset("Pulpen", "Fine Tip", BrushType.Pen, 3f),
    preset("Pulpen", "Tapered Inker", BrushType.Ink, 16f),
    preset("Pulpen", "Manga Inker", BrushType.Ink, 10f) { it.copy(stabilizer = 0.6f) },
    preset("Kaligrafi", "Right Slant", BrushType.Pen, 28f) { it.copy(flat = 0.25f, nib = -45f, pressureSize = false, spacing = 0.02f) },
    preset("Kaligrafi", "Left Slant", BrushType.Pen, 28f) { it.copy(flat = 0.25f, nib = 45f, pressureSize = false, spacing = 0.02f) },
    preset("Kaligrafi", "Soft Taper", BrushType.Ink, 26f) { it.copy(flat = 0.4f, nib = -35f, spacing = 0.02f) },
    preset("Marker", "Marker", BrushType.Marker, 30f),
    preset("Marker", "Chisel Marker", BrushType.Marker, 40f) { it.copy(flat = 0.35f, nib = -45f, spacing = 0.03f) },
    preset("Cat", "Cat Minyak", BrushType.Oil, 48f),
    preset("Cat", "Akrilik", BrushType.Acrylic, 42f),
    preset("Cat Air", "Cat Air", BrushType.Watercolor, 70f),
    preset("Cat Air", "Basah Lembut", BrushType.Watercolor, 120f) { it.copy(flow = 0.06f, hardness = 0.3f) },
    preset("Penyemprot", "Airbrush", BrushType.Airbrush, 120f),
    preset("Penyemprot", "Airbrush Halus", BrushType.Airbrush, 250f) { it.copy(flow = 0.04f) })

@Composable
fun BrushLibrary(studio: StudioViewModel) {
    val prefs = LocalContext.current.getSharedPreferences("brushes", Context.MODE_PRIVATE)
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())!!.toSet()) }
    var group by remember { mutableStateOf("Pensil") }
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        (listOf("Favorit") + presets.map { it.group }.distinct()).forEach {
            FilterChip(group == it, { group = it }, { Text(it) }, Modifier.padding(end = 4.dp))
        }
    }
    presets.filter { if (group == "Favorit") it.name in favorites else it.group == group }.forEach { p ->
        val ink = MaterialTheme.colorScheme.onSurface
        Row(Modifier.fillMaxWidth().clickable {
            studio.type = p.brush.type
            studio.brush = p.brush
            studio.tool = Tool.Brush
        }, verticalAlignment = Alignment.CenterVertically) {
            Text(p.name, Modifier.weight(1f))
            Canvas(Modifier.width(90.dp).height(32.dp)) {
                val at = listOf(0f to 0.8f, 0.6f to 0.2f, 0.4f to 0.8f, 1f to 0.3f).map { Offset(it.first * size.width, it.second * size.height) }
                val thick = (p.brush.size / 4).coerceIn(2f, 16f)
                for (i in 1..3) drawLine(ink, at[i - 1], at[i], thick, StrokeCap.Round, alpha = p.brush.opacity * p.brush.flow.coerceAtLeast(0.3f))
            }
            TextButton({
                favorites = if (p.name in favorites) favorites - p.name else favorites + p.name
                prefs.edit().putStringSet("favorites", favorites).apply()
            }) { Text(if (p.name in favorites) "♥" else "♡") }
        }
    }
    HorizontalDivider()
}

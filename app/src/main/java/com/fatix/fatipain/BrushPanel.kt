package com.fatix.fatipain

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.engine.BrushType
import com.fatix.fatipain.ui.GlassBar
import kotlin.math.roundToInt

private val swatches = listOf(0xFF1B1B1F, 0xFFFFFFFF, 0xFF8D8D93, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835,
    0xFF43A047, 0xFF00ACC1, 0xFF1E88E5, 0xFF5E35B1, 0xFFD81B60, 0xFF8D5524)

@Composable
fun BrushPanel(studio: StudioViewModel) {
    var open by remember { mutableStateOf(false) }
    val b = studio.brush
    if (open) Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f), contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.widthIn(max = 420.dp).heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(16.dp)) {
            BrushLibrary(studio)
            Setting("Ukuran ${b.size.roundToInt()} px", b.size, 1f..300f) { studio.brush = b.copy(size = it) }
            Setting("Opasitas ${percent(b.opacity)}", b.opacity, 0.05f..1f) { studio.brush = b.copy(opacity = it) }
            Setting("Aliran ${percent(b.flow)}", b.flow, 0.02f..1f) { studio.brush = b.copy(flow = it) }
            Setting("Jarak ${percent(b.spacing)}", b.spacing, 0.02f..1f) { studio.brush = b.copy(spacing = it) }
            Setting("Stabilisasi ${percent(b.stabilizer)}", b.stabilizer, 0f..1f) { studio.brush = b.copy(stabilizer = it) }
            Setting("Kekerasan ${percent(b.hardness)}", b.hardness, 0f..0.95f) { studio.brush = b.copy(hardness = it) }
            if (!b.type.retouch) Setting("Campur warna ${percent(b.wet)}", b.wet, 0f..1f) { studio.brush = b.copy(wet = it) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tekanan: ukuran ")
                Switch(b.pressureSize, { studio.brush = b.copy(pressureSize = it) })
                Text("  aliran ")
                Switch(b.pressureFlow, { studio.brush = b.copy(pressureFlow = it) })
            }
        }
    }
    GlassBar {
        swatches.forEach { c ->
            Box(Modifier.padding(4.dp).size(32.dp).clip(CircleShape).background(Color(c))
                .border(if (studio.color == c) 3.dp else 1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                .clickable { studio.color = c })
        }
    }
    GlassBar {
        TextButton({ open = !open }) { Text(if (open) "Tutup" else "Atur") }
        BrushType.entries.forEach { t ->
            FilterChip(studio.type == t, { studio.type = t }, { Text(t.label) }, Modifier.padding(horizontal = 3.dp))
        }
    }
}

private fun percent(v: Float) = "${(v * 100).roundToInt()}%"

@Composable
private fun Setting(label: String, value: Float, range: ClosedFloatingPointRange<Float>, change: (Float) -> Unit) {
    Text(label)
    Slider(value, change, valueRange = range)
}

val BrushType.label get() = when (this) {
    BrushType.Pencil -> "Pensil"; BrushType.Pen -> "Pena"; BrushType.Ink -> "Tinta"; BrushType.Watercolor -> "Cat air"
    BrushType.Oil -> "Cat minyak"; BrushType.Acrylic -> "Akrilik"; BrushType.Airbrush -> "Airbrush"; BrushType.Marker -> "Spidol"
    BrushType.Charcoal -> "Arang"; BrushType.Eraser -> "Penghapus"; BrushType.Blur -> "Blur"; BrushType.Clone -> "Klon"
    BrushType.Liquify -> "Liquify"
}

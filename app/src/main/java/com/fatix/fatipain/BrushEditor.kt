package com.fatix.fatipain

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.engine.Texture
import com.fatix.fatipain.engine.defaultBrush
import kotlin.math.roundToInt

private val tabs = listOf("Goresan", "Kepala", "Tekstur", "Lukis", "Khusus")

@Composable
fun BrushEditor(studio: StudioViewModel) {
    val before = remember { studio.brush }
    var tab by remember { mutableIntStateOf(0) }
    val b = studio.brush
    val color = MaterialTheme.colorScheme.onSurface.toArgb()
    fun close() { studio.dialog = "" }

    @Composable
    fun value(label: String, shown: String, v: Float, range: ClosedFloatingPointRange<Float>, set: (Float) -> Unit) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(label); Text(shown) }
        Slider(v, set, valueRange = range)
    }
    @Composable
    fun percent(label: String, v: Float, min: Float, max: Float, set: (Float) -> Unit) =
        value(label, "${(v * 100).roundToInt()}", v, min..max, set)

    Surface(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.widthIn(max = 480.dp).padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                TextButton({ studio.brush = before; close() }) { Text("✕") }
                TextButton({ close() }) { Text("✓") }
            }
            val picture = remember(b, color) { sample(b, color).asImageBitmap() }
            Image(picture, "Pratinjau", Modifier.fillMaxWidth().height(90.dp))
            Column(Modifier.height(230.dp).verticalScroll(rememberScrollState())) {
                when (tab) {
                    0 -> {
                        value("Ukuran", "${b.size.roundToInt()}px", b.size, 1f..300f) { studio.brush = b.copy(size = it) }
                        percent("Opasitas", b.opacity, 0.05f, 1f) { studio.brush = b.copy(opacity = it) }
                        percent("Menghaluskan", b.stabilizer, 0f, 1f) { studio.brush = b.copy(stabilizer = it) }
                        percent("Jarak", b.spacing, 0.02f, 1f) { studio.brush = b.copy(spacing = it) }
                        percent("Jitter", b.scatter, 0f, 4f) { studio.brush = b.copy(scatter = it) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Tekanan: ukuran ")
                            Switch(b.pressureSize, { studio.brush = b.copy(pressureSize = it) })
                            Text(" aliran ")
                            Switch(b.pressureFlow, { studio.brush = b.copy(pressureFlow = it) })
                        }
                    }
                    1 -> {
                        percent("Kekerasan", b.hardness, 0f, 0.95f) { studio.brush = b.copy(hardness = it) }
                        percent("Ketebalan ujung", b.flat, 0.1f, 1f) { studio.brush = b.copy(flat = it) }
                        value("Sudut", "${b.nib.roundToInt()}°", b.nib, -90f..90f) { studio.brush = b.copy(nib = it) }
                    }
                    2 -> Texture.entries.forEach { t ->
                        val name = when (t) { Texture.Smooth -> "Halus"; Texture.Grain -> "Butiran"; Texture.Bristle -> "Serat"; Texture.Wet -> "Basah" }
                        FilterChip(b.texture == t, { studio.brush = b.copy(texture = t) }, { Text(name) })
                    }
                    3 -> {
                        percent("Aliran", b.flow, 0.02f, 1f) { studio.brush = b.copy(flow = it) }
                        percent("Campur warna", b.wet, 0f, 1f) { studio.brush = b.copy(wet = it) }
                    }
                    else -> Button({ studio.brush = defaultBrush(b.type) }) { Text("Kembalikan ke bawaan") }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                tabs.forEachIndexed { i, name -> FilterChip(tab == i, { tab = i }, { Text(name) }, Modifier.padding(end = 4.dp)) }
            }
        }
    }
}

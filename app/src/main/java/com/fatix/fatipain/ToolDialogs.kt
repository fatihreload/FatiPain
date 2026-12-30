package com.fatix.fatipain

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.fatix.fatipain.engine.placeText
import kotlin.math.roundToInt

@Composable
fun ToolDialogs(studio: StudioViewModel) {
    ExtraDialogs(studio)
    studio.textAt?.let { at ->
        var text by remember { mutableStateOf("") }
        var size by remember { mutableFloatStateOf(96f) }
        var family by remember { mutableStateOf("sans-serif") }
        var bold by remember { mutableStateOf(false) }
        var italic by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { studio.textAt = null },
            title = { Text("Tambah teks") },
            text = {
                Column {
                    OutlinedTextField(text, { text = it.take(500) }, label = { Text("Teks") }, maxLines = 5)
                    Text("Ukuran ${size.roundToInt()} px")
                    Slider(size, { size = it }, valueRange = 12f..400f)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Sans" to "sans-serif", "Serif" to "serif", "Mono" to "monospace").forEach { (name, id) ->
                            FilterChip(family == id, { family = id }, { Text(name) })
                        }
                        FilterChip(bold, { bold = !bold }, { Text("Tebal") })
                        FilterChip(italic, { italic = !italic }, { Text("Miring") })
                    }
                }
            },
            confirmButton = {
                TextButton({
                    val ok = studio.engine.placeText(text, at.x, at.y, studio.color.toInt(), size, family, bold, italic)
                    studio.message = if (ok) null else "Teks terlalu besar, atau layer tersembunyi"
                    studio.textAt = null
                    studio.frame.intValue++
                }, enabled = text.isNotBlank()) { Text("Tempatkan") }
            },
            dismissButton = { TextButton({ studio.textAt = null }) { Text("Batal") } }
        )
    }
    studio.cropArea?.let { area ->
        AlertDialog(
            onDismissRequest = { studio.cropArea = null },
            title = { Text("Potong kanvas?") },
            text = { Text("Semua layer dipotong menjadi ${area.width()} × ${area.height()} px.") },
            confirmButton = {
                TextButton({ studio.engine.crop(area); studio.cropArea = null; studio.tool = Tool.Brush; studio.sync() }) { Text("Potong") }
            },
            dismissButton = { TextButton({ studio.cropArea = null }) { Text("Batal") } }
        )
    }
}

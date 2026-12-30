package com.fatix.fatipain

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.engine.*
import com.fatix.fatipain.ui.GlassBar
import kotlin.math.roundToInt

@Composable
fun SelectionPanel(studio: StudioViewModel) {
    val engine = studio.engine
    studio.frame.intValue // values live in the engine
    val f = engine.floating ?: return
    fun redraw(action: () -> Unit) { action(); studio.frame.intValue++ }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f), contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            studio.frame.intValue
            Text("Drag the canvas to move. Size ${(f.scale * 100).roundToInt()}%")
            Slider(f.scale, { v -> redraw { f.scale = v } }, valueRange = 0.1f..4f)
            Text("Rotate ${f.angle.roundToInt()}°")
            Slider(f.angle, { v -> redraw { f.angle = v } }, valueRange = -180f..180f)
        }
    }
    GlassBar {
        studio.frame.intValue
        TextButton({ redraw { f.flipped = !f.flipped } }) { Text("Flip") }
        FilterChip(f.distort, { redraw { f.distort = !f.distort } }, { Text("Distorsi") })
        if (f.label == null) FilterChip(f.keep, { redraw { f.keep = !f.keep } }, { Text("Keep original") })
        if (f.label == null) TextButton({ redraw { engine.deleteFloating() } }) { Text("Delete") }
        TextButton({ redraw { engine.cancel() } }) { Text("Cancel") }
        TextButton({ redraw { engine.applyFloating() } }) { Text("Apply") }
    }
}

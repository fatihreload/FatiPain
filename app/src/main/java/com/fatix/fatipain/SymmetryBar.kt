package com.fatix.fatipain

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.engine.radialCopy
import kotlin.math.roundToInt

/** Pola > Simetri: repeats the active layer around the tapped centre. */
@Composable
fun SymmetryBar(studio: StudioViewModel) {
    var count by remember { mutableIntStateOf(5) }
    var fan by remember { mutableFloatStateOf(100f) }
    var mirror by remember { mutableStateOf(false) }
    val view = studio.viewport
    fun done() {
        view.vertices.clear()
        studio.tool = Tool.Brush
        studio.message = null
    }
    Surface(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text("Bidang $count")
            Slider(count.toFloat(), { count = it.roundToInt() }, valueRange = 2f..16f)
            Text("Kipas ${fan.roundToInt()}")
            Slider(fan, { fan = it }, valueRange = 10f..100f)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TextButton({ done() }) { Text("✕") }
                FilterChip(mirror && count % 2 == 0, { mirror = !mirror }, { Text("Pantulkan") }, enabled = count % 2 == 0)
                TextButton({
                    val c = view.vertices.firstOrNull()
                    if (c != null) studio.engine.radialCopy(c.x, c.y, count, fan / 100f, mirror && count % 2 == 0)
                    studio.frame.intValue++
                    done()
                }) { Text("✓") }
            }
        }
    }
}

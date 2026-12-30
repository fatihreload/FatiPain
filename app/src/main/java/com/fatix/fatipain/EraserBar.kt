package com.fatix.fatipain

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Size slider for the eraser, with a circle on the canvas while it is dragged. */
@Composable
fun EraserBar(studio: StudioViewModel) {
    val b = studio.brush
    val view = studio.viewport
    Surface(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.widthIn(max = 420.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Ukuran penghapus ${b.size.roundToInt()} px")
            Slider(b.size, {
                studio.brush = b.copy(size = it)
                view.cursorSize = it
                view.cursor = Offset(view.document.width / 2f, view.document.height / 2f)
            }, valueRange = 2f..300f, onValueChangeFinished = { view.cursor = null })
        }
    }
}

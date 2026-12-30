package com.fatix.fatipain

import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.canvas.Symmetry
import com.fatix.fatipain.engine.flip
import com.fatix.fatipain.ui.GlassBar
import kotlin.math.*

@Composable
fun ToolBar(studio: StudioViewModel, modifier: Modifier) {
    var picking by remember { mutableStateOf(false) }
    val view = studio.viewport
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        GlassBar {
            Tool.entries.forEach { t ->
                FilterChip(studio.tool == t, { studio.tool = t; studio.message = null }, { Text(t.name) }, Modifier.padding(horizontal = 3.dp))
            }
            TextButton({ picking = true }) { Text("Color") }
            TextButton({
                view.symmetry = Symmetry.entries[(view.symmetry.ordinal + 1) % 4]
                studio.engine.mirrorX = view.symmetry == Symmetry.Vertical || view.symmetry == Symmetry.Quad
                studio.engine.mirrorY = view.symmetry == Symmetry.Horizontal || view.symmetry == Symmetry.Quad
            }) { Text("Symmetry: ${view.symmetry.name}") }
            TextButton({ view.guides.next(view.document.width.toFloat(), view.document.height.toFloat()) }) {
                Text("Guide: ${view.guides.mode.label}")
            }
            FilterChip(view.grid, { view.grid = !view.grid }, { Text("Grid") })
            TextButton({ studio.engine.flip(true); studio.frame.intValue++ }) { Text("Flip H") }
            TextButton({ studio.engine.flip(false); studio.frame.intValue++ }) { Text("Flip V") }
        }
        studio.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (picking) ColorDialog(studio) { picking = false }
}

@Composable
private fun ColorDialog(studio: StudioViewModel, close: () -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(studio.color.toInt(), it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var saturation by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value))
    fun choose(p: Offset, size: Float) {
        val d = p - Offset(size / 2, size / 2)
        hue = (Math.toDegrees(atan2(d.y, d.x).toDouble()).toFloat() + 360) % 360
        saturation = (d.getDistance() / (size / 2)).coerceAtMost(1f)
    }
    AlertDialog(
        onDismissRequest = close,
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(220.dp)
                    .pointerInput(Unit) { detectTapGestures { choose(it, size.width.toFloat()) } }
                    .pointerInput(Unit) { detectDragGestures { change, _ -> choose(change.position, size.width.toFloat()) } }
                ) {
                    drawCircle(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                    drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent)))
                    val a = Math.toRadians(hue.toDouble())
                    val r = saturation * size.width / 2
                    drawCircle(Color.Black, 8.dp.toPx(), center + Offset(cos(a).toFloat() * r, sin(a).toFloat() * r), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                }
                Text("Brightness")
                Slider(value, { value = it })
                Box(Modifier.size(64.dp, 32.dp).background(Color(argb)))
                Text("#%06X".format(argb and 0xFFFFFF))
            }
        },
        confirmButton = { TextButton({ studio.color = argb.toLong() and 0xFFFFFFFFL; close() }) { Text("Use") } },
        dismissButton = { TextButton(close) { Text("Cancel") } }
    )
}

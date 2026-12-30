package com.fatix.fatipain

import android.graphics.ColorMatrix
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private fun matrixOf(brightness: Float, contrast: Float, saturation: Float) = ColorMatrix().apply {
    setSaturation(saturation)
    val c = contrast
    val t = 128 * (1 - c) + brightness
    postConcat(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f)))
}

/** Sits at the bottom so the canvas shows the result while sliding. */
@Composable
fun AdjustPanel(studio: StudioViewModel) {
    val engine = studio.engine
    val curve = studio.dialog == "curve"
    var a by remember(curve) { mutableFloatStateOf(if (curve) 64f else 0f) }
    var b by remember(curve) { mutableFloatStateOf(if (curve) 128f else 1f) }
    var c by remember(curve) { mutableFloatStateOf(if (curve) 191f else 1f) }
    val revision = studio.revision

    // A new value cancels the pending run, so dragging stays responsive.
    LaunchedEffect(curve, a, b, c, revision) {
        delay(60)
        val base = engine.layers[engine.active].tiles
        val result = withContext(Dispatchers.Default) {
            if (curve) engine.curved(curveLut(a, b, c)) else engine.filtered(matrixOf(a, b, c))
        }
        engine.preview = result?.let { base to it }
        studio.message = if (result == null) "Layer terkunci atau tersembunyi" else null
        studio.frame.intValue++
    }
    DisposableEffect(Unit) { onDispose { engine.preview = null; studio.frame.intValue++ } }

    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(if (curve) "Bayangan" else "Kecerahan")
            Slider(a, { a = it }, valueRange = if (curve) 0f..255f else -100f..100f)
            Text(if (curve) "Tengah" else "Kontras")
            Slider(b, { b = it }, valueRange = if (curve) 0f..255f else 0.5f..1.5f)
            Text(if (curve) "Terang" else "Saturasi")
            Slider(c, { c = it }, valueRange = if (curve) 0f..255f else 0f..2f)
            Row {
                TextButton({ studio.dialog = "" }) { Text("Batal") }
                Spacer(Modifier.weight(1f))
                TextButton({
                    if (curve) studio.curve(curveLut(a, b, c)) else studio.adjust(matrixOf(a, b, c))
                    studio.dialog = ""
                }) { Text("Terapkan") }
            }
        }
    }
}

package com.fatix.fatipain

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import com.fatix.fatipain.engine.render

/** Overview of the whole picture. Tap to centre the view on that spot. */
@Composable
fun Navigator(studio: StudioViewModel, modifier: Modifier) {
    val engine = studio.engine
    val revision = studio.revision
    val scale = 360f / maxOf(engine.width, engine.height)
    val w = maxOf(1, (engine.width * scale).toInt())
    val h = maxOf(1, (engine.height * scale).toInt())
    val image = remember(revision, w, h, studio.viewport.paper) {
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.drawColor(studio.viewport.paper.argb)
            canvas.scale(scale, scale)
            engine.render(canvas, true, false)
        }.asImageBitmap()
    }
    val size = with(LocalDensity.current) { DpSize(w.toDp(), h.toDp()) }
    Image(image, "Navigator", modifier.size(size.width, size.height).border(size.width / 80, MaterialTheme.colorScheme.primary)
        .pointerInput(scale) { detectTapGestures { studio.viewport.centerOn(Offset(it.x / scale, it.y / scale)) } })
}

package com.fatix.fatipain.canvas

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInteropFilter
import com.fatix.fatipain.engine.*
import com.fatix.fatipain.engine.Brush
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onSizeChanged

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DrawingSurface(
    viewport: Viewport, engine: DrawingEngine, frame: MutableIntState,
    brush: () -> Brush, color: () -> Int, modifier: Modifier = Modifier
) {
    val touch = remember { TouchController(viewport, engine) { frame.intValue++ } }
    touch.brush = brush
    touch.color = color
    val tilePaint = remember { android.graphics.Paint() }
    val checker = remember {
        val pixels = IntArray(64 * 64) { i ->
            if ((i % 64 / 32 + i / 64 / 32) % 2 == 0) 0xFFFFFFFF.toInt() else 0xFFCCCCCC.toInt()
        }
        val tile = Bitmap.createBitmap(pixels, 64, 64, Bitmap.Config.ARGB_8888).asImageBitmap()
        ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    }
    Canvas(
        modifier.clipToBounds()
            .onSizeChanged(viewport::resize)
            .pointerInteropFilter { touch.handle(it) }
    ) {
        val w = viewport.document.width.toFloat()
        val h = viewport.document.height.toFloat()
        withTransform({
            translate(size.width / 2 + viewport.offset.x, size.height / 2 + viewport.offset.y)
            rotate(viewport.degrees, Offset.Zero)
            scale(viewport.scale, viewport.scale, Offset.Zero)
            translate(-w / 2, -h / 2)
        }) {
            val area = Size(w, h)
            when (viewport.paper) {
                Paper.White -> drawRect(Color.White, size = area)
                Paper.Cream -> drawRect(Color(0xFFF3E9D2), size = area)
                Paper.Black -> drawRect(Color.Black, size = area)
                Paper.Transparent -> drawRect(checker, size = area)
            }
            frame.intValue // redraw when the engine changes
            clipRect(0f, 0f, w, h) {
                drawIntoCanvas { target ->
                    tilePaint.isFilterBitmap = viewport.scale < 2f
                    fun layer(tiles: Map<android.graphics.Point, Bitmap>, opacity: Float) {
                        tilePaint.alpha = (opacity * 255).toInt()
                        tiles.forEach { (k, t) -> target.nativeCanvas.drawBitmap(t, k.x * TILE.toFloat(), k.y * TILE.toFloat(), tilePaint) }
                    }
                    layer(engine.tiles, 1f)
                    layer(engine.stroke, engine.brush?.opacity ?: 1f)
                }
            }
        }
    }
}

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
    brush: () -> Brush, color: () -> Int,
    action: () -> ((Offset, Offset) -> Unit)?, modifier: Modifier = Modifier
) {
    val touch = remember { TouchController(viewport, engine) { frame.intValue++ } }
    touch.brush = brush
    touch.color = color
    touch.action = action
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
            scale(if (viewport.mirrored) -viewport.scale else viewport.scale, viewport.scale, Offset.Zero)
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
                drawIntoCanvas { engine.render(it.nativeCanvas, viewport.scale < 2f, viewport.paper == Paper.Transparent) }
                val line = 2f / viewport.scale
                if (viewport.grid) for (k in 1..7) {
                    drawLine(Color(0x77808080), Offset(w * k / 8, 0f), Offset(w * k / 8, h), line)
                    drawLine(Color(0x77808080), Offset(0f, h * k / 8), Offset(w, h * k / 8), line)
                }
                val trace = viewport.trace
                if (trace.size > 1) {
                    val teal = Color(0xFF12B5A5)
                    val a = trace.first()
                    val b = trace.last()
                    val corner = Offset(minOf(a.x, b.x), minOf(a.y, b.y))
                    val box = Size(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y))
                    val style = androidx.compose.ui.graphics.drawscope.Stroke(line)
                    when (viewport.preview) {
                        Preview.Box -> drawRect(teal, corner, box, style = style)
                        Preview.Oval -> drawOval(teal, corner, box, style = style)
                        Preview.Line -> drawLine(teal, a, b, line)
                        Preview.Path -> for (k in 1 until trace.size) drawLine(teal, trace[k - 1], trace[k], line)
                    }
                }
                val s = viewport.symmetry
                if (s == Symmetry.Vertical || s == Symmetry.Quad) drawLine(Color(0xFF12B5A5), Offset(w / 2, 0f), Offset(w / 2, h), line)
                if (s == Symmetry.Horizontal || s == Symmetry.Quad) drawLine(Color(0xFF12B5A5), Offset(0f, h / 2), Offset(w, h / 2), line)
            }
            // Outside the clip: vanishing points may sit beyond the canvas.
            val teal = Color(0xFF12B5A5)
            val corners = viewport.vertices
            corners.forEachIndexed { k, p ->
                drawCircle(teal, 10f / viewport.scale, p)
                if (k > 0) drawLine(teal, corners[k - 1], p, 3f / viewport.scale)
            }
            engine.floating?.takeIf { it.handles }?.corners()?.let { q ->
                for (k in 0..3) drawCircle(teal, 18f / viewport.scale, Offset(q[2 * k], q[2 * k + 1]))
            }
            viewport.cursor?.let {
                val r = viewport.cursorSize / 2
                val style = androidx.compose.ui.graphics.drawscope.Stroke(3f / viewport.scale)
                drawCircle(Color.Black, r, it, style = style)
                drawCircle(Color.White, r + 2f / viewport.scale, it, style = style)
            }
            drawGuides(viewport.guides, maxOf(w, h), 2f / viewport.scale)
        }
    }
}

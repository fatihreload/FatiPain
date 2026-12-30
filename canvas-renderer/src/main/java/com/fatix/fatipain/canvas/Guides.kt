package com.fatix.fatipain.canvas

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.*

enum class Guide(val label: String) { Off("Off"), Ruler("Ruler"), OnePoint("1-point"), TwoPoint("2-point") }

private fun Offset.unit() = getDistance().let { if (it == 0f) Offset(1f, 0f) else this / it }
private fun dot(a: Offset, b: Offset) = a.x * b.x + a.y * b.y

/** Draggable ruler ends or vanishing points, in document coordinates. */
class Guides {
    var mode by mutableStateOf(Guide.Off)
    var points by mutableStateOf(listOf<Offset>())
        private set
    private var start = Offset.Zero
    private var direction: Offset? = null

    fun set(target: Guide, w: Float, h: Float) {
        mode = Guide.entries[(target.ordinal + Guide.entries.size - 1) % Guide.entries.size]
        next(w, h)
    }

    fun next(w: Float, h: Float) {
        mode = Guide.entries[(mode.ordinal + 1) % Guide.entries.size]
        points = when (mode) {
            Guide.Off -> emptyList()
            Guide.Ruler -> listOf(Offset(w * 0.2f, h / 2), Offset(w * 0.8f, h / 2))
            Guide.OnePoint -> listOf(Offset(w / 2, h / 2))
            Guide.TwoPoint -> listOf(Offset(w * 0.05f, h * 0.45f), Offset(w * 0.95f, h * 0.45f))
        }
    }

    fun handle(p: Offset, radius: Float) = if (mode == Guide.Off) -1 else points.indexOfFirst { (it - p).getDistance() <= radius }

    fun move(index: Int, to: Offset) {
        points = points.mapIndexed { i, old -> if (i == index) to else old }
    }

    fun begin(at: Offset) {
        start = at
        direction = null
    }

    /** The point to paint, or null while the stroke direction is still unclear. */
    fun constrain(p: Offset, slop: Float): Offset? {
        if (mode == Guide.Off) return p
        if (mode == Guide.Ruler) {
            val along = (points[1] - points[0]).unit()
            return points[0] + along * dot(p - points[0], along)
        }
        val delta = p - start
        val locked = direction ?: run {
            if (delta == Offset.Zero) return start
            if (delta.getDistance() < slop) return null
            val fixed = if (mode == Guide.OnePoint) listOf(Offset(1f, 0f), Offset(0f, 1f)) else listOf(Offset(0f, 1f))
            (fixed + points.map { (it - start).unit() }).maxByOrNull { abs(dot(delta.unit(), it)) }!!
        }
        direction = locked
        return start + locked * dot(delta, locked)
    }
}

internal fun DrawScope.drawGuides(guides: Guides, extent: Float, line: Float) {
    val points = guides.points
    if (guides.mode == Guide.Off || points.isEmpty()) return
    val strong = Color(0xFFFF7A9C)
    val faint = Color(0x55FF7A9C)
    if (guides.mode == Guide.Ruler) {
        val far = (points[1] - points[0]).unit() * (extent * 3)
        drawLine(strong, points[0] - far, points[1] + far, line)
    } else {
        points.forEach { vp ->
            for (k in 0 until 24) {
                val a = k * PI.toFloat() / 12
                drawLine(faint, vp, vp + Offset(cos(a), sin(a)) * (extent * 3), line / 2)
            }
        }
        val y = points[0].y
        if (points.size == 1) drawLine(strong, Offset(-extent, y), Offset(extent * 2, y), line)
        else drawLine(strong, points[0], points[1], line)
    }
    points.forEach {
        drawCircle(Color.White, line * 10, it)
        drawCircle(strong, line * 7, it)
    }
}

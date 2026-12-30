package com.fatix.fatipain.canvas

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.*

enum class Guide(val label: String) { Off("Off"), Ruler("Ruler"), OnePoint("1-point"), TwoPoint("2-point"), ThreePoint("3-point"), Isometric("Isometric"), Ellipse("Ellipse"), Hatch("Hatch"), Curve("Curve") }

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
            Guide.Off, Guide.Isometric -> emptyList()
            Guide.ThreePoint -> listOf(Offset(w * 0.05f, h * 0.35f), Offset(w * 0.95f, h * 0.35f), Offset(w / 2, h * 0.95f))
            Guide.Ellipse -> listOf(Offset(w / 2, h / 2), Offset(w * 0.8f, h * 0.7f))
            Guide.Ruler, Guide.Hatch -> listOf(Offset(w * 0.2f, h / 2), Offset(w * 0.8f, h / 2))
            Guide.OnePoint -> listOf(Offset(w / 2, h / 2))
            Guide.TwoPoint -> listOf(Offset(w * 0.05f, h * 0.45f), Offset(w * 0.95f, h * 0.45f))
            // left, right, top, bottom
            Guide.Curve -> listOf(Offset(0f, h / 2), Offset(w, h / 2), Offset(w / 2, 0f), Offset(w / 2, h))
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
        if (mode == Guide.Ellipse) {
            val c = points[0]
            val rx = maxOf(1f, abs(points[1].x - c.x))
            val ry = maxOf(1f, abs(points[1].y - c.y))
            val a = atan2((p.y - c.y) / ry, (p.x - c.x) / rx)
            return c + Offset(cos(a) * rx, sin(a) * ry)
        }
        if (mode == Guide.Hatch) {
            val along = (points[1] - points[0]).unit()
            return start + along * dot(p - start, along)
        }
        if (mode == Guide.Curve) {
            val d = p - start
            if (d.getDistance() < slop && direction == null) return null
            val axis = direction ?: (if (abs(d.x) >= abs(d.y)) Offset(1f, 0f) else Offset(0f, 1f))
            direction = axis
            val i = if (axis.x == 1f) 0 else 2
            return onArc(points[i], points[i + 1], start, p)
        }
        val delta = p - start
        val locked = direction ?: run {
            if (delta == Offset.Zero) return start
            if (delta.getDistance() < slop) return null
            val fixed = when (mode) {
                Guide.OnePoint -> listOf(Offset(1f, 0f), Offset(0f, 1f))
                Guide.TwoPoint -> listOf(Offset(0f, 1f))
                Guide.Isometric -> listOf(Offset(0f, 1f), Offset(0.866f, 0.5f), Offset(0.866f, -0.5f))
                else -> emptyList()
            }
            (fixed + points.map { (it - start).unit() }).maxByOrNull { abs(dot(delta.unit(), it)) }!!
        }
        direction = locked
        return start + locked * dot(delta, locked)
    }
}

/** Nearest point to p on the circle through a, b and c; on line ab if they are almost straight. */
internal fun onArc(a: Offset, b: Offset, c: Offset, p: Offset): Offset {
    val u = b - a
    val v = c - a
    val d = 2 * (u.x * v.y - u.y * v.x)
    if (abs(d) < u.getDistance() * 2f) return a + u.unit() * dot(p - a, u.unit())
    val uu = dot(u, u)
    val vv = dot(v, v)
    val center = a + Offset((v.y * uu - u.y * vv) / d, (u.x * vv - v.x * uu) / d)
    return center + (p - center).unit() * (a - center).getDistance()
}

internal fun DrawScope.drawGuides(guides: Guides, extent: Float, line: Float) {
    val points = guides.points
    if (guides.mode == Guide.Off) return
    if (guides.mode == Guide.Isometric) {
        for (k in -12..24) {
            val o = k * extent / 12
            drawLine(Color(0x55FF7A9C), Offset(o, 0f), Offset(o, extent), line / 2)
            drawLine(Color(0x55FF7A9C), Offset(0f, o), Offset(extent, o + extent * 0.577f), line / 2)
            drawLine(Color(0x55FF7A9C), Offset(0f, o), Offset(extent, o - extent * 0.577f), line / 2)
        }
        return
    }
    if (points.isEmpty()) return
    val strong = Color(0xFFFF7A9C)
    val faint = Color(0x55FF7A9C)
    if (guides.mode == Guide.Hatch) {
        val along = (points[1] - points[0]).unit()
        val across = Offset(-along.y, along.x) * (extent / 16)
        for (k in -20..20) {
            val at = points[0] + across * k.toFloat()
            drawLine(faint, at - along * (extent * 2), at + along * (extent * 2), line / 2)
        }
        drawLine(strong, points[0], points[1], line)
    } else if (guides.mode == Guide.Ellipse) {
        val half = Offset(abs(points[1].x - points[0].x), abs(points[1].y - points[0].y))
        drawOval(strong, points[0] - half, androidx.compose.ui.geometry.Size(half.x * 2, half.y * 2),
            style = androidx.compose.ui.graphics.drawscope.Stroke(line))
    } else if (guides.mode == Guide.Curve) {
        for (i in listOf(0, 2)) for (k in -4..4) {
            val a = points[i]
            val b = points[i + 1]
            val across = (b - a).unit().let { Offset(-it.y, it.x) }
            val through = (a + b) / 2f + across * (k * extent / 10)
            var last = a
            for (s in 1..32) {
                val t = s / 32f
                val next = onArc(a, b, through, a + (b - a) * t + across * (k * extent / 10 * 4 * t * (1 - t)))
                drawLine(faint, last, next, line / 2)
                last = next
            }
        }
    } else if (guides.mode == Guide.Ruler) {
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

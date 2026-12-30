package com.fatix.fatipain.canvas

import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import com.fatix.fatipain.engine.*
import kotlin.math.*

/** One pointer draws, two navigate. After a stylus is seen, fingers never draw. */
class TouchController(private val viewport: Viewport, private val engine: DrawingEngine, private val changed: () -> Unit) {
    lateinit var brush: () -> Brush
    lateinit var color: () -> Int
    lateinit var action: () -> ((Offset, Offset) -> Unit)?
    private var pending: ((Offset, Offset) -> Unit)? = null
    private var from = Offset.Zero
    private var moving = false
    private var grab = -1
    private var corner = -1
    private var to = Offset.Zero
    private var drawing = -1
    private var byStylus = false
    private var stylusSeen = false
    private var last: Triple<Offset, Float, Float>? = null

    fun handle(e: MotionEvent): Boolean {
        val i = e.actionIndex
        val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                last = null
                val type = e.getToolType(i)
                val stylus = type == MotionEvent.TOOL_TYPE_STYLUS || type == MotionEvent.TOOL_TYPE_ERASER
                if (stylus) stylusSeen = true
                if (stylus && !byStylus) stop(false)
                if (drawing == -1 && (stylus || (!stylusSeen && e.pointerCount == 1))) {
                    drawing = id
                    byStylus = stylus
                    val b = brush()
                    val eraserEnd = type == MotionEvent.TOOL_TYPE_ERASER
                    moving = engine.floating != null && !eraserEnd
                    val start = viewport.toDocument(Offset(e.getX(i), e.getY(i)))
                    corner = engine.floating?.takeIf { it.handles }?.corners()?.let { q ->
                        (0..3).firstOrNull { (Offset(q[2 * it], q[2 * it + 1]) - start).getDistance() <= 70f / viewport.scale }
                    } ?: -1
                    from = viewport.toDocument(Offset(e.getX(i), e.getY(i)))
                    grab = if (eraserEnd) -1 else viewport.guides.handle(from, 70f / viewport.scale)
                    pending = if (moving || grab >= 0) ({ _: Offset, _: Offset -> }) else if (eraserEnd) null else action()
                    viewport.guides.begin(from)
                    viewport.trace.clear()
                    to = from
                    if (pending == null) engine.begin(if (eraserEnd) defaultBrush(BrushType.Eraser) else b, color())
                    add(e, i)
                } else if (!byStylus && drawing != -1 && e.eventTime - e.downTime < 250) stop(false)
            }
            MotionEvent.ACTION_MOVE -> {
                val index = e.findPointerIndex(drawing)
                if (index >= 0) {
                    for (h in 0 until e.historySize) {
                        val p = viewport.toDocument(Offset(e.getHistoricalX(index, h), e.getHistoricalY(index, h)))
                        val q = viewport.guides.constrain(p, 12f / viewport.scale) ?: continue
                        engine.point(q.x, q.y, if (byStylus) e.getHistoricalPressure(index, h) else 1f)
                    }
                    add(e, index)
                } else if (drawing == -1 && e.pointerCount >= 2) navigate(e)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (last != null && drawing == -1) viewport.snapRotation()
                last = null
                if (id == drawing) {
                    // 0x20 is MotionEvent.FLAG_CANCELED: the system judged this a palm.
                    val palm = e.flags and 0x20 != 0
                    if (!palm) add(e, i, true)
                    stop(!palm)
                }
            }
            MotionEvent.ACTION_CANCEL -> { last = null; stop(false) }
        }
        changed()
        return true
    }

    private fun add(e: MotionEvent, i: Int, finishing: Boolean = false) {
        val p = viewport.toDocument(Offset(e.getX(i), e.getY(i)))
        if (grab >= 0) viewport.guides.move(grab, p)
        else if (moving) engine.floating?.let {
            if (it.anchor && corner >= 0) {
                val c = it.center()
                val pivot = Offset(c.x, c.y)
                val before = (to - pivot).getDistance()
                if (before > 1f) it.scale = (it.scale * (p - pivot).getDistance() / before).coerceIn(0.05f, 20f)
            }
            else if (corner >= 0) { it.pull[2 * corner] += p.x - to.x; it.pull[2 * corner + 1] += p.y - to.y }
            else { it.dx += p.x - to.x; it.dy += p.y - to.y }
        }
        else if (pending != null) viewport.trace.add(p)
        to = p
        engine.brush?.let { viewport.cursor = p; viewport.cursorSize = it.size }
        // A lifting stylus reports near-zero pressure, so keep a small floor.
        val q = viewport.guides.constrain(p, 12f / viewport.scale) ?: return
        engine.point(q.x, q.y, if (byStylus) e.getPressure(i).coerceAtLeast(0.05f) else 1f, finishing)
    }

    private fun stop(keep: Boolean) {
        if (drawing == -1) return
        val tool = pending
        if (tool != null) { if (keep) tool(from, to) }
        else if (keep) engine.end() else engine.cancel()
        pending = null
        moving = false
        grab = -1
        viewport.trace.clear()
        viewport.cursor = null
        drawing = -1
        byStylus = false
    }

    private fun navigate(e: MotionEvent) {
        val a = Offset(e.getX(0), e.getY(0))
        val b = Offset(e.getX(1), e.getY(1))
        val now = Triple((a + b) / 2f, (b - a).getDistance(), Math.toDegrees(atan2(b.y - a.y, b.x - a.x).toDouble()).toFloat())
        last?.let { (center, distance, angle) ->
            if (distance > 0f) viewport.transform(center, now.first - center, now.second / distance, (now.third - angle + 540f) % 360f - 180f)
        }
        last = now
    }
}

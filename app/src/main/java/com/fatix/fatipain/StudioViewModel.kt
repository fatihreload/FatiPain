package com.fatix.fatipain

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import java.io.File
import com.fatix.fatipain.canvas.Preview
import com.fatix.fatipain.canvas.Viewport
import com.fatix.fatipain.engine.*

enum class Tool { Brush, Eyedropper, Fill, Gradient, Select, Lasso, Text, Crop, Line, Box, Circle, Wand, SameColor, Polygon, Arc, Pattern, SelectEllipse, SelectBrush, Straighten, Path, SelectPath, Symmetry }

class StudioViewModel(app: Application) : AndroidViewModel(app) {
    val viewport = Viewport()
    val engine = DrawingEngine()
    val frame = mutableIntStateOf(0)
    var dark by mutableStateOf(app.getSharedPreferences("studio", 0).getBoolean("dark", true))
    var color by mutableLongStateOf(0xFF1B1B1F)
    var type by mutableStateOf(BrushType.Pen)
    private val brushes = mutableStateMapOf<BrushType, Brush>()
    val folder = File(app.filesDir, "projects").apply { mkdirs() }
    val prefs = app.getSharedPreferences("studio", 0)
    var name by mutableStateOf(prefs.getString("last", null) ?: "Untitled")
    var busy by mutableStateOf(false)
    val lock = Mutex()
    var savedLayers: Any = engine.layers
    var savedPaper = viewport.paper

    var tool by mutableStateOf(Tool.Brush)
    var message by mutableStateOf<String?>(null)

    fun toolAction(): ((Offset, Offset) -> Unit)? {
        viewport.preview = when (tool) {
            Tool.Select, Tool.Crop, Tool.Box -> Preview.Box
            Tool.Circle, Tool.SelectEllipse -> Preview.Oval
            Tool.Line, Tool.Arc, Tool.Gradient, Tool.Straighten -> Preview.Line
            else -> Preview.Path
        }
        return when (tool) {
            Tool.Brush -> null
            Tool.Polygon -> { _, e ->
                val points = viewport.vertices
                if (points.size >= 3 && (points.first() - e).getDistance() <= 50f / viewport.scale) {
                    lift(points.toList())
                    points.clear()
                } else points.add(e)
                Unit
            }
            Tool.Path, Tool.SelectPath -> { _, e ->
                val points = viewport.vertices
                val near = 50f / viewport.scale
                val closing = points.size >= 3 && (points.first() - e).getDistance() <= near
                val ending = tool == Tool.Path && points.size >= 2 && (points.last() - e).getDistance() <= near
                if (closing || ending) {
                    val curve = spline(points.toList(), closing)
                    if (tool == Tool.Path) shape(curve) else lift(curve)
                    points.clear()
                    frame.intValue++
                } else points.add(e)
                Unit
            }
            Tool.Symmetry -> { _, e ->
                viewport.vertices.clear()
                viewport.vertices.add(e)
                Unit
            }
            Tool.Arc -> { a, b ->
                // The bulge side follows the drag direction.
                val control = (a + b) / 2f + Offset(a.y - b.y, b.x - a.x) * 0.5f
                shape((0..60).map {
                    val t = it / 60f
                    a * ((1 - t) * (1 - t)) + control * (2 * t * (1 - t)) + b * (t * t)
                })
            }
            Tool.Pattern -> { _, e ->
                val kind = pattern
                val size = patternSize
                paintInBackground { engine.fill(e.x.toInt(), e.y.toInt(), color.toInt()) { x, y -> kind.inked(x, y, size) } }
            }
            Tool.Wand -> { _, e -> select(e, true) }
            Tool.SameColor -> { _, e -> select(e, false) }
            Tool.Line -> { a, b -> shape(listOf(a, b)) }
            Tool.Box -> { a, b -> shape(listOf(a, Offset(b.x, a.y), b, Offset(a.x, b.y), a)) }
            Tool.Circle -> { a, b ->
                val c = (a + b) / 2f
                shape((0..90).map {
                    val t = it * Math.PI / 45
                    c + Offset((kotlin.math.cos(t) * (b.x - a.x) / 2).toFloat(), (kotlin.math.sin(t) * (b.y - a.y) / 2).toFloat())
                })
            }
            Tool.Select -> { a, b -> lift(listOf(a, Offset(b.x, a.y), b, Offset(a.x, b.y))) }
            Tool.Text -> { _, end -> textAt = end }
            Tool.Crop -> { a, b ->
                val area = android.graphics.Rect(minOf(a.x, b.x).toInt(), minOf(a.y, b.y).toInt(), maxOf(a.x, b.x).toInt(), maxOf(a.y, b.y).toInt())
                if (area.intersect(0, 0, engine.width, engine.height) && area.width() >= 16 && area.height() >= 16) cropArea = area
                else message = "Seret area minimal 16 px"
                Unit
            }
            Tool.SelectEllipse -> { a, b ->
                val c = (a + b) / 2f
                lift(List(72) {
                    val t = it * Math.PI.toFloat() / 36
                    c + Offset(kotlin.math.cos(t) * kotlin.math.abs(b.x - a.x) / 2, kotlin.math.sin(t) * kotlin.math.abs(b.y - a.y) / 2)
                })
            }
            Tool.SelectBrush -> { _, _ ->
                val trace = viewport.trace.toList()
                if (trace.isNotEmpty()) {
                    val line = android.graphics.Path()
                    line.moveTo(trace[0].x, trace[0].y)
                    trace.forEach { line.lineTo(it.x + 0.1f, it.y) }
                    val area = android.graphics.Path()
                    android.graphics.Paint().apply {
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = brush.size.coerceAtLeast(8f)
                        strokeCap = android.graphics.Paint.Cap.ROUND
                        strokeJoin = android.graphics.Paint.Join.ROUND
                    }.getFillPath(line, area)
                    message = if (engine.lift(area)) null else "Tidak ada yang terpilih, atau layer terkunci/tersembunyi"
                    frame.intValue++
                }
            }
            Tool.Straighten -> { a, b ->
                if ((b - a).getDistance() > 20f) {
                    val angle = Math.toDegrees(kotlin.math.atan2(b.y - a.y, b.x - a.x).toDouble()).toFloat()
                    // Turn to the nearest horizontal or vertical.
                    engine.straighten(Math.round(angle / 90f) * 90f - angle)
                    frame.intValue++
                }
            }
            Tool.Lasso -> { _, _ -> lift(viewport.trace.toList()) }
            Tool.Eyedropper -> { _, end ->
                engine.pick(end.x.toInt(), end.y.toInt(), viewport.paper.argb)?.let {
                    color = it.toLong() and 0xFFFFFFFFL
                    tool = Tool.Brush
                }
            }
            Tool.Fill -> { _, end -> paintInBackground { engine.fill(end.x.toInt(), end.y.toInt(), color.toInt()) } }
            Tool.Gradient -> { start, end -> paintInBackground { engine.gradient(start.x, start.y, end.x, end.y, color.toInt()) } }
        }
    }

    val revision by derivedStateOf { frame.intValue; engine.revision }

    private fun paintInBackground(work: () -> Map<android.graphics.Point, android.graphics.Bitmap>?) {
        job {
            val old = engine.layers[engine.active].tiles
            val result = withContext(Dispatchers.Default) { work() }
            if (result == null) message = "Gagal: layer terkunci/tersembunyi, atau kanvas di atas 16 MP"
            else if (result !== old) engine.change { it.copy(tiles = result) }
        }
    }

    var textAt by mutableStateOf<Offset?>(null)
    var cropArea by mutableStateOf<android.graphics.Rect?>(null)

    /** The canvas size can change through crop, undo and redo. */
    fun sync() {
        val size = androidx.compose.ui.unit.IntSize(engine.width, engine.height)
        if (viewport.document != size) viewport.newDocument(size.width, size.height)
        frame.intValue++
    }

    /** Smooth Catmull-Rom curve through every tapped point. */
    private fun spline(p: List<Offset>, closed: Boolean): List<Offset> {
        fun at(i: Int) = if (closed) p[Math.floorMod(i, p.size)] else p[i.coerceIn(p.indices)]
        val out = mutableListOf<Offset>()
        for (i in 0 until if (closed) p.size else p.size - 1) {
            val a = at(i - 1)
            val b = at(i)
            val c = at(i + 1)
            val d = at(i + 2)
            for (s in 0..24) {
                val t = s / 24f
                out.add((b * 2f + (c - a) * t + (a * 2f - b * 5f + c * 4f - d) * (t * t) +
                    (b * 3f - a - c * 3f + d) * (t * t * t)) * 0.5f)
            }
        }
        return out
    }

    /** Paints a shape with the current brush, as one undo step. */
    private fun shape(points: List<Offset>) {
        engine.begin(brush.copy(stabilizer = 0f), color.toInt())
        points.forEach { engine.point(it.x, it.y, 1f) }
        engine.end()
    }

    var dialog by mutableStateOf("")

    private fun select(at: Offset, connected: Boolean) {
        job {
            val found = withContext(Dispatchers.Default) { engine.selectColor(at.x.toInt(), at.y.toInt(), connected) }
            engine.floating = found
            message = if (found == null) "Nothing selected: tap inside a canvas of up to 16 MP, on an editable layer" else null
        }
    }

    fun adjust(matrix: android.graphics.ColorMatrix) {
        job {
            val result = withContext(Dispatchers.Default) { engine.filtered(matrix) }
            if (result == null) message = "Layer terkunci atau tersembunyi"
            else engine.change { it.copy(tiles = result) }
        }
    }

    fun curve(lut: IntArray) {
        job {
            val result = withContext(Dispatchers.Default) { engine.curved(lut) }
            if (result == null) message = "Layer terkunci atau tersembunyi"
            else engine.change { it.copy(tiles = result) }
        }
    }

    var pattern by mutableStateOf(com.fatix.fatipain.engine.Pattern.Dots)
    var patternSize by mutableIntStateOf(24)
    var navigator by mutableStateOf(false)

    fun liftAll(distort: Boolean, warp: Boolean = false, anchor: Boolean = false) {
        val w = viewport.document.width.toFloat()
        val h = viewport.document.height.toFloat()
        lift(listOf(Offset.Zero, Offset(w, 0f), Offset(w, h), Offset(0f, h)))
        engine.floating?.let {
            it.distort = distort
            it.warp = warp
            it.anchor = anchor
        }
        frame.intValue++
    }

    private fun lift(points: List<Offset>) {
        val ok = engine.lift(points.map { android.graphics.PointF(it.x, it.y) })
        message = if (ok) null else "Tidak ada yang terpilih, atau layer terkunci/tersembunyi"
    }

    var brush: Brush
        get() = brushes[type] ?: defaultBrush(type)
        set(value) { brushes[value.type] = value }

    init {
        if (file(name).exists()) job { open(name) }
        viewModelScope.launch { while (true) { delay(20_000); save() } }
    }
}

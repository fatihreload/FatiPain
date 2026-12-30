package com.fatix.fatipain.engine

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

const val TILE = 256
const val SIDE = TILE + 2

/** Raster engine with sparse tiles: memory is used only where paint exists. */
class DrawingEngine {
    var width = 2048; private set
    var height = 2048; private set
    var mirrorX = false
    /** Uncommitted look for the layer whose pixels are [Pair.first]. */
    var preview: Pair<Map<Point, Bitmap>, Map<Point, Bitmap>>? = null
    var radial = false
    var floating: Floating? = null
    var mirrorY = false
    var kaleido = false
    var tiled = false
    var layers = listOf(Layer(1, "Layer 1")); private set
    var active = 0; private set
    val stroke = HashMap<Point, Bitmap>()
    var working = HashMap<Point, Bitmap>(); private set
    internal val owned = HashSet<Point>()
    var cloneSource: Point? = null
        set(value) { field = value; cloneOffset = null }
    internal var cloneOffset: Point? = null
    internal var settingSource = false
    internal var lastDabX = Float.NaN
    internal var lastDabY = Float.NaN
    private val past = ArrayDeque<State>()
    private val future = ArrayDeque<State>()
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()
    private var used = 0
    private val maxTiles = (Runtime.getRuntime().maxMemory() / 2 / (SIDE * SIDE * 4)).toInt()
    var full = false; private set
    /** Changes only when the document changes, not on every pointer move. */
    var revision = 0; private set
    var brush: Brush? = null; private set
    private val canvas = Canvas()
    private val dab = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val tips = HashMap<Pair<Texture, Float>, Bitmap>()
    private val rect = RectF()
    private lateinit var tip: Bitmap
    private var x = 0f
    private var y = 0f
    private var pressure = 1f
    private var carry = 0f
    private var pigment = 0
    private var loaded = 0
    private var started = false

    fun reset(w: Int, h: Int) {
        cancel(); past.clear(); future.clear(); cloneSource = null; width = w; height = h
        layers = listOf(Layer(1, "Layer 1")); active = 0; used = 0; full = false
    }

    fun load(w: Int, h: Int, list: List<Layer>, index: Int) {
        reset(w, h); layers = list; active = index.coerceIn(list.indices); trim()
    }

    private class State(val layers: List<Layer>, val active: Int, val width: Int, val height: Int)
    private fun now() = State(layers, active, width, height)

    /** Cuts every layer to the area. Undoable, including the canvas size. */
    fun crop(area: Rect) {
        val next = layers.map { it.copy(tiles = shifted(it.tiles, area)) }
        cancel(); past.addLast(now()); future.clear()
        layers = next; width = area.width(); height = area.height()
        trim()
    }

    fun select(index: Int) { cancel(); revision++; active = index.coerceIn(layers.indices) }

    /** Every document change goes through here. Committed bitmaps are never modified again. */
    fun commit(next: List<Layer>, index: Int = active) {
        cancel()
        past.addLast(now()); future.clear()
        layers = next; active = index.coerceIn(next.indices)
        trim()
    }

    /** Frees old history and cached brush tips when the system is short of memory. */
    fun trimMemory() {
        while (past.size > 5) past.removeFirst()
        future.clear()
        if (brush == null) tips.clear()
        trim()
    }

    private fun trim() {
        revision++
        fun count() = (past + future + listOf(now()))
            .flatMap { s -> s.layers.flatMap { it.tiles.values } }.toHashSet().size
        used = count()
        while (past.isNotEmpty() && (past.size > 30 || used > maxTiles)) { past.removeFirst(); used = count() }
        full = used >= maxTiles
    }

    fun undo() = step(past, future)
    fun redo() = step(future, past)
    private fun step(from: ArrayDeque<State>, to: ArrayDeque<State>) {
        cancel()
        val state = from.removeLastOrNull() ?: return
        to.addLast(now())
        layers = state.layers; active = state.active; width = state.width; height = state.height
        trim()
    }

    fun begin(b: Brush, color: Int) {
        val layer = layers[active]
        val erase = b.type == BrushType.Eraser
        if (floating != null || layer.locked || !layer.shown || (b.type.retouch && layer.alphaLock)) return
        brush = b
        started = false
        if (b.type.retouch) working = HashMap(layer.tiles)
        settingSource = false; lastDabX = Float.NaN; lastDabY = Float.NaN
        tip = tips.getOrPut(b.texture to b.hardness) { makeTip(b.texture, b.hardness) }
        dab.color = color
        pigment = color; loaded = color
        dab.blendMode = if (erase) BlendMode.DST_OUT else null
    }

    fun point(px: Float, py: Float, p: Float, finishing: Boolean = false) {
        val b = brush ?: return
        if (!started) {
            started = true; x = px; y = py; pressure = p; carry = 0f
            stamp(b, px, py, p, 0f)
            return
        }
        val follow = if (finishing) 1f else 1f - b.stabilizer * 0.9f
        val dx = (px - x) * follow
        val dy = (py - y) * follow
        val length = hypot(dx, dy)
        val step = max(0.7f, b.size * b.spacing)
        val angle = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
        var d = step - carry
        while (d <= length) {
            val t = d / length
            stamp(b, x + dx * t, y + dy * t, pressure + (p - pressure) * t, angle)
            d += step
        }
        carry = length - (d - step)
        x += dx; y += dy; pressure = p
    }

    private fun stamp(b: Brush, atX: Float, atY: Float, p: Float, angle: Float) {
        val cx = atX + (Random.nextFloat() - 0.5f) * b.scatter * b.size
        val cy = atY + (Random.nextFloat() - 0.5f) * b.scatter * b.size
        if (b.type.retouch && b.type != BrushType.Eraser) { retouchDab(b, cx, cy); return }
        if (b.wet > 0f && b.type != BrushType.Eraser) pickUp(b, cx, cy)
        stampOne(b, cx, cy, p, angle)
        // Seamless tile: whatever crosses one edge comes back on the opposite one.
        if (tiled) for (i in -1..1) for (j in -1..1)
            if (i != 0 || j != 0) stampOne(b, cx + i * width, cy + j * height, p, angle)
        if (radial) for (k in 1..5) {
            val turn = k * Math.PI / 3
            val dx = cx - width / 2f
            val dy = cy - height / 2f
            stampOne(b, width / 2f + (dx * cos(turn) - dy * sin(turn)).toFloat(),
                height / 2f + (dx * sin(turn) + dy * cos(turn)).toFloat(), p, angle + k * 60)
        }
        if (kaleido) for (k in 0..5) {
            val turn = k * Math.PI / 3
            val dx = width / 2f - cx
            val dy = cy - height / 2f
            stampOne(b, width / 2f + (dx * cos(turn) - dy * sin(turn)).toFloat(),
                height / 2f + (dx * sin(turn) + dy * cos(turn)).toFloat(), p, 180 - angle + k * 60)
        }
        if (mirrorX) stampOne(b, width - cx, cy, p, 180 - angle)
        if (mirrorY) stampOne(b, cx, height - cy, p, -angle)
        if (mirrorX && mirrorY) stampOne(b, width - cx, height - cy, p, 180 + angle)
    }

    /** Carries colour from the layer along the stroke, slowly reloading with the chosen colour. */
    private fun pickUp(b: Brush, cx: Float, cy: Float) {
        val px = cx.toInt()
        val py = cy.toInt()
        loaded = mixPaint(loaded, pigment, 0.04f * (1 - b.wet))
        if (px in 0 until width && py in 0 until height) {
            val under = layers[active].tiles[Point(px / TILE, py / TILE)]?.getPixel(px % TILE + 1, py % TILE + 1) ?: 0
            val cover = (under ushr 24) / 255f
            if (cover > 0f) loaded = mixPaint(loaded, under, b.wet * cover * 0.2f)
        }
        dab.color = loaded
    }

    private fun stampOne(b: Brush, cx: Float, cy: Float, p: Float, angle: Float) {
        val force = p.coerceIn(0.05f, 1f)
        val r = b.size / 2 * if (b.pressureSize) 0.2f + 0.8f * force else 1f
        val erase = b.type == BrushType.Eraser
        var alpha = b.flow * if (b.pressureFlow) force else 1f
        if (erase) alpha *= b.opacity
        dab.alpha = (alpha * 255).roundToInt().coerceIn(1, 255)
        rect.set(-r, -r * b.flat, r, r * b.flat)
        val reach = r * 1.42f + 1
        val left = max(0, floor((cx - reach) / TILE).toInt())
        val right = min((width - 1) / TILE, floor((cx + reach) / TILE).toInt())
        val top = max(0, floor((cy - reach) / TILE).toInt())
        val bottom = min((height - 1) / TILE, floor((cy + reach) / TILE).toInt())
        // Chosen once per dab, so neighbouring tiles match.
        val turn = if (b.flat < 1f) b.nib else if (b.texture == Texture.Grain) Random.nextFloat() * 360 else angle
        for (i in left..right) for (j in top..bottom) {
            val key = Point(i, j)
            val target = if (erase) {
                if (key !in owned) working[key]?.let { working[key] = it.copy(Bitmap.Config.ARGB_8888, true); owned.add(key) }
                working[key]
            } else stroke[key] ?: newTile()?.also { stroke[key] = it }
            if (target == null) continue
            canvas.setBitmap(target)
            canvas.save()
            canvas.translate(cx - i * TILE + 1, cy - j * TILE + 1) // 1 px gutter
            canvas.rotate(turn)
            canvas.drawBitmap(tip, null, rect, dab)
            canvas.restore()
        }
    }

    private fun newTile(): Bitmap? {
        if (used + stroke.size >= maxTiles) { full = true; return null }
        return Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
    }

    fun end() {
        val b = brush ?: return
        val layer = layers[active]
        val map = if (b.type.retouch) working else HashMap(layer.tiles)
        var changed = owned.isNotEmpty()
        val merge = Paint().apply {
            alpha = (b.opacity * 255).roundToInt()
            if (layer.alphaLock) blendMode = BlendMode.SRC_ATOP
        }
        for ((key, source) in stroke) {
            val old = map[key]
            if (old == null && layer.alphaLock) continue
            val out = old?.copy(Bitmap.Config.ARGB_8888, true) ?: Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
            canvas.setBitmap(out)
            canvas.drawBitmap(source, 0f, 0f, merge)
            map[key] = out
            changed = true
        }
        if (changed) commit(layers.toMutableList().also { it[active] = layer.copy(tiles = map) }) else cancel()
    }

    fun cancel() {
        stroke.clear(); owned.clear(); working = HashMap(); brush = null; floating = null
    }

    private fun makeTip(texture: Texture, hardness: Float): Bitmap {
        val n = 128
        val random = Random(7)
        val rows = FloatArray(n / 4) { 0.15f + 0.85f * random.nextFloat() }
        val pixels = IntArray(n * n) { i ->
            val d = hypot(i % n - 63.5f, i / n - 63.5f) / 64f
            var a = ((1f - d) / (1f - hardness)).coerceIn(0f, 1f)
            when (texture) {
                Texture.Grain -> if (random.nextFloat() < 0.45f) a *= random.nextFloat() * 0.3f
                Texture.Bristle -> a *= rows[i / n / 4]
                Texture.Wet -> a *= 0.4f + 0.6f * d * d
                Texture.Smooth -> {}
            }
            (a * 255).toInt() shl 24
        }
        return Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888).extractAlpha()
    }
}

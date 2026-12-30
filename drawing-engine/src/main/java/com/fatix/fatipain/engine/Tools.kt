package com.fatix.fatipain.engine

import android.graphics.*
import kotlin.math.abs

private const val MAX_AREA = 4096L * 4096L

private fun DrawingEngine.editable() = layers[active].let { !it.locked && it.shown }
private fun DrawingEngine.smallEnough() = width.toLong() * height <= MAX_AREA
private fun blank() = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)

private fun DrawingEngine.composite(map: HashMap<Point, Bitmap>, key: Point, source: Bitmap) {
    val lock = layers[active].alphaLock
    val old = map[key]
    if (old == null && lock) return
    val out = old?.copy(Bitmap.Config.ARGB_8888, true) ?: blank()
    Canvas(out).drawBitmap(source, 0f, 0f, Paint().apply { if (lock) blendMode = BlendMode.SRC_ATOP })
    map[key] = out
}

/** Colour of the visible image at one pixel, or null if empty. */
fun DrawingEngine.pick(x: Int, y: Int, paper: Int): Int? {
    if (x !in 0 until width || y !in 0 until height) return null
    val one = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(one)
    canvas.drawColor(paper)
    canvas.translate(-x.toFloat(), -y.toFloat())
    render(canvas, false, true)
    val c = one.getPixel(0, 0)
    return if (Color.alpha(c) == 0) null else c or 0xFF000000.toInt()
}

fun DrawingEngine.gradient(x0: Float, y0: Float, x1: Float, y1: Float, color: Int): Map<Point, Bitmap>? {
    if (!editable() || !smallEnough()) return null
    if (x0 == x1 && y0 == y1) return layers[active].tiles
    val paint = Paint().apply {
        isDither = true
        shader = LinearGradient(x0, y0, x1, y1, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
    }
    val map = HashMap(layers[active].tiles)
    for (i in 0..(width - 1) / TILE) for (j in 0..(height - 1) / TILE) {
        val tile = blank()
        Canvas(tile).apply { translate(1f - i * TILE, 1f - j * TILE); drawPaint(paint) }
        composite(map, Point(i, j), tile)
    }
    return map
}

/** Pixels of the active layer matching the tapped colour, and the flooded or global mask. */
private fun DrawingEngine.region(x: Int, y: Int, tolerance: Int, connected: Boolean): Pair<IntArray, BooleanArray> {
    val w = width
    val h = height
    val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(image)
    layers[active].tiles.forEach { (k, t) ->
        canvas.drawBitmap(t, Rect(1, 1, TILE + 1, TILE + 1), Rect(k.x * TILE, k.y * TILE, (k.x + 1) * TILE, (k.y + 1) * TILE), null)
    }
    val pixels = IntArray(w * h)
    image.getPixels(pixels, 0, w, 0, 0, w, h)
    val seed = pixels[y * w + x]
    val mask = BooleanArray(w * h)
    fun match(p: Int): Boolean {
        if (mask[p]) return false
        val c = pixels[p]
        return (0..24 step 8).all { abs((c ushr it and 255) - (seed ushr it and 255)) <= tolerance }
    }
    if (!connected) {
        for (p in pixels.indices) if (match(p)) mask[p] = true
        return pixels to mask
    }
    val queue = ArrayDeque<Int>()
    queue.add(y * w + x)
    while (queue.isNotEmpty()) {
        val p = queue.removeLast()
        if (!match(p)) continue
        val row = p - p % w
        var left = p
        while (left > row && match(left - 1)) left--
        var i = left
        while (i < row + w && match(i)) {
            mask[i] = true
            if (i >= w && match(i - w)) queue.add(i - w)
            if (i < w * (h - 1) && match(i + w)) queue.add(i + w)
            i++
        }
    }
    return pixels to mask
}

/** Flood fill bounded by the active layer's own pixels. */
fun DrawingEngine.fill(x: Int, y: Int, color: Int, tolerance: Int = 40,
    inked: (Int, Int) -> Boolean = { _, _ -> true }
): Map<Point, Bitmap>? {
    if (!editable() || !smallEnough()) return null
    val w = width
    val h = height
    if (x !in 0 until w || y !in 0 until h) return layers[active].tiles
    val mask = region(x, y, tolerance, true).second
    // Grow by 1 px to cover anti-aliased edges.
    fun on(px: Int, py: Int) = px in 0 until w && py in 0 until h && mask[py * w + px]
    val map = HashMap(layers[active].tiles)
    val buffer = IntArray(SIDE * SIDE)
    for (i in 0..(w - 1) / TILE) for (j in 0..(h - 1) / TILE) {
        var any = false
        for (n in buffer.indices) {
            val px = i * TILE + n % SIDE - 1
            val py = j * TILE + n / SIDE - 1
            val hit = on(px, py) || on(px - 1, py) || on(px + 1, py) || on(px, py - 1) || on(px, py + 1)
            buffer[n] = if (hit && inked(px, py)) color else 0
            any = any || hit
        }
        if (any) composite(map, Point(i, j), Bitmap.createBitmap(buffer, SIDE, SIDE, Bitmap.Config.ARGB_8888))
    }
    return map
}

/** Lifts the matching pixels as a floating selection. */
fun DrawingEngine.selectColor(x: Int, y: Int, connected: Boolean, tolerance: Int = 40): Floating? {
    if (!editable() || !smallEnough() || layers[active].alphaLock) return null
    val w = width
    val h = height
    if (x !in 0 until w || y !in 0 until h) return null
    val (pixels, mask) = region(x, y, tolerance, connected)
    var left = w
    var top = h
    var right = -1
    var bottom = -1
    for (p in mask.indices) if (mask[p]) {
        left = minOf(left, p % w); right = maxOf(right, p % w)
        top = minOf(top, p / w); bottom = maxOf(bottom, p / w)
    }
    if (right < 0) return null
    val bw = right - left + 1
    val bh = bottom - top + 1
    val cut = IntArray(bw * bh) { val p = (top + it / bw) * w + left + it % bw; if (mask[p]) pixels[p] else 0 }
    val hole = HashMap(layers[active].tiles)
    val buffer = IntArray(SIDE * SIDE)
    for ((key, tile) in layers[active].tiles) {
        tile.getPixels(buffer, 0, SIDE, 0, 0, SIDE, SIDE)
        for (n in buffer.indices) {
            val px = key.x * TILE + n % SIDE - 1
            val py = key.y * TILE + n / SIDE - 1
            if (px in 0 until w && py in 0 until h && mask[py * w + px]) buffer[n] = 0
        }
        hole[key] = Bitmap.createBitmap(buffer, SIDE, SIDE, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true)
    }
    return Floating(Bitmap.createBitmap(cut, bw, bh, Bitmap.Config.ARGB_8888), hole, left + bw / 2f, top + bh / 2f)
}

/** The active layer's tiles run through a colour matrix. Alpha is unchanged. */
fun DrawingEngine.filtered(matrix: ColorMatrix): Map<Point, Bitmap>? {
    if (!editable()) return null
    val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
    return layers[active].tiles.mapValues { (_, t) ->
        Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888).also { Canvas(it).drawBitmap(t, 0f, 0f, paint) }
    }
}

/** The active layer with each colour channel passed through a curve. */
fun DrawingEngine.curved(lut: IntArray): Map<Point, Bitmap>? {
    if (!editable()) return null
    val pixels = IntArray(SIDE * SIDE)
    return layers[active].tiles.mapValues { (_, t) ->
        t.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        for (i in pixels.indices) {
            val c = pixels[i]
            pixels[i] = (c and 0xFF000000.toInt()) or (lut[c ushr 16 and 255] shl 16) or (lut[c ushr 8 and 255] shl 8) or lut[c and 255]
        }
        Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888).also { it.setPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE) }
    }
}

fun DrawingEngine.flip(horizontal: Boolean) {
    if (!editable()) return
    val map = HashMap<Point, Bitmap>()
    layers[active].tiles.forEach { (k, t) ->
        val x = k.x * TILE
        val y = k.y * TILE
        val left = if (horizontal) width - x - TILE else x
        val top = if (horizontal) y else height - y - TILE
        for (i in Math.floorDiv(left - 1, TILE)..Math.floorDiv(left + TILE, TILE))
            for (j in Math.floorDiv(top - 1, TILE)..Math.floorDiv(top + TILE, TILE)) {
                if (i !in 0..(width - 1) / TILE || j !in 0..(height - 1) / TILE) continue
                val canvas = Canvas(map.getOrPut(Point(i, j)) { blank() })
                canvas.translate(1f - i * TILE, 1f - j * TILE)
                if (horizontal) canvas.scale(-1f, 1f, width / 2f, 0f) else canvas.scale(1f, -1f, 0f, height / 2f)
                canvas.drawBitmap(t, Rect(1, 1, TILE + 1, TILE + 1), Rect(x, y, x + TILE, y + TILE), null)
            }
    }
    change { it.copy(tiles = map) }
}

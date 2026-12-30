package com.fatix.fatipain.engine

import android.graphics.*
import kotlin.math.*

/** Pixels lifted from the active layer, not yet committed. */
class Floating(val image: Bitmap, val hole: Map<Point, Bitmap>, private val cx: Float, private val cy: Float) {
    var dx = 0f
    var dy = 0f
    var scale = 1f
    var angle = 0f
    var flipped = false
    var keep = false
    /** Non-null: applying creates a new layer with this name. */
    var label: String? = null

    var distort = false
    /** Corner drags curve the edges. */
    var warp = false
    /** Corner drags resize about the centre. */
    var anchor = false
    val handles get() = distort || warp || anchor

    fun center() = PointF(cx + dx, cy + dy)

    fun draw(canvas: Canvas, paint: Paint) {
        if (warp) canvas.drawBitmapMesh(image, MESH, MESH, mesh(), 0, null, 0, paint)
        else canvas.drawBitmap(image, matrix(), paint)
    }

    /** Bicubic patch: only the four corner control points move, so the edges bend. */
    fun mesh(): FloatArray {
        val out = FloatArray((MESH + 1) * (MESH + 1) * 2)
        var i = 0
        for (row in 0..MESH) for (col in 0..MESH) {
            out[i++] = image.width * col / MESH.toFloat()
            out[i++] = image.height * row / MESH.toFloat()
        }
        affine().mapPoints(out)
        i = 0
        for (row in 0..MESH) for (col in 0..MESH) {
            val u = col / MESH.toFloat()
            val v = row / MESH.toFloat()
            val l = (1 - u) * (1 - u) * (1 - u)
            val r = u * u * u
            val t = (1 - v) * (1 - v) * (1 - v)
            val b = v * v * v
            out[i++] += pull[0] * l * t + pull[2] * r * t + pull[4] * r * b + pull[6] * l * b
            out[i++] += pull[1] * l * t + pull[3] * r * t + pull[5] * r * b + pull[7] * l * b
        }
        return out
    }
    /** Extra x, y movement of each corner, clockwise from top left. */
    val pull = FloatArray(8)

    private fun source() = image.run { floatArrayOf(0f, 0f, width.toFloat(), 0f, width.toFloat(), height.toFloat(), 0f, height.toFloat()) }

    private val MESH get() = 24

    private fun affine() = Matrix().also {
        it.postTranslate(-image.width / 2f, -image.height / 2f)
        it.postScale(if (flipped) -scale else scale, scale)
        it.postRotate(angle)
        it.postTranslate(cx + dx, cy + dy)
    }

    fun corners(): FloatArray {
        val points = source()
        affine().mapPoints(points)
        for (i in 0..7) points[i] += pull[i]
        return points
    }

    fun matrix(): Matrix {
        if (pull.all { it == 0f }) return affine()
        val warped = Matrix()
        return if (warped.setPolyToPoly(source(), 0, corners(), 0, 4)) warped else affine()
    }
}

fun DrawingEngine.lift(points: List<PointF>): Boolean {
    if (points.size < 3) return false
    val path = Path()
    points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
    path.close()
    return lift(path)
}

fun DrawingEngine.lift(path: Path): Boolean {
    val layer = layers[active]
    if (layer.locked || !layer.shown || layer.alphaLock) return false
    val bounds = RectF().also { path.computeBounds(it, true) }
    val area = Rect().also { bounds.roundOut(it) }
    if (!area.intersect(0, 0, width, height) || area.width() < 2 || area.height() < 2) return false
    if (area.width().toLong() * area.height() > 4096L * 4096L) return false
    val image = Bitmap.createBitmap(area.width(), area.height(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(image)
    canvas.translate(-area.left.toFloat(), -area.top.toFloat())
    canvas.clipPath(path)
    val hole = HashMap(layer.tiles)
    val erase = Paint().apply { blendMode = BlendMode.CLEAR }
    for ((key, tile) in layer.tiles) {
        val x = key.x * TILE
        val y = key.y * TILE
        // Includes the 1 px gutter.
        if (!Rect.intersects(area, Rect(x - 1, y - 1, x + TILE + 1, y + TILE + 1))) continue
        canvas.drawBitmap(tile, Rect(1, 1, TILE + 1, TILE + 1), Rect(x, y, x + TILE, y + TILE), null)
        val copy = tile.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(copy).apply { translate(1f - x, 1f - y); drawPath(path, erase) }
        hole[key] = copy
    }
    floating = Floating(image, hole, area.exactCenterX(), area.exactCenterY())
    return true
}

fun DrawingEngine.applyFloating() {
    val f = floating ?: return
    if (f.label != null && layers.size >= 50) return
    val map = HashMap(if (f.label != null) emptyMap<Point, Bitmap>() else if (f.keep) layers[active].tiles else f.hole)
    val matrix = f.matrix()
    val bounds = RectF(0f, 0f, f.image.width.toFloat(), f.image.height.toFloat())
    matrix.mapRect(bounds)
    if (f.warp) {
        val m = f.mesh()
        bounds.set(m[0], m[1], m[0], m[1])
        for (i in m.indices step 2) bounds.union(m[i], m[i + 1])
    }
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    val columns = max(0, floor((bounds.left - 1) / TILE).toInt())..min((width - 1) / TILE, floor((bounds.right + 1) / TILE).toInt())
    val rows = max(0, floor((bounds.top - 1) / TILE).toInt())..min((height - 1) / TILE, floor((bounds.bottom + 1) / TILE).toInt())
    for (i in columns) for (j in rows) {
        val key = Point(i, j)
        val tile = map[key]?.copy(Bitmap.Config.ARGB_8888, true) ?: Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        Canvas(tile).apply { translate(1f - i * TILE, 1f - j * TILE); f.draw(this, paint) }
        map[key] = tile
    }
    val label = f.label ?: return change { it.copy(tiles = map) }
    val layer = Layer(layers.maxOf { it.id } + 1, label, map, group = layers[active].group)
    commit(layers.toMutableList().apply { add(active + 1, layer) }, active + 1)
}

fun DrawingEngine.deleteFloating() {
    val f = floating ?: return
    change { it.copy(tiles = f.hole) }
}

/** Rotates every layer about the centre, enlarged just enough to leave no empty corners. */
fun DrawingEngine.straighten(degrees: Float) {
    if (layers.any { it.locked }) return
    val r = Math.toRadians(abs(degrees).toDouble())
    val zoom = (cos(r) + sin(r) * max(width.toDouble() / height, height.toDouble() / width)).toFloat()
    val matrix = Matrix().apply {
        postRotate(degrees, width / 2f, height / 2f)
        postScale(zoom, zoom, width / 2f, height / 2f)
    }
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    commit(layers.map { layer ->
        val map = HashMap<Point, Bitmap>()
        layer.tiles.forEach { (k, t) ->
            val x = k.x * TILE
            val y = k.y * TILE
            val box = RectF(x.toFloat(), y.toFloat(), x + TILE.toFloat(), y + TILE.toFloat())
            matrix.mapRect(box)
            for (i in max(0, floor((box.left - 1) / TILE).toInt())..min((width - 1) / TILE, floor((box.right + 1) / TILE).toInt()))
                for (j in max(0, floor((box.top - 1) / TILE).toInt())..min((height - 1) / TILE, floor((box.bottom + 1) / TILE).toInt())) {
                    val tile = map.getOrPut(Point(i, j)) { Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888) }
                    Canvas(tile).apply {
                        translate(1f - i * TILE, 1f - j * TILE)
                        concat(matrix)
                        drawBitmap(t, Rect(1, 1, TILE + 1, TILE + 1), Rect(x, y, x + TILE, y + TILE), paint)
                    }
                }
        }
        layer.copy(tiles = map)
    })
}

/** Redraws the active layer as [count] copies turned around (cx, cy), spread over [fan] of a full turn. */
fun DrawingEngine.radialCopy(cx: Float, cy: Float, count: Int, fan: Float, mirror: Boolean) {
    val layer = layers[active]
    if (layer.locked || !layer.shown || layer.alphaLock || layer.tiles.isEmpty()) return
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    val map = HashMap<Point, Bitmap>()
    for (n in 0 until count) {
        val matrix = Matrix().apply {
            if (mirror && n % 2 == 1) postScale(-1f, 1f, cx, cy)
            postRotate(n * 360f * fan / count, cx, cy)
        }
        layer.tiles.forEach { (k, t) ->
            val x = k.x * TILE
            val y = k.y * TILE
            val box = RectF(x.toFloat(), y.toFloat(), x + TILE.toFloat(), y + TILE.toFloat())
            matrix.mapRect(box)
            for (i in max(0, floor((box.left - 1) / TILE).toInt())..min((width - 1) / TILE, floor((box.right + 1) / TILE).toInt()))
                for (j in max(0, floor((box.top - 1) / TILE).toInt())..min((height - 1) / TILE, floor((box.bottom + 1) / TILE).toInt())) {
                    val tile = map.getOrPut(Point(i, j)) { Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888) }
                    Canvas(tile).apply {
                        translate(1f - i * TILE, 1f - j * TILE)
                        concat(matrix)
                        drawBitmap(t, Rect(1, 1, TILE + 1, TILE + 1), Rect(x, y, x + TILE, y + TILE), paint)
                    }
                }
        }
    }
    change { it.copy(tiles = map) }
}

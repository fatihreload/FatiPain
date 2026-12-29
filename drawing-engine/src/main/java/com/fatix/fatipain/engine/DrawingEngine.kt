package com.fatix.fatipain.engine

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

const val TILE = 256

/** Raster engine with sparse tiles: memory is used only where paint exists. */
class DrawingEngine {
    private var width = 2048
    private var height = 2048
    val tiles = HashMap<Point, Bitmap>()
    val stroke = HashMap<Point, Bitmap>()
    private val backup = HashMap<Point, Bitmap>()
    private val maxTiles = (Runtime.getRuntime().maxMemory() / 2 / (TILE * TILE * 4)).toInt()
    var full = false; private set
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
    private var started = false

    fun reset(w: Int, h: Int) {
        cancel(); tiles.clear(); width = w; height = h; full = false
    }

    fun begin(b: Brush, color: Int) {
        brush = b
        started = false
        tip = tips.getOrPut(b.texture to b.hardness) { makeTip(b.texture, b.hardness) }
        dab.color = color
        dab.xfermode = if (b.type == BrushType.Eraser) PorterDuffXfermode(PorterDuff.Mode.DST_OUT) else null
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

    private fun stamp(b: Brush, cx: Float, cy: Float, p: Float, angle: Float) {
        val force = p.coerceIn(0.05f, 1f)
        val r = b.size / 2 * if (b.pressureSize) 0.2f + 0.8f * force else 1f
        val erase = b.type == BrushType.Eraser
        var alpha = b.flow * if (b.pressureFlow) force else 1f
        if (erase) alpha *= b.opacity
        dab.alpha = (alpha * 255).roundToInt().coerceIn(1, 255)
        rect.set(-r, -r, r, r)
        val reach = r * 1.42f
        val left = max(0, floor((cx - reach) / TILE).toInt())
        val right = min((width - 1) / TILE, floor((cx + reach) / TILE).toInt())
        val top = max(0, floor((cy - reach) / TILE).toInt())
        val bottom = min((height - 1) / TILE, floor((cy + reach) / TILE).toInt())
        for (i in left..right) for (j in top..bottom) {
            val key = Point(i, j)
            val target = if (erase) {
                tiles[key]?.also { if (key !in backup) backup[key] = it.copy(Bitmap.Config.ARGB_8888, true) }
            } else stroke[key] ?: newTile()?.also { stroke[key] = it }
            if (target == null) continue
            canvas.setBitmap(target)
            canvas.save()
            canvas.translate(cx - i * TILE, cy - j * TILE)
            canvas.rotate(if (b.texture == Texture.Grain) Random.nextFloat() * 360 else angle)
            canvas.drawBitmap(tip, null, rect, dab)
            canvas.restore()
        }
    }

    private fun newTile(): Bitmap? {
        if (tiles.size + stroke.size >= maxTiles) { full = true; return null }
        return Bitmap.createBitmap(TILE, TILE, Bitmap.Config.ARGB_8888)
    }

    fun end() {
        val b = brush ?: return
        val merge = Paint().apply { alpha = (b.opacity * 255).roundToInt() }
        for ((key, source) in stroke) {
            val target = tiles.getOrPut(key) { Bitmap.createBitmap(TILE, TILE, Bitmap.Config.ARGB_8888) }
            canvas.setBitmap(target)
            canvas.drawBitmap(source, 0f, 0f, merge)
        }
        stroke.clear(); backup.clear(); brush = null
    }

    fun cancel() {
        tiles.putAll(backup)
        stroke.clear(); backup.clear(); brush = null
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

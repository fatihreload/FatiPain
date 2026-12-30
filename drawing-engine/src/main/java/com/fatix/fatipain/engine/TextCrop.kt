package com.fatix.fatipain.engine

import android.graphics.*
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.ceil

/** Renders text as a floating object that can be moved, scaled and rotated before applying. */
fun DrawingEngine.placeText(
    text: String, x: Float, y: Float, color: Int, size: Float, family: String, bold: Boolean, italic: Boolean
): Boolean {
    if (!layers[active].visible || layers.size >= 50) return false
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).also {
        it.color = color
        it.textSize = size
        it.typeface = Typeface.create(family, (if (bold) Typeface.BOLD else 0) or (if (italic) Typeface.ITALIC else 0))
    }
    val width = ceil(text.split('\n').maxOf { paint.measureText(it) }).toInt() + 1
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width).build()
    val pad = ceil(size / 4).toInt() // room for italic overhang
    if (width + 2 * pad > 4096 || layout.height + 2 * pad > 4096) return false
    val image = Bitmap.createBitmap(width + 2 * pad, layout.height + 2 * pad, Bitmap.Config.ARGB_8888)
    Canvas(image).apply { translate(pad.toFloat(), pad.toFloat()); layout.draw(this) }
    cancel()
    floating = Floating(image, layers[active].tiles, x, y).also { it.keep = true; it.label = text.lineSequence().first().take(20) }
    return true
}

internal fun shifted(tiles: Map<Point, Bitmap>, area: Rect): Map<Point, Bitmap> = buildMap {
    for (i in 0..(area.width() - 1) / TILE) for (j in 0..(area.height() - 1) / TILE) {
        // Old-document region covered by the new tile, including its gutter.
        val left = area.left + i * TILE - 1
        val top = area.top + j * TILE - 1
        val region = Rect(left, top, left + SIDE, top + SIDE)
        var tile: Bitmap? = null
        for ((k, old) in tiles) {
            val at = Rect(k.x * TILE, k.y * TILE, (k.x + 1) * TILE, (k.y + 1) * TILE)
            if (!Rect.intersects(region, at)) continue
            val target = tile ?: Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888).also { tile = it }
            at.offset(-left, -top)
            Canvas(target).drawBitmap(old, Rect(1, 1, TILE + 1, TILE + 1), at, null)
        }
        tile?.let { put(Point(i, j), it) }
    }
}

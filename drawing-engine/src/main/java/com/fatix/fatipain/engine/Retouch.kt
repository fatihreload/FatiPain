package com.fatix.fatipain.engine

import android.graphics.*
import kotlin.math.*

private fun read(tiles: Map<Point, Bitmap>, left: Int, top: Int, side: Int): IntArray {
    val out = IntArray(side * side)
    val area = Rect(left, top, left + side, top + side)
    for ((key, tile) in tiles) {
        val x = key.x * TILE
        val y = key.y * TILE
        val part = Rect(x, y, x + TILE, y + TILE)
        if (!part.intersect(area)) continue
        tile.getPixels(out, (part.top - top) * side + part.left - left, side, part.left - x + 1, part.top - y + 1, part.width(), part.height())
    }
    for (i in out.indices) out[i] = premultiply(out[i])
    return out
}

/** Writes a square back, including tile gutters, copying each tile before its first change. */
private fun DrawingEngine.write(pixels: IntArray, left: Int, top: Int, side: Int) {
    val plain = IntArray(pixels.size) { unpremultiply(pixels[it]) }
    val area = Rect(left, top, left + side, top + side)
    if (!area.intersect(0, 0, width, height)) return
    for (i in Math.floorDiv(area.left - 1, TILE)..Math.floorDiv(area.right, TILE))
        for (j in Math.floorDiv(area.top - 1, TILE)..Math.floorDiv(area.bottom, TILE)) {
            if (i !in 0..(width - 1) / TILE || j !in 0..(height - 1) / TILE) continue
            val part = Rect(i * TILE - 1, j * TILE - 1, (i + 1) * TILE + 1, (j + 1) * TILE + 1)
            if (!part.intersect(area)) continue
            val key = Point(i, j)
            val offset = (part.top - top) * side + part.left - left
            if (key !in owned) {
                val old = working[key]
                val blank = (0 until part.height()).all { y -> (0 until part.width()).all { plain[offset + y * side + it] == 0 } }
                if (old == null && blank) continue
                working[key] = old?.copy(Bitmap.Config.ARGB_8888, true) ?: Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
                owned.add(key)
            }
            working[key]!!.setPixels(plain, offset, side, part.left - i * TILE + 1, part.top - j * TILE + 1, part.width(), part.height())
        }
}

/** One blur, clone or liquify dab. Opacity is the strength. */
internal fun DrawingEngine.retouchDab(b: Brush, cx: Float, cy: Float) {
    if (b.type == BrushType.Clone) {
        if (cloneSource == null) { cloneSource = Point(cx.toInt(), cy.toInt()); settingSource = true }
        if (settingSource) return
        if (cloneOffset == null) cloneOffset = cloneSource!!.let { Point(cx.toInt() - it.x, cy.toInt() - it.y) }
    }
    val dx = if (lastDabX.isNaN()) 0f else cx - lastDabX
    val dy = if (lastDabY.isNaN()) 0f else cy - lastDabY
    lastDabX = cx; lastDabY = cy
    val r = (b.size / 2).toInt().coerceIn(2, 100)
    val side = r * 2 + 1
    val left = cx.toInt() - r
    val top = cy.toInt() - r
    val current = read(working, left, top, side)
    val margin = r / 2 + 1
    val target: IntArray? = when (b.type) {
        BrushType.Blur -> boxBlur(current, side, side, max(1, r / 8))
        BrushType.Clone -> cloneOffset!!.let { read(layers[active].tiles, left - it.x, top - it.y, side) }
        else -> null
    }
    val wide = if (target == null) read(working, left - margin, top - margin, side + 2 * margin) else null
    val out = current.copyOf()
    for (i in out.indices) {
        val x = i % side
        val y = i / side
        val d = hypot((x - r).toFloat(), (y - r).toFloat()) / r
        val w = ((1 - d) / (1 - b.hardness)).coerceIn(0f, 1f) * b.opacity
        if (w <= 0f) continue
        out[i] = when (b.type) {
            BrushType.Blur -> mixPixel(current[i], target!![i], w)
            BrushType.Clone -> mixPixel(current[i], over(target!![i], current[i]), w)
            // Push: fetch each pixel from behind the direction of travel.
            else -> bilinear(wide!!, side + 2 * margin, side + 2 * margin,
                margin + x - dx.coerceIn(-r / 2f, r / 2f) * w, margin + y - dy.coerceIn(-r / 2f, r / 2f) * w)
        }
    }
    write(out, left, top, side)
}

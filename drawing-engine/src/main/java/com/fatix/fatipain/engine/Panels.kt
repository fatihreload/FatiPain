package com.fatix.fatipain.engine

import android.graphics.*

/** Adds a new layer holding panel borders. */
fun DrawingEngine.addPanels(rows: Int, columns: Int, border: Int, color: Int): Boolean {
    val unit = minOf(width, height) / 25
    val frames = panelFrames(width, height, rows, columns, unit, unit / 2)
    if (frames.isEmpty() || layers.size >= 50 || width.toLong() * height > 4096L * 4096L) return false
    val paint = Paint().apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = border.toFloat() }
    val half = border / 2 + 1
    val map = HashMap<Point, Bitmap>()
    for (i in 0..(width - 1) / TILE) for (j in 0..(height - 1) / TILE) {
        val tile = Rect(i * TILE - 1, j * TILE - 1, (i + 1) * TILE + 1, (j + 1) * TILE + 1)
        // Only tiles that a border line crosses need memory.
        val touched = frames.any { f ->
            Rect.intersects(tile, Rect(f[0] - half, f[1] - half, f[2] + half, f[3] + half)) &&
                !Rect(f[0] + half, f[1] + half, f[2] - half, f[3] - half).contains(tile)
        }
        if (!touched) continue
        val bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            translate(1f - i * TILE, 1f - j * TILE)
            frames.forEach { drawRect(it[0].toFloat(), it[1].toFloat(), it[2].toFloat(), it[3].toFloat(), paint) }
        }
        map[Point(i, j)] = bitmap
    }
    val id = layers.maxOf { it.id } + 1
    commit(layers.toMutableList().apply { add(active + 1, Layer(id, "Panel $id", map, group = layers[active].group)) }, active + 1)
    return true
}

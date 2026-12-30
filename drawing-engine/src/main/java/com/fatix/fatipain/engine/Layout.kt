package com.fatix.fatipain.engine

enum class Pattern(val label: String) { Dots("Titik"), Stripes("Garis"), Checker("Kotak") }

/** Whether the pattern paints this pixel. [size] is the repeat distance. */
fun Pattern.inked(x: Int, y: Int, size: Int): Boolean {
    val u = x % size
    val v = y % size
    return when (this) {
        Pattern.Dots -> (u - size / 2) * (u - size / 2) + (v - size / 2) * (v - size / 2) <= size * size / 9
        Pattern.Stripes -> (x + y) % size < size / 2
        Pattern.Checker -> (x / size + y / size) % 2 == 0
    }
}

/** Comic panel frames as [left, top, right, bottom]. */
fun panelFrames(width: Int, height: Int, rows: Int, columns: Int, margin: Int, gap: Int): List<IntArray> {
    val w = (width - 2 * margin - (columns - 1) * gap) / columns
    val h = (height - 2 * margin - (rows - 1) * gap) / rows
    if (w < 8 || h < 8) return emptyList()
    return (0 until rows).flatMap { r ->
        (0 until columns).map { c ->
            val x = margin + c * (w + gap)
            val y = margin + r * (h + gap)
            intArrayOf(x, y, x + w, y + h)
        }
    }
}

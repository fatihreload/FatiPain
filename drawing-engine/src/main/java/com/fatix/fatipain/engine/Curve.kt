package com.fatix.fatipain.engine

import kotlin.math.roundToInt

/** Lookup table through black, shadows, mids, highlights and white (straight segments). */
fun curveLut(shadows: Float, mids: Float, highlights: Float): IntArray {
    val y = floatArrayOf(0f, shadows, mids, highlights, 255f)
    return IntArray(256) {
        val t = it * 4 / 255f
        val i = t.toInt().coerceAtMost(3)
        (y[i] + (y[i + 1] - y[i]) * (t - i)).roundToInt().coerceIn(0, 255)
    }
}

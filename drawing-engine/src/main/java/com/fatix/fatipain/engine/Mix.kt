package com.fatix.fatipain.engine

import kotlin.math.*

/** Pigment-like mix: a weighted geometric mean, so yellow and blue give green. */
fun mixPaint(a: Int, b: Int, t: Float): Int {
    var out = 0xFF shl 24
    for (shift in intArrayOf(16, 8, 0)) {
        val x = ((a ushr shift) and 255) + 1f
        val y = ((b ushr shift) and 255) + 1f
        out = out or ((x.pow(1 - t) * y.pow(t) - 1).roundToInt().coerceIn(0, 255) shl shift)
    }
    return out
}

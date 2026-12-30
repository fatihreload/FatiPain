package com.fatix.fatipain.engine

import kotlin.math.*

// Plain pixel maths on premultiplied ARGB.
private fun pack(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
private fun Int.ch(shift: Int) = (this ushr shift) and 255

fun premultiply(c: Int): Int { val a = c ushr 24; return pack(a, c.ch(16) * a / 255, c.ch(8) * a / 255, c.ch(0) * a / 255) }

fun unpremultiply(c: Int): Int {
    val a = c ushr 24
    if (a == 0) return 0
    fun up(s: Int) = min(255, (c.ch(s) * 255 + a / 2) / a)
    return pack(a, up(16), up(8), up(0))
}

fun mixPixel(a: Int, b: Int, t: Float): Int {
    fun m(s: Int) = (a.ch(s) + (b.ch(s) - a.ch(s)) * t).roundToInt()
    return pack(m(24), m(16), m(8), m(0))
}

/** [top] drawn over [bottom]. */
fun over(top: Int, bottom: Int): Int {
    val keep = 255 - (top ushr 24)
    fun m(s: Int) = min(255, top.ch(s) + bottom.ch(s) * keep / 255)
    return pack(m(24), m(16), m(8), m(0))
}

/** Separable box blur with clamped edges. */
fun boxBlur(source: IntArray, w: Int, h: Int, radius: Int): IntArray {
    fun pass(input: IntArray, horizontal: Boolean) = IntArray(input.size) { i ->
        val x = i % w
        val y = i / w
        var a = 0; var r = 0; var g = 0; var b = 0
        for (k in -radius..radius) {
            val c = if (horizontal) input[y * w + (x + k).coerceIn(0, w - 1)] else input[(y + k).coerceIn(0, h - 1) * w + x]
            a += c.ch(24); r += c.ch(16); g += c.ch(8); b += c.ch(0)
        }
        val n = radius * 2 + 1
        pack(a / n, r / n, g / n, b / n)
    }
    return pass(pass(source, true), false)
}

fun bilinear(source: IntArray, w: Int, h: Int, x: Float, y: Float): Int {
    val cx = x.coerceIn(0f, w - 1f)
    val cy = y.coerceIn(0f, h - 1f)
    val x0 = cx.toInt()
    val y0 = cy.toInt()
    val x1 = min(x0 + 1, w - 1)
    val y1 = min(y0 + 1, h - 1)
    return mixPixel(
        mixPixel(source[y0 * w + x0], source[y0 * w + x1], cx - x0),
        mixPixel(source[y1 * w + x0], source[y1 * w + x1], cx - x0), cy - y0
    )
}

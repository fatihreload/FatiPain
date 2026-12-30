package com.fatix.fatipain

import android.graphics.*
import com.fatix.fatipain.engine.*
import java.io.OutputStream

private val Blend.key get() = when (this) {
    Blend.Normal -> "norm"; Blend.Multiply -> "mul "; Blend.Screen -> "scrn"; Blend.Overlay -> "over"
    Blend.Darken -> "dark"; Blend.Lighten -> "lite"; Blend.SoftLight -> "sLit"; Blend.Difference -> "diff"; Blend.Add -> "lddg"
}

private fun psdLayer(l: Layer, width: Int, height: Int, clip: Boolean): PsdLayer {
    val box = Rect()
    l.tiles.keys.forEach { box.union(it.x * TILE, it.y * TILE, (it.x + 1) * TILE, (it.y + 1) * TILE) }
    if (!box.intersect(0, 0, width, height)) box.setEmpty()
    // Built lazily and dropped with the next layer, so only one full image is held.
    var cache: Bitmap? = null
    var reads = 0
    return PsdLayer(l.name, box.left, box.top, box.width(), box.height(), l.opacity, l.visible, clip, l.blend.key) { y, out ->
        val image = cache ?: Bitmap.createBitmap(box.width(), box.height(), Bitmap.Config.ARGB_8888).also { b ->
            val canvas = Canvas(b)
            l.tiles.forEach { (k, t) ->
                val x = k.x * TILE - box.left
                val top = k.y * TILE - box.top
                canvas.drawBitmap(t, Rect(1, 1, TILE + 1, TILE + 1), Rect(x, top, x + TILE, top + TILE), null)
            }
            cache = b
        }
        image.getPixels(out, 0, out.size, 0, y, out.size, 1)
        if (++reads == 4 * box.height()) cache = null
    }
}

fun writeLayeredPsd(out: OutputStream, width: Int, height: Int, layers: List<Layer>, merged: Bitmap) {
    val records = ArrayList<PsdLayer>()
    layers.forEachIndexed { i, l ->
        val group = l.group
        val first = i == 0 || layers[i - 1].group?.id != group?.id
        if (group != null && first) records.add(PsdLayer("</Layer group>", section = 3))
        records.add(psdLayer(l, width, height, l.clip && i > 0 && !(group != null && first)))
        if (group != null && layers.getOrNull(i + 1)?.group?.id != group.id) {
            val pass = group.opacity == 1f && group.blend == Blend.Normal
            records.add(PsdLayer(group.name, opacity = group.opacity, visible = group.visible,
                blend = if (pass) "pass" else group.blend.key, section = 1))
        }
    }
    writePsd(out, width, height, records) { y, row -> merged.getPixels(row, 0, width, 0, y, width, 1) }
}

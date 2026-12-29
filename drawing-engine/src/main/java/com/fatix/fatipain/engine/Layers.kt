package com.fatix.fatipain.engine

import android.graphics.*

enum class Blend(val mode: BlendMode) {
    Normal(BlendMode.SRC_OVER), Multiply(BlendMode.MULTIPLY), Screen(BlendMode.SCREEN),
    Overlay(BlendMode.OVERLAY), Darken(BlendMode.DARKEN), Lighten(BlendMode.LIGHTEN),
    SoftLight(BlendMode.SOFT_LIGHT), Difference(BlendMode.DIFFERENCE), Add(BlendMode.PLUS)
}

data class Layer(
    val id: Int, val name: String, val tiles: Map<Point, Bitmap> = emptyMap(),
    val visible: Boolean = true, val locked: Boolean = false, val alphaLock: Boolean = false,
    val clip: Boolean = false, val opacity: Float = 1f, val blend: Blend = Blend.Normal
)

private fun paintOf(l: Layer) = Paint().apply { alpha = (l.opacity * 255).toInt(); blendMode = l.blend.mode }
private val source = Rect(1, 1, TILE + 1, TILE + 1)

private fun Canvas.tiles(map: Map<Point, Bitmap>, paint: Paint) = map.forEach { (k, t) ->
    drawBitmap(t, source, Rect(k.x * TILE, k.y * TILE, (k.x + 1) * TILE, (k.y + 1) * TILE), paint)
}

fun DrawingEngine.render(c: Canvas, filter: Boolean, isolate: Boolean) {
    val plain = Paint().apply { isFilterBitmap = filter }
    val mask = Paint().apply { blendMode = BlendMode.DST_IN }
    val current = brush
    fun content(i: Int) {
        val l = layers[i]
        if (i != active || current == null) c.tiles(l.tiles, plain)
        else if (current.type == BrushType.Eraser) c.tiles(working, plain)
        else {
            c.tiles(l.tiles, plain)
            val top = Paint(plain).apply { alpha = (current.opacity * 255).toInt() }
            if (l.alphaLock) {
                c.saveLayer(null, Paint().apply { blendMode = BlendMode.SRC_ATOP })
                c.tiles(stroke, top)
                c.restore()
            } else c.tiles(stroke, top)
        }
    }
    val all = if (isolate) c.saveLayer(null, null) else c.save()
    var i = 0
    while (i < layers.size) {
        var j = i + 1
        while (j < layers.size && layers[j].clip) j++
        val base = layers[i]
        if (base.visible) {
            val group = c.saveLayer(null, paintOf(base))
            content(i)
            for (k in i + 1 until j) if (layers[k].visible) {
                c.saveLayer(null, paintOf(layers[k]))
                content(k)
                c.saveLayer(null, mask); content(i); c.restore()
                c.restore()
            }
            c.restoreToCount(group)
        }
        i = j
    }
    c.restoreToCount(all)
}

private fun DrawingEngine.nextId() = layers.maxOf { it.id } + 1

fun DrawingEngine.change(f: (Layer) -> Layer) =
    commit(layers.mapIndexed { i, l -> if (i == active) f(l) else l })

fun DrawingEngine.addLayer() {
    if (layers.size >= 50) return
    val id = nextId()
    commit(layers.toMutableList().apply { add(active + 1, Layer(id, "Layer $id")) }, active + 1)
}

fun DrawingEngine.duplicateLayer() {
    if (layers.size >= 50) return
    val copy = layers[active].copy(id = nextId(), name = layers[active].name + " copy")
    commit(layers.toMutableList().apply { add(active + 1, copy) }, active + 1)
}

fun DrawingEngine.deleteLayer() {
    if (layers.size > 1) commit(layers.filterIndexed { i, _ -> i != active }, maxOf(0, active - 1))
}

fun DrawingEngine.moveLayer(by: Int) {
    val to = active + by
    if (to in layers.indices) commit(layers.toMutableList().apply { add(to, removeAt(active)) }, to)
}

val DrawingEngine.canMerge: Boolean
    get() {
        if (active == 0) return false
        val top = layers[active]
        val low = layers[active - 1]
        return top.visible && low.visible && !low.locked && !(low.clip && !top.clip)
    }

fun DrawingEngine.mergeDown() {
    if (!canMerge) return
    val top = layers[active]
    val low = layers[active - 1]
    val map = HashMap(low.tiles)
    val canvas = Canvas()
    for ((key, tile) in top.tiles) {
        var upper = tile
        if (top.clip && !low.clip) {
            val base = low.tiles[key] ?: continue
            upper = tile.copy(Bitmap.Config.ARGB_8888, true)
            canvas.setBitmap(upper)
            canvas.drawBitmap(base, 0f, 0f, Paint().apply { blendMode = BlendMode.DST_IN })
        }
        val out = map[key]?.copy(Bitmap.Config.ARGB_8888, true) ?: Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        canvas.setBitmap(out)
        canvas.drawBitmap(upper, 0f, 0f, paintOf(top))
        map[key] = out
    }
    val next = layers.toMutableList()
    next[active - 1] = low.copy(tiles = map)
    next.removeAt(active)
    commit(next, active - 1)
}

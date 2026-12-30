package com.fatix.fatipain.engine

import android.graphics.*

enum class Blend(val mode: BlendMode) {
    Normal(BlendMode.SRC_OVER), Multiply(BlendMode.MULTIPLY), Screen(BlendMode.SCREEN),
    Overlay(BlendMode.OVERLAY), Darken(BlendMode.DARKEN), Lighten(BlendMode.LIGHTEN),
    SoftLight(BlendMode.SOFT_LIGHT), Difference(BlendMode.DIFFERENCE), Add(BlendMode.PLUS)
}

/** Held by each member. Members are always next to each other; no nesting. */
data class Group(val id: Int, val name: String, val visible: Boolean = true, val opacity: Float = 1f, val blend: Blend = Blend.Normal)

data class Layer(
    val id: Int, val name: String, val tiles: Map<Point, Bitmap> = emptyMap(),
    val visible: Boolean = true, val locked: Boolean = false, val alphaLock: Boolean = false,
    val clip: Boolean = false, val opacity: Float = 1f, val blend: Blend = Blend.Normal, val group: Group? = null
) {
    val shown get() = visible && group?.visible != false
}

private fun paintOf(l: Layer) = Paint().apply { alpha = (l.opacity * 255).toInt(); blendMode = l.blend.mode }
private val source = Rect(1, 1, TILE + 1, TILE + 1)

private fun Canvas.tiles(map: Map<Point, Bitmap>, paint: Paint, target: Rect) = map.forEach { (k, t) ->
    target.set(k.x * TILE, k.y * TILE, (k.x + 1) * TILE, (k.y + 1) * TILE)
    drawBitmap(t, source, target, paint)
}

/** Offscreen buffers are used only where blending really needs one. */
fun DrawingEngine.render(c: Canvas, filter: Boolean, isolate: Boolean) {
    val target = Rect()
    val plain = Paint().apply { isFilterBitmap = filter }
    val mask = Paint().apply { blendMode = BlendMode.DST_IN }
    val current = brush
    fun content(i: Int) {
        val l = layers[i]
        val f = floating
        if (i == active && f != null) {
            c.tiles(if (f.keep) l.tiles else f.hole, plain, target)
            c.drawBitmap(f.image, f.matrix(), plain)
        } else if (i != active || current == null) {
            val look = preview?.takeIf { i == active && it.first === l.tiles }?.second ?: l.tiles
            c.tiles(look, plain, target)
        }
        else if (current.type.retouch) c.tiles(working, plain, target)
        else {
            c.tiles(l.tiles, plain, target)
            val top = Paint(plain).apply { alpha = (current.opacity * 255).toInt() }
            if (l.alphaLock) {
                c.saveLayer(null, Paint().apply { blendMode = BlendMode.SRC_ATOP })
                c.tiles(stroke, top, target)
                c.restore()
            } else c.tiles(stroke, top, target)
        }
    }
    val blended = isolate && layers.any { it.blend != Blend.Normal || (it.group != null && it.group.blend != Blend.Normal) }
    val all = if (blended) c.saveLayer(null, null) else c.save()
    var i = 0
    while (i < layers.size) {
        val group = layers[i].group
        var end = i + 1
        while (end < layers.size && group != null && layers[end].group?.id == group.id) end++
        if (group == null) while (end < layers.size && layers[end].group == null) end++
        if (group?.visible != false) {
            val outer = if (group != null && (group.opacity < 1f || group.blend != Blend.Normal))
                c.saveLayer(null, Paint().apply { alpha = (group.opacity * 255).toInt(); blendMode = group.blend.mode })
            else c.save()
            while (i < end) {
                var j = i + 1
                while (j < end && layers[j].clip) j++
                val base = layers[i]
                if (base.visible) {
                    val buffered = base.opacity < 1f || base.blend != Blend.Normal || j > i + 1 ||
                        (i == active && current != null && base.alphaLock)
                    val inner = if (buffered) c.saveLayer(null, paintOf(base)) else c.save()
                    content(i)
                    for (k in i + 1 until j) if (layers[k].visible) {
                        c.saveLayer(null, paintOf(layers[k]))
                        content(k)
                        c.saveLayer(null, mask); content(i); c.restore()
                        c.restore()
                    }
                    c.restoreToCount(inner)
                }
                i = j
            }
            c.restoreToCount(outer)
        }
        i = end
    }
    c.restoreToCount(all)
}

/** Small preview of one layer. Safe off the main thread: committed tiles never change. */
fun thumbnail(tiles: Map<Point, Bitmap>, width: Int, height: Int): Bitmap {
    val scale = 96f / maxOf(width, height)
    val out = Bitmap.createBitmap(maxOf(1, (width * scale).toInt()), maxOf(1, (height * scale).toInt()), Bitmap.Config.ARGB_8888)
    Canvas(out).apply { scale(scale, scale); tiles(tiles, Paint(Paint.FILTER_BITMAP_FLAG), Rect()) }
    return out
}

private fun DrawingEngine.nextId() = layers.maxOf { it.id } + 1

fun DrawingEngine.change(f: (Layer) -> Layer) =
    commit(layers.mapIndexed { i, l -> if (i == active) f(l) else l })

fun DrawingEngine.addLayer() {
    if (layers.size >= 50) return
    val id = nextId()
    commit(layers.toMutableList().apply { add(active + 1, Layer(id, "Layer $id", group = layers[active].group)) }, active + 1)
}

fun DrawingEngine.duplicateLayer() {
    if (layers.size >= 50) return
    val copy = layers[active].copy(id = nextId(), name = layers[active].name + " copy")
    commit(layers.toMutableList().apply { add(active + 1, copy) }, active + 1)
}

fun DrawingEngine.deleteLayer() {
    if (layers.size > 1) commit(layers.filterIndexed { i, _ -> i != active }, maxOf(0, active - 1))
}

/** Moving past a group edge joins or leaves the group, keeping members together. */
fun DrawingEngine.moveLayer(by: Int) {
    val own = layers[active].group
    val other = layers.getOrNull(active + by)
    if (own != null && other?.group?.id != own.id) change { it.copy(group = null) }
    else if (other == null) return
    else if (own == null && other.group != null) change { it.copy(group = other.group) }
    else commit(layers.toMutableList().apply { add(active + by, removeAt(active)) }, active + by)
}

fun DrawingEngine.groupLayer() {
    val id = layers.maxOf { it.group?.id ?: 0 } + 1
    change { it.copy(group = Group(id, "Group $id")) }
}

fun DrawingEngine.changeGroup(f: (Group) -> Group?) {
    val own = layers[active].group ?: return
    val next = f(own)
    commit(layers.map { if (it.group?.id == own.id) it.copy(group = next) else it })
}

fun DrawingEngine.deleteGroup() {
    val own = layers[active].group ?: return
    val rest = layers.filter { it.group?.id != own.id }
    if (rest.isNotEmpty()) commit(rest, minOf(active, rest.lastIndex))
}

/** Swaps the whole group with the layer or group next to it. */
fun DrawingEngine.moveGroup(up: Boolean) {
    val own = layers[active].group ?: return
    val from = layers.indexOfFirst { it.group?.id == own.id }
    val to = layers.indexOfLast { it.group?.id == own.id } + 1
    val other = layers.getOrNull(if (up) to else from - 1) ?: return
    val size = other.group?.let { g -> layers.count { it.group?.id == g.id } } ?: 1
    val next = layers.toMutableList()
    val block = next.subList(from, to).toList()
    next.subList(from, to).clear()
    next.addAll(if (up) from + size else from - size, block)
    commit(next, active + if (up) size else -size)
}

val DrawingEngine.canMerge: Boolean
    get() {
        if (active == 0) return false
        val top = layers[active]
        val low = layers[active - 1]
        return top.visible && low.visible && top.group?.id == low.group?.id && !low.locked && !(low.clip && !top.clip)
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

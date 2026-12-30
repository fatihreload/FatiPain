package com.fatix.fatipain.canvas

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

enum class Preview { Path, Line, Box, Oval }
enum class Paper(val argb: Int) { White(-1), Cream(0xFFF3E9D2.toInt()), Black(0xFF000000.toInt()), Transparent(0) }
enum class Symmetry { Off, Vertical, Horizontal, Quad, Radial, Kaleido }

class Viewport {
    var document by mutableStateOf(IntSize(2048, 2048)); private set
    /** Document points of the current tool gesture, for the on-screen outline. */
    val trace = mutableStateListOf<Offset>()
    var preview = Preview.Path
    var mirrored by mutableStateOf(false)
    val vertices = mutableStateListOf<Offset>()
    var locked by mutableStateOf(false)
    val guides = Guides()
    var grid by mutableStateOf(false)
    /** Where the brush tip circle is shown, in document coordinates; null hides it. */
    var cursor by mutableStateOf<androidx.compose.ui.geometry.Offset?>(null)
    var cursorSize by mutableStateOf(0f)
    var symmetry by mutableStateOf(Symmetry.Off)
    var paper by mutableStateOf(Paper.White)
    var scale by mutableFloatStateOf(1f); private set
    var degrees by mutableFloatStateOf(0f); private set
    var offset by mutableStateOf(Offset.Zero); private set
    private var view = IntSize.Zero

    fun resize(size: IntSize) {
        val first = view == IntSize.Zero
        view = size
        if (first) fit()
    }

    fun newDocument(width: Int, height: Int) {
        document = IntSize(width, height)
        guides.mode = Guide.Off
        vertices.clear()
        fit()
    }

    fun fit() {
        if (view.width == 0 || view.height == 0) return
        scale = 0.9f * min(view.width.toFloat() / document.width, view.height.toFloat() / document.height)
        degrees = 0f
        offset = Offset.Zero
    }

    /** Moves the view so that this document point is in the middle of the screen. */
    fun centerOn(p: Offset) {
        if (locked) return
        val x = (p.x - document.width / 2f) * scale * (if (mirrored) -1 else 1)
        val y = (p.y - document.height / 2f) * scale
        val r = Math.toRadians(degrees.toDouble())
        offset = -Offset(x * cos(r).toFloat() - y * sin(r).toFloat(), x * sin(r).toFloat() + y * cos(r).toFloat())
    }

    fun toDocument(p: Offset): Offset {
        val v = p - Offset(view.width / 2f, view.height / 2f) - offset
        val r = Math.toRadians(-degrees.toDouble())
        val x = v.x * cos(r).toFloat() - v.y * sin(r).toFloat()
        val y = v.x * sin(r).toFloat() + v.y * cos(r).toFloat()
        return Offset((if (mirrored) -x else x) / scale + document.width / 2f, y / scale + document.height / 2f)
    }

    /** Straightens a canvas that was left only slightly tilted. */
    fun snapRotation() {
        if (abs((degrees + 540f) % 360f - 180f) < 4f) degrees = 0f
    }

    /** Keeps the document point under the fingers fixed while zooming and rotating. */
    fun transform(centroid: Offset, pan: Offset, zoom: Float, rotation: Float) {
        if (locked) return
        val next = (scale * zoom).coerceIn(0.05f, 32f)
        val z = next / scale
        val c = centroid - Offset(view.width / 2f, view.height / 2f)
        val v = offset - c
        val r = Math.toRadians(rotation.toDouble())
        val cos = cos(r).toFloat()
        val sin = sin(r).toFloat()
        offset = c + pan + Offset(v.x * cos - v.y * sin, v.x * sin + v.y * cos) * z
        scale = next
        degrees = (degrees + rotation) % 360f
    }
}

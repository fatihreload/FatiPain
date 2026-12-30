package com.fatix.fatipain.engine

import java.io.*

/** One PSD layer record. [row] fills unpremultiplied ARGB. section: 0 layer, 1 folder, 3 folder end. */
class PsdLayer(
    val name: String, val left: Int = 0, val top: Int = 0, val width: Int = 0, val height: Int = 0,
    val opacity: Float = 1f, val visible: Boolean = true, val clip: Boolean = false,
    val blend: String = "norm", val section: Int = 0, val row: (Int, IntArray) -> Unit = { _, _ -> }
)

private val shifts = intArrayOf(24, 16, 8, 0) // alpha, red, green, blue

private fun DataOutputStream.plane(width: Int, height: Int, shift: Int, row: (Int, IntArray) -> Unit) {
    val pixels = IntArray(width)
    val bytes = ByteArray(width)
    for (y in 0 until height) {
        row(y, pixels)
        for (x in 0 until width) bytes[x] = (pixels[x] ushr shift).toByte()
        write(bytes)
    }
}

private fun record(l: PsdLayer): ByteArray {
    val extra = ByteArrayOutputStream()
    DataOutputStream(extra).apply {
        writeInt(0); writeInt(0) // no mask, no blending ranges
        val short = l.name.take(31).map { if (it.code in 32..126) it else '?' }.joinToString("")
        writeByte(short.length); writeBytes(short)
        repeat((4 - (short.length + 1) % 4) % 4) { writeByte(0) }
        writeBytes("8BIMluni")
        val padded = l.name.length % 2 * 2
        writeInt(4 + l.name.length * 2 + padded)
        writeInt(l.name.length); writeChars(l.name)
        repeat(padded) { writeByte(0) }
        if (l.section != 0) {
            writeBytes("8BIMlsct"); writeInt(12); writeInt(l.section); writeBytes("8BIM"); writeBytes(l.blend)
        }
    }
    val out = ByteArrayOutputStream()
    DataOutputStream(out).apply {
        writeInt(l.top); writeInt(l.left); writeInt(l.top + l.height); writeInt(l.left + l.width)
        writeShort(4)
        for (id in intArrayOf(-1, 0, 1, 2)) { writeShort(id); writeInt(2 + l.width * l.height) }
        writeBytes("8BIM"); writeBytes(if (l.blend == "pass") "norm" else l.blend)
        writeByte((l.opacity * 255).toInt())
        writeByte(if (l.clip) 1 else 0)
        writeByte(if (l.visible) 0 else 2)
        writeByte(0)
        writeInt(extra.size()); write(extra.toByteArray())
    }
    return out.toByteArray()
}

/** RGB, 8 bit, uncompressed, streamed. [layers] run bottom to top. */
fun writePsd(stream: OutputStream, width: Int, height: Int, layers: List<PsdLayer>, merged: (Int, IntArray) -> Unit) {
    val records = layers.map(::record)
    val length = 2L + records.sumOf { it.size.toLong() } + layers.sumOf { 4L * (2 + it.width.toLong() * it.height) }
    require(length < Int.MAX_VALUE - 16) { "Too large for PSD. Use fewer layers or a smaller canvas" }
    val even = length + length % 2
    DataOutputStream(BufferedOutputStream(stream)).use { out ->
        out.writeBytes("8BPS"); out.writeShort(1); out.write(ByteArray(6))
        out.writeShort(3); out.writeInt(height); out.writeInt(width); out.writeShort(8); out.writeShort(3)
        out.writeInt(0); out.writeInt(0) // colour mode data, image resources
        out.writeInt((even + 8).toInt()); out.writeInt(even.toInt())
        out.writeShort(layers.size)
        records.forEach { out.write(it) }
        layers.forEach { l ->
            for (shift in shifts) { out.writeShort(0); out.plane(l.width, l.height, shift, l.row) }
        }
        if (length % 2 == 1L) out.writeByte(0)
        out.writeInt(0) // global mask
        out.writeShort(0)
        for (shift in shifts.drop(1)) out.plane(width, height, shift, merged)
    }
}

package com.fatix.fatipain

import android.graphics.ColorMatrix
import android.graphics.Rect
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType
import com.fatix.fatipain.engine.curveLut

@Composable
fun ExtraDialogs(studio: StudioViewModel) {
    fun close() { studio.dialog = "" }
    if (studio.dialog == "curve") {
        var shadows by remember { mutableFloatStateOf(64f) }
        var mids by remember { mutableFloatStateOf(128f) }
        var highlights by remember { mutableFloatStateOf(191f) }
        AlertDialog(
            onDismissRequest = ::close,
            title = { Text("Kurva layer") },
            text = {
                Column {
                    Text("Bayangan"); Slider(shadows, { shadows = it }, valueRange = 0f..255f)
                    Text("Tengah"); Slider(mids, { mids = it }, valueRange = 0f..255f)
                    Text("Terang"); Slider(highlights, { highlights = it }, valueRange = 0f..255f)
                }
            },
            confirmButton = { TextButton({ close(); studio.curve(curveLut(shadows, mids, highlights)) }) { Text("Terapkan") } },
            dismissButton = { TextButton(::close) { Text("Batal") } }
        )
    }
    if (studio.dialog == "adjust") {
        var brightness by remember { mutableFloatStateOf(0f) }
        var contrast by remember { mutableFloatStateOf(1f) }
        var saturation by remember { mutableFloatStateOf(1f) }
        AlertDialog(
            onDismissRequest = ::close,
            title = { Text("Sesuaikan warna layer") },
            text = {
                Column {
                    Text("Kecerahan"); Slider(brightness, { brightness = it }, valueRange = -100f..100f)
                    Text("Kontras"); Slider(contrast, { contrast = it }, valueRange = 0.5f..1.5f)
                    Text("Saturasi"); Slider(saturation, { saturation = it }, valueRange = 0f..2f)
                }
            },
            confirmButton = {
                TextButton({
                    val matrix = ColorMatrix().apply { setSaturation(saturation) }
                    val c = contrast
                    val t = 128 * (1 - c) + brightness
                    matrix.postConcat(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f)))
                    close()
                    studio.adjust(matrix)
                }) { Text("Terapkan") }
            },
            dismissButton = { TextButton(::close) { Text("Batal") } }
        )
    }
    if (studio.dialog == "size") {
        var width by remember { mutableStateOf("${studio.engine.width}") }
        var height by remember { mutableStateOf("${studio.engine.height}") }
        val w = width.toIntOrNull()?.takeIf { it in 16..8192 }
        val h = height.toIntOrNull()?.takeIf { it in 16..8192 }
        val numbers = KeyboardOptions(keyboardType = KeyboardType.Number)
        AlertDialog(
            onDismissRequest = ::close,
            title = { Text("Ukuran kanvas") },
            text = {
                Column {
                    Text("Gambar tetap di tengah dan tidak diskalakan.")
                    OutlinedTextField(width, { width = it }, label = { Text("Lebar, px") }, keyboardOptions = numbers, isError = w == null)
                    OutlinedTextField(height, { height = it }, label = { Text("Tinggi, px") }, keyboardOptions = numbers, isError = h == null)
                }
            },
            confirmButton = {
                TextButton({
                    val left = (studio.engine.width - w!!) / 2
                    val top = (studio.engine.height - h!!) / 2
                    studio.engine.crop(Rect(left, top, left + w, top + h))
                    close()
                    studio.sync()
                }, enabled = w != null && h != null) { Text("Ubah") }
            },
            dismissButton = { TextButton(::close) { Text("Batal") } }
        )
    }
}

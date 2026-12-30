package com.fatix.fatipain

import android.graphics.Rect
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType
import com.fatix.fatipain.engine.Pattern
import com.fatix.fatipain.engine.addPanels

@Composable
fun ExtraDialogs(studio: StudioViewModel) {
    fun close() { studio.dialog = "" }
    if (studio.dialog == "pattern") {
        var size by remember { mutableFloatStateOf(studio.patternSize.toFloat()) }
        AlertDialog(
            onDismissRequest = ::close,
            title = { Text("Isi pola") },
            text = {
                Column {
                    Row { Pattern.entries.forEach { p -> FilterChip(studio.pattern == p, { studio.pattern = p }, { Text(p.label) }) } }
                    Text("Jarak ${size.toInt()} px"); Slider(size, { size = it }, valueRange = 6f..128f)
                }
            },
            confirmButton = { TextButton({ studio.patternSize = size.toInt(); studio.tool = Tool.Pattern; close() }) { Text("Pakai, lalu ketuk area") } },
            dismissButton = { TextButton(::close) { Text("Batal") } }
        )
    }
    if (studio.dialog == "panel") {
        var rows by remember { mutableFloatStateOf(3f) }
        var columns by remember { mutableFloatStateOf(2f) }
        var border by remember { mutableFloatStateOf(8f) }
        AlertDialog(
            onDismissRequest = ::close,
            title = { Text("Panel komik") },
            text = {
                Column {
                    Text("Baris ${rows.toInt()}"); Slider(rows, { rows = it }, valueRange = 1f..5f, steps = 3)
                    Text("Kolom ${columns.toInt()}"); Slider(columns, { columns = it }, valueRange = 1f..4f, steps = 2)
                    Text("Garis ${border.toInt()} px"); Slider(border, { border = it }, valueRange = 2f..40f)
                }
            },
            confirmButton = {
                TextButton({
                    val ok = studio.engine.addPanels(rows.toInt(), columns.toInt(), border.toInt(), studio.color.toInt())
                    studio.message = if (ok) null else "Panel gagal: kanvas terlalu besar atau kecil, atau layer penuh"
                    close()
                    studio.frame.intValue++
                }) { Text("Buat") }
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

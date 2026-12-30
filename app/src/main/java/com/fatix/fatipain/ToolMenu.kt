package com.fatix.fatipain

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.canvas.*
import com.fatix.fatipain.engine.flip
import com.fatix.fatipain.ui.icon

private class Item(val name: String, val path: String, val active: Boolean = false, val action: () -> Unit)

@Composable
fun ToolMenu(studio: StudioViewModel, modifier: Modifier, newCanvas: () -> Unit, close: () -> Unit) {
    var edit by remember { mutableStateOf(false) }
    val view = studio.viewport
    val w = view.document.width.toFloat()
    val h = view.document.height.toFloat()

    fun tool(name: String, t: Tool, path: String) = Item(name, path, studio.tool == t) { studio.tool = t; studio.message = null; close() }
    fun mirror(name: String, s: Symmetry, path: String) = Item(name, path, view.symmetry == s) {
        view.symmetry = if (view.symmetry == s) Symmetry.Off else s
        val now = view.symmetry
        studio.engine.mirrorX = now == Symmetry.Vertical || now == Symmetry.Quad
        studio.engine.mirrorY = now == Symmetry.Horizontal || now == Symmetry.Quad
        studio.engine.radial = now == Symmetry.Radial
    }
    fun guide(name: String, g: Guide, path: String) = Item(name, path, view.guides.mode == g) {
        view.guides.set(if (view.guides.mode == g) Guide.Off else g, w, h)
    }

    val sections = if (!edit) listOf(
        "Peralatan" to listOf(
            tool("Kuas", Tool.Brush, "M20 2L22 4L10 18L6 14ZM5 16L8 19L3 21Z"),
            tool("Isi", Tool.Fill, "M11 3L20 12L11 21L2 12ZM21 16L23 20A2 2 0 1 1 19 20Z"),
            tool("Gradien", Tool.Gradient, "M3 3H21V5H3ZM3 8H21V11H3ZM3 14H21V21H3Z"),
            tool("Teks", Tool.Text, "M4 4H20V8H14V20H10V8H4Z"),
            tool("Pipet", Tool.Eyedropper, "M15 2L22 9L19 12L17 10L8 20L3 21L4 16L14 7L12 5Z")),
        "Bentuk" to listOf(
            tool("Garis", Tool.Line, "M3 19L19 3L21 5L5 21Z"),
            tool("Persegi", Tool.Box, "M3 3H21V21H3ZM6 6V18H18V6Z"),
            tool("Lingkaran", Tool.Circle, "M12 2A10 10 0 1 0 12.1 2ZM12 5A7 7 0 1 0 12.1 5Z")),
        "Simetri" to listOf(
            mirror("Vertikal", Symmetry.Vertical, "M11 2H13V22H11ZM9 7V17L2 12ZM15 7L22 12L15 17Z"),
            mirror("Horizontal", Symmetry.Horizontal, "M2 11H22V13H2ZM7 9H17L12 2ZM7 15L12 22L17 15Z"),
            mirror("Empat", Symmetry.Quad, "M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z"),
            mirror("Radial", Symmetry.Radial, "M11 2H13V22H11ZM3 6L4 5L21 17L20 18ZM20 5L21 6L4 18L3 17Z")),
        "Panduan" to listOf(
            guide("Penggaris", Guide.Ruler, "M2 16L16 2L22 8L8 22Z"),
            guide("1 Titik", Guide.OnePoint, "M12 3L22 21H2ZM12 10L8 18H16Z"),
            guide("2 Titik", Guide.TwoPoint, "M2 12L12 3L22 12L12 21ZM6 12L12 17L18 12L12 7Z")),
        "Kamera" to listOf(
            Item("Pas", "M3 3H10V6H6V10H3ZM14 14H21V21H14V18H18Z") { view.fit() },
            Item("Kunci", "M6 10V7A6 6 0 0 1 18 7V10H20V22H4V10ZM9 10H15V7A3 3 0 0 0 9 7Z", view.locked) { view.locked = !view.locked })
    ) else listOf(
        "Pilih" to listOf(
            tool("Lasso", Tool.Lasso, "M12 3C25 3 25 17 12 17L7 22L8 16C-2 13 1 3 12 3ZM12 6C3 6 3 14 12 14C21 14 21 6 12 6Z"),
            tool("Persegi", Tool.Select, "M3 3H9V5H5V9H3ZM15 3H21V9H19V5H15ZM3 15H5V19H9V21H3ZM19 15H21V21H15V19H19Z")),
        "Ubah" to listOf(
            Item("Balik H", "M11 2H13V22H11ZM9 6V18L2 18ZM15 6L22 18H15Z") { studio.engine.flip(true); studio.frame.intValue++ },
            Item("Balik V", "M2 11H22V13H2ZM6 9H18L18 2ZM6 15H18L6 22Z") { studio.engine.flip(false); studio.frame.intValue++ }),
        "Kanvas" to listOf(
            tool("Potong", Tool.Crop, "M6 2H8V16H22V18H18V22H16V18H6V8H2V6H6ZM10 6H18V14H16V8H10Z"),
            Item("Baru", "M10 3H14V10H21V14H14V21H10V14H3V10H10Z") { close(); newCanvas() },
            Item("Kertas", "M5 2H15L20 7V22H5Z") { view.paper = Paper.entries[(view.paper.ordinal + 1) % Paper.entries.size] },
            Item("Tema", "M14 3C4 3 1 17 11 21C16 23 21 20 22 16C13 18 8 9 14 3Z") { studio.dark = !studio.dark })
    )

    Surface(modifier.width(310.dp), RoundedCornerShape(20.dp), MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
        Column(Modifier.heightIn(max = 520.dp)) {
            TabRow(if (edit) 1 else 0) {
                Tab(!edit, { edit = false }, text = { Text("Buat") })
                Tab(edit, { edit = true }, text = { Text("Edit") })
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(10.dp)) {
                sections.forEach { (title, items) ->
                    Text(title, style = MaterialTheme.typography.labelMedium)
                    items.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { Cell(it, Modifier.weight(1f)) }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Cell(item: Item, modifier: Modifier) {
    val tint = if (item.active) 0xFF12B5A5 else 0xFF8C96A8
    Column(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (item.active) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = item.action).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(remember(item.path, tint) { icon(item.path, tint, tint) }, null, Modifier.size(24.dp))
        Text(item.name, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
    }
}

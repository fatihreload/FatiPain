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
import com.fatix.fatipain.engine.BrushType
import com.fatix.fatipain.engine.flip
import com.fatix.fatipain.ui.icon

private class Item(val name: String, val path: String, val active: Boolean = false, val action: () -> Unit)

@Composable
fun ToolMenu(studio: StudioViewModel, modifier: Modifier, newCanvas: () -> Unit, close: () -> Unit) {
    var edit by remember { mutableStateOf(false) }
    val view = studio.viewport
    val w = view.document.width.toFloat()
    val h = view.document.height.toFloat()

    fun tool(name: String, t: Tool, path: String) = Item(name, path, studio.tool == t) {
        studio.tool = t
        view.vertices.clear()
        studio.message = if (t == Tool.Polygon) "Ketuk tiap sudut, lalu ketuk titik pertama untuk selesai" else if (t == Tool.Path) "Ketuk titik-titik kurva; ketuk titik terakhir lagi untuk selesai, atau titik pertama untuk menutup"
            else if (t == Tool.SelectPath) "Ketuk titik-titik kurva, lalu ketuk titik pertama untuk memilih" else null
        close()
    }
    fun retouch(name: String, t: BrushType, path: String) = Item(name, path, studio.tool == Tool.Brush && studio.type == t) {
        studio.type = t
        studio.tool = Tool.Brush
        studio.engine.cloneSource = null
        studio.message = if (t == BrushType.Clone) "Ketuk titik sumber, lalu gambar di tempat tujuan" else null
        close()
    }
    fun mirror(name: String, s: Symmetry, path: String) = Item(name, path, view.symmetry == s) {
        view.symmetry = if (view.symmetry == s) Symmetry.Off else s
        val now = view.symmetry
        studio.engine.mirrorX = now == Symmetry.Vertical || now == Symmetry.Quad
        studio.engine.mirrorY = now == Symmetry.Horizontal || now == Symmetry.Quad
        studio.engine.radial = now == Symmetry.Radial || now == Symmetry.Kaleido
        studio.engine.kaleido = now == Symmetry.Kaleido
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
            Item("Pola", "M3 3H9V9H3ZM15 3H21V9H15ZM9 9H15V15H9ZM3 15H9V21H3ZM15 15H21V21H15Z", studio.tool == Tool.Pattern) { close(); studio.dialog = "pattern" },
            retouch("Klon", BrushType.Clone, "M9 3H15L14 12H20V17H4V12H10ZM4 19H20V21H4Z"),
            tool("Pipet", Tool.Eyedropper, "M15 2L22 9L19 12L17 10L8 20L3 21L4 16L14 7L12 5Z")),
        "Panduan" to listOf(
            Item("Lazy", "M12 4A8 8 0 1 0 12.1 4ZM12 7A5 5 0 1 0 12.1 7ZM12 10A2 2 0 1 0 12.1 10Z", studio.brush.stabilizer >= 0.8f) {
                studio.brush = studio.brush.copy(stabilizer = if (studio.brush.stabilizer >= 0.8f) 0f else 0.85f)
            }),
        "Bentuk" to listOf(
            tool("Garis", Tool.Line, "M3 19L19 3L21 5L5 21Z"),
            tool("Persegi", Tool.Box, "M3 3H21V21H3ZM6 6V18H18V6Z"),
            tool("Jalur", Tool.Path, "M3 19C3 5 12 5 12 12S21 19 21 5H18C18 16 15 16 15 12C15 2 0 2 0 19Z"),
            tool("Busur", Tool.Arc, "M3 20C3 0 21 0 21 20H18C18 5 6 5 6 20Z"),
            tool("Lingkaran", Tool.Circle, "M12 2A10 10 0 1 0 12.1 2ZM12 5A7 7 0 1 0 12.1 5Z")),
        "Simetri" to listOf(
            mirror("Vertikal", Symmetry.Vertical, "M11 2H13V22H11ZM9 7V17L2 12ZM15 7L22 12L15 17Z"),
            mirror("Horizontal", Symmetry.Horizontal, "M2 11H22V13H2ZM7 9H17L12 2ZM7 15L12 22L17 15Z"),
            mirror("Empat", Symmetry.Quad, "M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z"),
            mirror("Kaleido", Symmetry.Kaleido, "M11 2H13V22H11ZM9 5L3 8L9 11ZM15 5L21 8L15 11ZM9 13L3 16L9 19ZM15 13L21 16L15 19Z"),
            mirror("Radial", Symmetry.Radial, "M11 2H13V22H11ZM3 6L4 5L21 17L20 18ZM20 5L21 6L4 18L3 17Z")),
        "Perspektif" to listOf(
            guide("Lengkung", Guide.Curve, "M12 2A10 10 0 1 0 12.1 2ZM12 4C5 9 5 15 12 20C19 15 19 9 12 4Z"),
            guide("Penggaris", Guide.Ruler, "M2 16L16 2L22 8L8 22Z"),
            guide("1 Titik", Guide.OnePoint, "M12 3L22 21H2ZM12 10L8 18H16Z"),
            guide("2 Titik", Guide.TwoPoint, "M2 12L12 3L22 12L12 21ZM6 12L12 17L18 12L12 7Z"),
            guide("3 Titik", Guide.ThreePoint, "M12 2L22 8V18L12 22L2 18V8ZM12 7L7 10V15L12 18L17 15V10Z"),
            guide("Arsiran", Guide.Hatch, "M3 17L17 3L19 5L5 19ZM3 9L9 3L11 5L5 11ZM13 19L19 13L21 15L15 21Z"),
            guide("Isometrik", Guide.Isometric, "M12 2L21 7V17L12 22L3 17V7ZM12 5L6 8L12 11L18 8Z"),
            guide("Elips", Guide.Ellipse, "M12 6C26 6 26 18 12 18C-2 18 -2 6 12 6ZM12 9C3 9 3 15 12 15C21 15 21 9 12 9Z"),
            Item("Kisi", "M7 2H9V7H15V2H17V7H22V9H17V15H22V17H17V22H15V17H9V22H7V17H2V15H7V9H2V7H7ZM9 9V15H15V9Z", view.grid) { view.grid = !view.grid }),
        "Kamera" to listOf(
            Item("Navigator", "M12 2A10 10 0 1 0 12.1 2ZM16 8L13 13L8 16L11 11Z", studio.navigator) { studio.navigator = !studio.navigator; close() },
            Item("Pas", "M3 3H10V6H6V10H3ZM14 14H21V21H14V18H18Z") { view.fit() },
            Item("Balik", "M11 2H13V22H11ZM9 6V18L2 12ZM15 6L22 12L15 18Z", view.mirrored) { view.mirrored = !view.mirrored },
            Item("Kunci", "M6 10V7A6 6 0 0 1 18 7V10H20V22H4V10ZM9 10H15V7A3 3 0 0 0 9 7Z", view.locked) { view.locked = !view.locked })
    ) else listOf(
        "Pilih" to listOf(
            tool("Lasso", Tool.Lasso, "M12 3C25 3 25 17 12 17L7 22L8 16C-2 13 1 3 12 3ZM12 6C3 6 3 14 12 14C21 14 21 6 12 6Z"),
            tool("Poligon", Tool.Polygon, "M12 2L22 9L18 21H6L2 9ZM12 6L6 10L8 17H16L18 10Z"),
            tool("Tongkat", Tool.Wand, "M3 19L14 8L17 11L6 22ZM17 2L18 5L21 6L18 7L17 10L16 7L13 6L16 5Z"),
            tool("Warna", Tool.SameColor, "M12 2C18 9 20 12 20 15A8 7 0 0 1 4 15C4 12 6 9 12 2Z"),
            tool("Lingkaran", Tool.SelectEllipse, "M12 2A10 10 0 1 0 12.1 2ZM12 4A8 8 0 1 0 12.1 4Z"),
            tool("Jalur", Tool.SelectPath, "M3 19C3 5 12 5 12 12S21 19 21 5H18C18 16 15 16 15 12C15 2 0 2 0 19Z"),
            tool("Kuas", Tool.SelectBrush, "M20 2L22 4L12 14L10 12ZM8 14L10 16C10 21 6 22 2 21C6 19 4 14 8 14Z"),
            tool("Persegi", Tool.Select, "M3 3H9V5H5V9H3ZM15 3H21V9H19V5H15ZM3 15H5V19H9V21H3ZM19 15H21V21H15V19H19Z")),
        "Ubah" to listOf(
            Item("Dasar", "M12 2L16 7H8ZM12 22L8 17H16ZM2 12L7 8V16ZM22 12L17 16V8Z") { close(); studio.liftAll(false) },
            Item("Jangkar", "M3 3H9V5H5V9H3ZM15 3H21V9H19V5H15ZM3 15H5V19H9V21H3ZM19 15H21V21H15V19H19ZM12 9A3 3 0 1 0 12.1 9Z") { close(); studio.liftAll(false, anchor = true) },
            Item("Lengkungkan", "M3 4C9 8 15 2 21 4C18 10 19 15 21 21C15 18 9 18 3 21C6 14 6 10 3 4Z") { close(); studio.liftAll(false, warp = true) },
            Item("Distorsikan", "M3 20L8 5L21 3V20Z") { close(); studio.liftAll(true) },
            Item("Balik H", "M11 2H13V22H11ZM9 6V18L2 18ZM15 6L22 18H15Z") { studio.engine.flip(true); studio.frame.intValue++ },
            Item("Balik V", "M2 11H22V13H2ZM6 9H18L18 2ZM6 15H18L6 22Z") { studio.engine.flip(false); studio.frame.intValue++ }),
        "Retouch" to listOf(
            retouch("Blur", BrushType.Blur, "M12 3A9 9 0 1 0 12.1 3ZM7 9H17V11H7ZM6 13H18V15H6Z"),
            retouch("Klon", BrushType.Clone, "M9 3H15L14 12H20V17H4V12H10ZM4 19H20V21H4Z"),
            retouch("Liquify", BrushType.Liquify, "M2 8C8 2 14 14 22 8V12C14 18 8 6 2 12ZM2 15C8 9 14 21 22 15V19C14 25 8 13 2 19Z")),
        "Warna" to listOf(
            Item("Sesuaikan", "M3 5H21V7H3ZM3 11H21V13H3ZM3 17H21V19H3ZM7 3H10V9H7ZM14 9H17V15H14Z") { close(); studio.dialog = "adjust" },
            Item("Kurva", "M3 3H5V19H21V21H3ZM6 17C12 17 10 5 19 4V7C13 7 15 19 6 19Z") { close(); studio.dialog = "curve" },
            Item("Abu-abu", "M12 2A10 10 0 1 0 12.1 2ZM12 5A7 7 0 0 1 12 19Z") { close(); studio.adjust(android.graphics.ColorMatrix().apply { setSaturation(0f) }) },
            Item("Negatif", "M3 3H21V21H3ZM5 19L19 5V19Z") {
                close()
                studio.adjust(android.graphics.ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)))
            },
            Item("Sepia", "M4 4H20V20H4ZM7 17H17L13 11L11 14L10 13Z") {
                close()
                studio.adjust(android.graphics.ColorMatrix().apply {
                    setSaturation(0f)
                    postConcat(android.graphics.ColorMatrix().apply { setScale(1f, 0.87f, 0.68f, 1f) })
                })
            }),
        "Pola" to listOf(
            Item("Simetri", "M12 2A3 3 0 1 0 12.1 2ZM5 9A3 3 0 1 0 5.1 9ZM19 9A3 3 0 1 0 19.1 9ZM8 16A3 3 0 1 0 8.1 16ZM16 16A3 3 0 1 0 16.1 16Z", studio.tool == Tool.Symmetry) {
                studio.tool = Tool.Symmetry
                view.vertices.clear()
                view.vertices.add(androidx.compose.ui.geometry.Offset(w / 2, h / 2))
                studio.message = "Ketuk untuk memindahkan titik pusat, lalu tekan ✓"
                close()
            },
            Item("Petak", "M3 3H11V11H3ZM13 3H21V11H13ZM3 13H11V21H3ZM13 13H21V21H13Z", studio.engine.tiled) {
                studio.engine.tiled = !studio.engine.tiled
                studio.message = if (studio.engine.tiled) "Mode petak aktif: goresan menyambung di tepi kanvas" else null
                close()
            }),
        "Kanvas" to listOf(
            tool("Luruskan", Tool.Straighten, "M2 8L20 4L22 16L4 20ZM4 10L6 17L19 14L18 7Z"),
            Item("Panel", "M3 3H21V21H3ZM5 5V11H11V5ZM13 5V11H19V5ZM5 13V19H19V13Z") { close(); studio.dialog = "panel" },
            Item("Ukuran", "M3 3H11V5H7L12 10L10 12L5 7V11H3ZM21 21H13V19H17L12 14L14 12L19 17V13H21Z") { close(); studio.dialog = "size" },
            tool("Potong", Tool.Crop, "M6 2H8V16H22V18H18V22H16V18H6V8H2V6H6ZM10 6H18V14H16V8H10Z"),
            Item("Baru", "M10 3H14V10H21V14H14V21H10V14H3V10H10Z") { close(); newCanvas() },
            Item("Kertas", "M5 2H15L20 7V22H5Z") { view.paper = Paper.entries[(view.paper.ordinal + 1) % Paper.entries.size] },
            Item("Tema", "M14 3C4 3 1 17 11 21C16 23 21 20 22 16C13 18 8 9 14 3Z") { studio.dark = !studio.dark })
    )

    Surface(modifier.width(310.dp), RoundedCornerShape(20.dp), MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface) {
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

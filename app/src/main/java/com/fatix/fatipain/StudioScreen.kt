package com.fatix.fatipain

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.fatix.fatipain.engine.BrushType

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.fatix.fatipain.ui.IconAction
import com.fatix.fatipain.ui.StudioIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.canvas.*
import androidx.compose.foundation.clickable
import com.fatix.fatipain.ui.GlassBar
import kotlin.math.roundToInt

@Composable
fun StudioScreen(studio: StudioViewModel) {
    val viewport = studio.viewport
    var panel by rememberSaveable { mutableStateOf("") } // "", brush, tools, layers
    var ui by rememberSaveable { mutableStateOf(true) }
    var creating by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    fun toggle(name: String) { panel = if (panel == name) "" else name }
    BackHandler(!ui || panel.isNotEmpty()) { if (!ui) ui = true else panel = "" }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DrawingSurface(viewport, studio.engine, studio.frame, { studio.brush }, { studio.color.toInt() }, studio::toolAction, Modifier.fillMaxSize())
        val full by remember { derivedStateOf { studio.frame.intValue; studio.engine.full } }
        val selecting by remember { derivedStateOf { studio.frame.intValue; studio.engine.floating != null } }
        if (ui) {
            GlassBar(Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(8.dp)) { FileMenu(studio) }
            GlassBar(Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(8.dp)) {
                val engine = studio.engine
                studio.revision
                IconAction(StudioIcons.Undo, "Urung", engine.canUndo) { engine.undo(); studio.sync() }
                IconAction(StudioIcons.Redo, "Ulang", engine.canRedo) { engine.redo(); studio.sync() }
                IconAction(StudioIcons.Eye, "Sembunyi") { ui = false; panel = "" }
            }
        }
        if (ui && studio.navigator) Navigator(studio, Modifier.align(Alignment.CenterStart).padding(8.dp))
        if (ui && panel == "layers") LayerPanel(studio, Modifier.align(Alignment.CenterEnd).padding(8.dp))
        if (ui && panel == "tools") ToolMenu(studio, Modifier.align(Alignment.CenterEnd).padding(8.dp), { creating = true }) { panel = "" }
        Column(
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(8.dp).widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            studio.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            val adjusting = studio.dialog == "adjust" || studio.dialog == "curve"
            if (studio.dialog == "brush") BrushEditor(studio) else if (studio.tool == Tool.Symmetry) SymmetryBar(studio) else if (adjusting) AdjustPanel(studio) else if (selecting) SelectionPanel(studio) else if (ui && panel == "brush") BrushPanel(studio)
            if (ui && studio.tool == Tool.Brush && studio.type == BrushType.Eraser && panel != "brush" && studio.dialog != "brush") EraserBar(studio)
            if (adjusting || studio.dialog == "brush") Unit else if (ui) GlassBar {
                IconAction(StudioIcons.Brush, studio.type.label) { studio.tool = Tool.Brush; toggle("brush") }
                IconAction(StudioIcons.Eraser, if (studio.type == BrushType.Eraser) "Aktif" else "Hapus") {
                    studio.tool = Tool.Brush
                    studio.type = if (studio.type == BrushType.Eraser) BrushType.Pen else BrushType.Eraser
                }
                Box(Modifier.padding(horizontal = 10.dp).size(36.dp).clip(CircleShape).background(Color(studio.color))
                    .border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape).clickable { picking = true })
                IconAction(StudioIcons.Layers, "Layer") { toggle("layers") }
                IconAction(StudioIcons.Fit, "Alat") { toggle("tools") }
            } else GlassBar { IconAction(StudioIcons.Eye, "Tampil") { ui = true } }
        }
        if (full) Text("Memori penuh. Pakai kanvas lebih kecil.", Modifier.align(Alignment.Center), MaterialTheme.colorScheme.error)
    }
    // Blocks touches while a file is loading or being written.
    if (studio.busy) Box(Modifier.fillMaxSize().clickable {}, Alignment.Center) { CircularProgressIndicator() }
    if (picking) ColorDialog(studio) { picking = false }
    ToolDialogs(studio)
    if (creating) NewCanvasDialog(studio) { creating = false }
}

@Composable
private fun NewCanvasDialog(studio: StudioViewModel, close: () -> Unit) {
    val viewport = studio.viewport
    var width by remember { mutableStateOf(viewport.document.width.toString()) }
    var height by remember { mutableStateOf(viewport.document.height.toString()) }
    val w = width.toIntOrNull()?.takeIf { it in 16..8192 }
    val h = height.toIntOrNull()?.takeIf { it in 16..8192 }
    val numbers = KeyboardOptions(keyboardType = KeyboardType.Number)
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Kanvas baru") },
        text = {
            Column {
                Row {
                    listOf("1:1" to (2048 to 2048), "4:3" to (2048 to 1536), "16:9" to (2560 to 1440)).forEach { (name, s) ->
                        TextButton({ width = "${s.first}"; height = "${s.second}" }) { Text(name) }
                    }
                }
                OutlinedTextField(width, { width = it }, label = { Text("Lebar, 16–8192 px") }, keyboardOptions = numbers, isError = w == null)
                OutlinedTextField(height, { height = it }, label = { Text("Tinggi, 16–8192 px") }, keyboardOptions = numbers, isError = h == null)
            }
        },
        confirmButton = {
            TextButton({ studio.newProject(w!!, h!!); close() }, enabled = w != null && h != null) { Text("Buat") }
        },
        dismissButton = { TextButton(close) { Text("Batal") } }
    )
}

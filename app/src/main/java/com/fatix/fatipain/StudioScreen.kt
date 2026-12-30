package com.fatix.fatipain

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.canvas.*
import com.fatix.fatipain.engine.DrawingEngine
import com.fatix.fatipain.ui.GlassBar
import kotlin.math.roundToInt

@Composable
fun StudioScreen(studio: StudioViewModel) {
    val viewport = studio.viewport
    var showLayers by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DrawingSurface(viewport, studio.engine, studio.frame, { studio.brush }, { studio.color.toInt() }, studio::toolAction, Modifier.fillMaxSize())
        ToolBar(studio, Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(8.dp))
        if (showLayers) LayerPanel(studio, Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(top = 80.dp, end = 8.dp))
        val full by remember { derivedStateOf { studio.frame.intValue; studio.engine.full } }
        if (full) Text("Memory limit reached. Use a smaller canvas.", Modifier.align(Alignment.TopCenter).safeDrawingPadding(), MaterialTheme.colorScheme.error)
        Column(
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
        BrushPanel(studio)
        GlassBar {
            val engine = studio.engine
            studio.frame.intValue
            TextButton({ engine.undo(); studio.frame.intValue++ }, enabled = engine.canUndo) { Text("Undo") }
            TextButton({ engine.redo(); studio.frame.intValue++ }, enabled = engine.canRedo) { Text("Redo") }
            TextButton({ showLayers = !showLayers }) { Text("Layers") }
            TextButton({ creating = true }) { Text("New") }
            TextButton({ viewport.paper = Paper.entries[(viewport.paper.ordinal + 1) % Paper.entries.size] }) {
                Text("Paper: ${viewport.paper.name}")
            }
            TextButton(viewport::fit) { Text("Fit ${(viewport.scale * 100).roundToInt()}%") }
            TextButton({ studio.dark = !studio.dark }) { Text(if (studio.dark) "Light" else "Dark") }
        }
        }
    }
    if (creating) NewCanvasDialog(viewport, studio.engine, studio.frame) { creating = false }
}

@Composable
private fun NewCanvasDialog(viewport: Viewport, engine: DrawingEngine, frame: MutableIntState, close: () -> Unit) {
    var width by remember { mutableStateOf(viewport.document.width.toString()) }
    var height by remember { mutableStateOf(viewport.document.height.toString()) }
    val w = width.toIntOrNull()?.takeIf { it in 16..8192 }
    val h = height.toIntOrNull()?.takeIf { it in 16..8192 }
    val numbers = KeyboardOptions(keyboardType = KeyboardType.Number)
    AlertDialog(
        onDismissRequest = close,
        title = { Text("New canvas") },
        text = {
            Column {
                Text("This erases the current drawing. Saving arrives in Stage 5.")
                Row {
                    listOf("1:1" to (2048 to 2048), "4:3" to (2048 to 1536), "16:9" to (2560 to 1440)).forEach { (name, s) ->
                        TextButton({ width = "${s.first}"; height = "${s.second}" }) { Text(name) }
                    }
                }
                OutlinedTextField(width, { width = it }, label = { Text("Width, 16–8192 px") }, keyboardOptions = numbers, isError = w == null)
                OutlinedTextField(height, { height = it }, label = { Text("Height, 16–8192 px") }, keyboardOptions = numbers, isError = h == null)
            }
        },
        confirmButton = {
            TextButton({ viewport.newDocument(w!!, h!!); engine.reset(w, h); frame.intValue++; close() }, enabled = w != null && h != null) { Text("Create") }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } }
    )
}

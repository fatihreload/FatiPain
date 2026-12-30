package com.fatix.fatipain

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
    var showLayers by rememberSaveable { mutableStateOf(false) }
    var ui by rememberSaveable { mutableStateOf(true) }
    var creating by remember { mutableStateOf(false) }
    BackHandler(!ui) { ui = true }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DrawingSurface(viewport, studio.engine, studio.frame, { studio.brush }, { studio.color.toInt() }, studio::toolAction, Modifier.fillMaxSize())
        val full by remember { derivedStateOf { studio.frame.intValue; studio.engine.full } }
        val selecting by remember { derivedStateOf { studio.frame.intValue; studio.engine.floating != null } }
        AnimatedVisibility(ui, Modifier.align(Alignment.TopCenter), slideInVertically { -it } + fadeIn(), slideOutVertically { -it } + fadeOut()) {
            ToolBar(studio, Modifier.safeDrawingPadding().padding(8.dp))
        }
        AnimatedVisibility(ui && showLayers, Modifier.align(Alignment.TopEnd), fadeIn() + scaleIn(), fadeOut() + scaleOut()) {
            LayerPanel(studio, Modifier.safeDrawingPadding().padding(top = 80.dp, end = 8.dp))
        }
        AnimatedVisibility(ui, Modifier.align(Alignment.BottomCenter), slideInVertically { it } + fadeIn(), slideOutVertically { it } + fadeOut()) {
            Column(
                Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp).widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (selecting) SelectionPanel(studio) else BrushPanel(studio)
                GlassBar {
                    val engine = studio.engine
                    studio.revision
                    IconAction(StudioIcons.Undo, "Undo", engine.canUndo) { engine.undo(); studio.sync() }
                    IconAction(StudioIcons.Redo, "Redo", engine.canRedo) { engine.redo(); studio.sync() }
                    IconAction(StudioIcons.Layers, "Layers") { showLayers = !showLayers }
                    FileMenu(studio)
                    IconAction(StudioIcons.New, "New") { creating = true }
                    IconAction(StudioIcons.Fit, "${(viewport.scale * 100).roundToInt()}%") { viewport.fit() }
                    TextButton({ viewport.paper = Paper.entries[(viewport.paper.ordinal + 1) % Paper.entries.size] }) { Text(viewport.paper.name) }
                    IconAction(StudioIcons.Theme, "Theme") { studio.dark = !studio.dark }
                    IconAction(StudioIcons.Eye, "Hide") { ui = false }
                }
            }
        }
        if (!ui) GlassBar(Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(8.dp)) {
            IconAction(StudioIcons.Eye, "Show") { ui = true }
        }
        if (full) Text("Memory limit reached. Use a smaller canvas.", Modifier.align(Alignment.Center), MaterialTheme.colorScheme.error)
    }
    // Blocks touches while a file is loading or being written.
    if (studio.busy) Box(Modifier.fillMaxSize().clickable {}, Alignment.Center) { CircularProgressIndicator() }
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
        title = { Text("New canvas") },
        text = {
            Column {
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
            TextButton({ studio.newProject(w!!, h!!); close() }, enabled = w != null && h != null) { Text("Create") }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } }
    )
}

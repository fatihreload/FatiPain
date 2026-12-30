package com.fatix.fatipain

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import com.fatix.fatipain.engine.*
import kotlin.math.roundToInt

@Composable
fun LayerPanel(studio: StudioViewModel, modifier: Modifier) {
    val engine = studio.engine
    studio.revision // recompose only when the document changes
    val layer = engine.layers[engine.active]
    var renaming by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    fun act(f: DrawingEngine.() -> Unit) { engine.f(); studio.frame.intValue++ }

    Surface(modifier.width(290.dp), MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surface.copy(alpha = 0.97f), MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()).padding(10.dp)) {
            studio.revision
            engine.layers.indices.reversed().forEach { i ->
                val l = engine.layers[i]
                val g = l.group
                if (g != null && engine.layers.getOrNull(i + 1)?.group?.id != g.id) {
                    Row(Modifier.fillMaxWidth().clickable { act { select(i) } }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(g.visible, { act { select(i); changeGroup { it.copy(visible = !it.visible) } } })
                        Text("▾ " + g.name, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Row(Modifier.padding(start = if (g != null) 20.dp else 0.dp).fillMaxWidth()
                    .background(if (i == engine.active) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable { act { select(i) } }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(l.visible, { act { select(i); change { it.copy(visible = !it.visible) } } })
                    key(l.id) { Preview(l, engine.width, engine.height) }
                    Text((if (l.clip) "↳ " else "") + l.name + (if (l.locked) " 🔒" else ""))
                }
            }
            Buttons {
                TextButton({ act { addLayer() } }) { Text("Tambah") }
                TextButton({ act { duplicateLayer() } }) { Text("Duplikat") }
                TextButton({ act { deleteLayer() } }, enabled = engine.layers.size > 1 && !layer.locked) { Text("Hapus") }
            }
            Buttons {
                TextButton({ act { moveLayer(1) } }, enabled = engine.active < engine.layers.lastIndex || layer.group != null) { Text("Naik") }
                TextButton({ act { moveLayer(-1) } }, enabled = engine.active > 0 || layer.group != null) { Text("Turun") }
                TextButton({ act { mergeDown() } }, enabled = engine.canMerge) { Text("Gabung") }
                TextButton({ renaming = layer.name }) { Text("Ganti nama") }
            }
            GroupControls(studio)
            Buttons {
                FilterChip(layer.locked, { act { change { it.copy(locked = !it.locked) } } }, { Text("Kunci") })
                FilterChip(layer.alphaLock, { act { change { it.copy(alphaLock = !it.alphaLock) } } }, { Text("Kunci alpha") })
                FilterChip(layer.clip, { act { change { it.copy(clip = !it.clip) } } }, { Text("Klip") }, enabled = engine.active > 0)
            }
            var opacity by remember(layer.id, layer.opacity) { mutableFloatStateOf(layer.opacity) }
            Text("Opasitas ${(opacity * 100).roundToInt()}%")
            // Applied on release: one drag is one undo step.
            Slider(opacity, { opacity = it }, onValueChangeFinished = { act { change { it.copy(opacity = opacity) } } })
            Box {
                TextButton({ menu = true }) { Text("Mode: ${layer.blend.name}") }
                DropdownMenu(menu, { menu = false }) {
                    Blend.entries.forEach { b ->
                        DropdownMenuItem({ Text(b.name) }, { menu = false; act { change { it.copy(blend = b) } } })
                    }
                }
            }
        }
    }
    renaming?.let { name ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            text = { OutlinedTextField(name, { renaming = it.take(30) }, label = { Text("Nama layer") }, singleLine = true) },
            confirmButton = { TextButton({ act { change { it.copy(name = name) } }; renaming = null }, enabled = name.isNotBlank()) { Text("Ganti nama") } },
            dismissButton = { TextButton({ renaming = null }) { Text("Batal") } }
        )
    }
}

@Composable
private fun Preview(layer: Layer, width: Int, height: Int) {
    // Rebuilt only when this layer's pixels change.
    val image by produceState<ImageBitmap?>(null, layer.tiles, width, height) {
        value = withContext(Dispatchers.Default) { thumbnail(layer.tiles, width, height).asImageBitmap() }
    }
    Box(Modifier.size(40.dp).background(Color.White)) { image?.let { Image(it, null, Modifier.fillMaxSize()) } }
    Spacer(Modifier.width(8.dp))
}

@Composable
private fun Buttons(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp), content = content)

package com.fatix.fatipain

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.fatix.fatipain.engine.*
import kotlin.math.roundToInt

@Composable
fun GroupControls(studio: StudioViewModel) {
    studio.revision
    val engine = studio.engine
    val group = engine.layers[engine.active].group
    var renaming by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    fun act(f: DrawingEngine.() -> Unit) { engine.f(); studio.frame.intValue++ }

    if (group == null) {
        TextButton({ act { groupLayer() } }) { Text("Buat grup") }
        return
    }
    HorizontalDivider()
    Text("${group.name}: pakai Naik/Turun untuk memasukkan atau mengeluarkan layer")
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        TextButton({ act { moveGroup(true) } }) { Text("Grup naik") }
        TextButton({ act { moveGroup(false) } }) { Text("Grup turun") }
        TextButton({ renaming = group.name }) { Text("Ganti nama") }
        TextButton({ act { changeGroup { null } } }) { Text("Bubarkan") }
        TextButton({ act { deleteGroup() } }) { Text("Hapus grup") }
    }
    var opacity by remember(group.id, group.opacity) { mutableFloatStateOf(group.opacity) }
    Text("Opasitas grup ${(opacity * 100).roundToInt()}%")
    Slider(opacity, { opacity = it }, onValueChangeFinished = { act { changeGroup { it.copy(opacity = opacity) } } })
    Box {
        TextButton({ menu = true }) { Text("Mode grup: ${group.blend.name}") }
        DropdownMenu(menu, { menu = false }) {
            Blend.entries.forEach { b ->
                DropdownMenuItem({ Text(b.name) }, { menu = false; act { changeGroup { it.copy(blend = b) } } })
            }
        }
    }
    HorizontalDivider()
    renaming?.let { name ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            text = { OutlinedTextField(name, { renaming = it.take(30) }, label = { Text("Nama grup") }, singleLine = true) },
            confirmButton = { TextButton({ act { changeGroup { it.copy(name = name) } }; renaming = null }, enabled = name.isNotBlank()) { Text("Ganti nama") } },
            dismissButton = { TextButton({ renaming = null }) { Text("Batal") } }
        )
    }
}

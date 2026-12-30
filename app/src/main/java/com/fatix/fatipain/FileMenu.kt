package com.fatix.fatipain

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.fatix.fatipain.ui.IconAction
import com.fatix.fatipain.ui.StudioIcons

@Composable
fun FileMenu(studio: StudioViewModel) {
    var shown by remember { mutableStateOf(false) }
    var type by rememberSaveable { mutableStateOf("png") }
    var title by remember { mutableStateOf("") }
    var doomed by remember { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(CreateDocument("image/*")) { it?.let { uri -> studio.export(uri, type) } }
    val backup = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { it?.let(studio::backup) }
    val picture = rememberLauncherForActivityResult(GetContent()) { it?.let(studio::importImage) }
    val project = rememberLauncherForActivityResult(OpenDocument()) { it?.let(studio::openFile) }

    IconAction(StudioIcons.File, "File") { title = studio.name; shown = true }
    if (!shown) return
    fun close(action: () -> Unit) { shown = false; studio.message = null; action() }
    AlertDialog(
        onDismissRequest = { shown = false },
        title = { Text(studio.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(title, { title = it }, label = { Text("Project name") }, singleLine = true)
                Line {
                    TextButton({ close { studio.save(true) } }) { Text("Save") }
                    TextButton({ close { studio.rename(title) } }) { Text("Rename") }
                    TextButton({ close { studio.duplicate() } }) { Text("Duplicate") }
                }
                Line {
                    TextButton({ close { picture.launch("image/*") } }) { Text("Import image") }
                    TextButton({ close { project.launch(arrayOf("*/*")) } }) { Text("Open file") }
                    TextButton({ close { backup.launch("${studio.name}.fatipain") } }) { Text("Backup") }
                }
                Line {
                    listOf("png" to "png", "jpeg" to "jpg", "webp" to "webp", "psd" to "psd").forEach { (kind, ext) ->
                        TextButton({ close { type = kind; export.launch("${studio.name}.$ext") } }) { Text("Export ${ext.uppercase()}") }
                    }
                }
                Text("Projects")
                studio.projects().filter { it != studio.name }.forEach { p ->
                    Line {
                        TextButton({ close { studio.switchTo(p) } }) { Text(p) }
                        TextButton({ if (doomed == p) close { studio.delete(p) } else doomed = p }) {
                            Text(if (doomed == p) "Confirm delete" else "Delete")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ shown = false }) { Text("Close") } }
    )
}

@Composable
private fun Line(content: @Composable RowScope.() -> Unit) = Row(Modifier.horizontalScroll(rememberScrollState()), content = content)

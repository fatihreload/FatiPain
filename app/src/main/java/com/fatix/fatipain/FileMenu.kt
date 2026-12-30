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

    IconAction(StudioIcons.File, "Berkas") { title = studio.name; shown = true }
    if (!shown) return
    fun close(action: () -> Unit) { shown = false; studio.message = null; action() }
    AlertDialog(
        onDismissRequest = { shown = false },
        title = { Text(studio.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(title, { title = it }, label = { Text("Nama proyek") }, singleLine = true)
                Line {
                    TextButton({ close { studio.save(true) } }) { Text("Simpan") }
                    TextButton({ close { studio.rename(title) } }) { Text("Ganti nama") }
                    TextButton({ close { studio.duplicate() } }) { Text("Duplikat") }
                }
                Line {
                    TextButton({ close { picture.launch("image/*") } }) { Text("Impor gambar") }
                    TextButton({ close { project.launch(arrayOf("*/*")) } }) { Text("Buka berkas") }
                    TextButton({ close { backup.launch("${studio.name}.fatipain") } }) { Text("Cadangkan") }
                }
                Line {
                    listOf("png" to "png", "jpeg" to "jpg", "webp" to "webp", "psd" to "psd").forEach { (kind, ext) ->
                        TextButton({ close { type = kind; export.launch("${studio.name}.$ext") } }) { Text("Ekspor ${ext.uppercase()}") }
                    }
                }
                Text("Proyek")
                studio.projects().filter { it != studio.name }.forEach { p ->
                    Line {
                        TextButton({ close { studio.switchTo(p) } }) { Text(p) }
                        TextButton({ if (doomed == p) close { studio.delete(p) } else doomed = p }) {
                            Text(if (doomed == p) "Yakin hapus" else "Hapus")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ shown = false }) { Text("Tutup") } }
    )
}

@Composable
private fun Line(content: @Composable RowScope.() -> Unit) = Row(Modifier.horizontalScroll(rememberScrollState()), content = content)

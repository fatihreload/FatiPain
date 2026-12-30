package com.fatix.fatipain

import android.graphics.*
import android.net.Uri
import android.os.Build
import androidx.lifecycle.viewModelScope
import com.fatix.fatipain.canvas.Paper
import com.fatix.fatipain.engine.*
import java.io.*
import java.nio.ByteBuffer
import java.util.zip.*
import kotlin.math.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import org.json.*

private class Snapshot(val w: Int, val h: Int, val paper: Paper, val layers: List<Layer>, val active: Int)
private fun StudioViewModel.snapshot() = Snapshot(engine.width, engine.height, viewport.paper, engine.layers, engine.active)

/** Zip of a JSON manifest and raw tiles. Layers stay separate and pixel-exact. */
private fun write(s: Snapshot, out: OutputStream) = ZipOutputStream(out.buffered()).use { zip ->
    zip.setLevel(Deflater.BEST_SPEED)
    fun entry(name: String, bytes: ByteArray) { zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry() }
    val list = JSONArray()
    s.layers.forEach { l ->
        list.put(JSONObject().put("id", l.id).put("name", l.name).put("visible", l.visible).put("locked", l.locked)
            .put("alphaLock", l.alphaLock).put("clip", l.clip).put("opacity", l.opacity.toDouble()).put("blend", l.blend.name).put("group", l.group?.let { g ->
                JSONObject().put("id", g.id).put("name", g.name).put("visible", g.visible).put("opacity", g.opacity.toDouble()).put("blend", g.blend.name)
            }))
        l.tiles.forEach { (k, t) ->
            val buffer = ByteBuffer.allocate(t.byteCount)
            t.copyPixelsToBuffer(buffer)
            entry("${l.id}/${k.x}_${k.y}", buffer.array())
        }
    }
    entry("manifest.json", JSONObject().put("version", 1).put("width", s.w).put("height", s.h)
        .put("paper", s.paper.name).put("active", s.active).put("layers", list).toString().toByteArray())
}

private fun read(file: File): Snapshot = ZipFile(file).use { zip ->
    fun bytes(e: ZipEntry) = zip.getInputStream(e).use { it.readBytes() }
    val m = JSONObject(String(bytes(zip.getEntry("manifest.json"))))
    val entries = zip.entries().toList()
    check(entries.size * SIDE * SIDE * 4L < Runtime.getRuntime().maxMemory() / 2) { "Project is too large for this device" }
    val array = m.getJSONArray("layers")
    val layers = (0 until array.length()).map { n ->
        val j = array.getJSONObject(n)
        val id = j.getInt("id")
        val tiles = entries.filter { it.name.startsWith("$id/") }.associate { e ->
            val (x, y) = e.name.substringAfter('/').split('_').map { it.toInt() }
            val tile = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
            tile.copyPixelsFromBuffer(ByteBuffer.wrap(bytes(e)))
            Point(x, y) to tile
        }
        Layer(id, j.getString("name"), tiles, j.getBoolean("visible"), j.getBoolean("locked"), j.getBoolean("alphaLock"),
            j.getBoolean("clip"), j.getDouble("opacity").toFloat(), Blend.valueOf(j.getString("blend")), j.optJSONObject("group")?.let { g ->
                Group(g.getInt("id"), g.getString("name"), g.getBoolean("visible"), g.getDouble("opacity").toFloat(), Blend.valueOf(g.getString("blend")))
            })
    }
    Snapshot(m.getInt("width"), m.getInt("height"), Paper.valueOf(m.getString("paper")), layers, m.getInt("active"))
}

fun StudioViewModel.file(name: String) = File(folder, "$name.fatipain")
fun StudioViewModel.projects() = folder.listFiles().orEmpty().filter { it.extension == "fatipain" }.map { it.nameWithoutExtension }.sorted()
private fun StudioViewModel.unique(base: String): String {
    val clean = base.filter { it.isLetterOrDigit() || it in " -_" }.trim().take(40).ifEmpty { "Untitled" }
    return generateSequence(1) { it + 1 }.map { if (it == 1) clean else "$clean $it" }.first { !file(it).exists() }
}

/** File operations run one at a time. Errors are shown, never swallowed. */
fun StudioViewModel.job(block: Boolean = true, work: suspend () -> Unit) = viewModelScope.launch {
    lock.withLock {
        if (block) busy = true
        try { work() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { message = "Galat berkas: ${e.message}" }
        catch (e: OutOfMemoryError) { message = "Memori tidak cukup" }
        finally { if (block) busy = false; frame.intValue++ }
    }
}

private suspend fun StudioViewModel.store(force: Boolean = false) {
    val s = snapshot()
    if (!force && s.layers === savedLayers && s.paper == savedPaper) return
    val target = file(name)
    withContext(Dispatchers.IO) {
        val temp = File(folder, "saving.tmp")
        write(s, FileOutputStream(temp))
        check(temp.renameTo(target)) { "Could not save" }
    }
    savedLayers = s.layers; savedPaper = s.paper
    prefs.edit().putString("last", name).apply()
}

private fun StudioViewModel.show(s: Snapshot, newName: String) {
    viewport.newDocument(s.w, s.h); viewport.paper = s.paper
    engine.load(s.w, s.h, s.layers, s.active)
    name = newName; savedLayers = engine.layers; savedPaper = s.paper
    prefs.edit().putString("last", newName).apply()
}

suspend fun StudioViewModel.open(target: String) {
    try { show(withContext(Dispatchers.IO) { read(file(target)) }, target) }
    catch (e: Exception) {
        name = unique("Recovered") // never autosave over the unreadable file
        throw e
    }
}

fun StudioViewModel.save(force: Boolean = false) = job(false) { store(force) }
fun StudioViewModel.switchTo(target: String) = job { store(); open(target) }
fun StudioViewModel.newProject(w: Int, h: Int) = job {
    store()
    show(Snapshot(w, h, Paper.White, listOf(Layer(1, "Layer 1")), 0), unique("Untitled"))
}
fun StudioViewModel.rename(to: String) = job {
    store(true)
    val next = unique(to)
    check(file(name).renameTo(file(next))) { "Could not rename" }
    name = next; prefs.edit().putString("last", next).apply()
}
fun StudioViewModel.duplicate() = job { store(); name = unique("$name copy"); store(true) }
fun StudioViewModel.delete(target: String) = job { if (target != name) file(target).delete() }

private fun StudioViewModel.output(uri: Uri) = getApplication<android.app.Application>().contentResolver.openOutputStream(uri, "wt")!!
private fun StudioViewModel.input(uri: Uri) = getApplication<android.app.Application>().contentResolver.openInputStream(uri)!!

fun StudioViewModel.backup(uri: Uri) = job {
    val s = snapshot()
    withContext(Dispatchers.IO) { write(s, output(uri)) }
    message = "Cadangan tersimpan"
}

fun StudioViewModel.openFile(uri: Uri) = job {
    store()
    val next = unique("Imported")
    withContext(Dispatchers.IO) { input(uri).use { i -> file(next).outputStream().use { i.copyTo(it) } } }
    open(next)
}

fun StudioViewModel.export(uri: Uri, type: String) = job {
    val s = snapshot()
    withContext(Dispatchers.Default) {
        val image = Bitmap.createBitmap(s.w, s.h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        canvas.drawColor(if ((type == "jpeg" || type == "psd") && s.paper == Paper.Transparent) Color.WHITE else s.paper.argb)
        DrawingEngine().apply { load(s.w, s.h, s.layers, s.active) }.render(canvas, false, true)
        if (type == "psd") {
            writeLayeredPsd(output(uri), s.w, s.h, s.layers, image)
            return@withContext
        }
        val format = when {
            type == "png" -> Bitmap.CompressFormat.PNG
            type == "jpeg" -> Bitmap.CompressFormat.JPEG
            Build.VERSION.SDK_INT >= 30 -> Bitmap.CompressFormat.WEBP_LOSSLESS
            else -> @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
        }
        output(uri).use { check(image.compress(format, if (type == "jpeg") 95 else 100, it)) { "Export failed" } }
    }
    message = "Berhasil diekspor"
}

/** Places a picture, scaled to fit, on a new layer. */
fun StudioViewModel.importImage(uri: Uri) = job {
    val w = engine.width
    val h = engine.height
    val source = ImageDecoder.createSource(getApplication<android.app.Application>().contentResolver, uri)
    val tiles = withContext(Dispatchers.Default) {
        val image = ImageDecoder.decodeBitmap(source) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = min(1f, min(w.toFloat() / info.size.width, h.toFloat() / info.size.height))
            d.setTargetSize(max(1, (info.size.width * scale).toInt()), max(1, (info.size.height * scale).toInt()))
        }
        val x = (w - image.width) / 2
        val y = (h - image.height) / 2
        buildMap {
            for (i in x / TILE..(x + image.width - 1) / TILE) for (j in y / TILE..(y + image.height - 1) / TILE) {
                val tile = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
                Canvas(tile).drawBitmap(image, x - i * TILE + 1f, y - j * TILE + 1f, null)
                put(Point(i, j), tile)
            }
        }
    }
    val id = engine.layers.maxOf { it.id } + 1
    engine.commit(engine.layers + Layer(id, "Image $id", tiles), engine.layers.size)
}

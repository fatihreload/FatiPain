package com.fatix.fatipain

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import com.fatix.fatipain.canvas.Viewport
import com.fatix.fatipain.engine.*

enum class Tool { Brush, Eyedropper, Fill, Gradient }

class StudioViewModel : ViewModel() {
    val viewport = Viewport()
    val engine = DrawingEngine()
    val frame = mutableIntStateOf(0)
    var dark by mutableStateOf(true)
    var color by mutableLongStateOf(0xFF1B1B1F)
    var type by mutableStateOf(BrushType.Pen)
    private val brushes = mutableStateMapOf<BrushType, Brush>()
    var tool by mutableStateOf(Tool.Brush)
    var message by mutableStateOf<String?>(null)

    fun toolAction(): ((Offset, Offset) -> Unit)? {
        fun report(ok: Boolean) { message = if (ok) null else "Blocked: layer locked or hidden, or canvas over 16 MP" }
        return when (tool) {
            Tool.Brush -> null
            Tool.Eyedropper -> { _, end ->
                engine.pick(end.x.toInt(), end.y.toInt(), viewport.paper.argb)?.let {
                    color = it.toLong() and 0xFFFFFFFFL
                    tool = Tool.Brush
                }
            }
            Tool.Fill -> { _, end -> report(engine.fill(end.x.toInt(), end.y.toInt(), color.toInt())) }
            Tool.Gradient -> { start, end -> report(engine.gradient(start.x, start.y, end.x, end.y, color.toInt())) }
        }
    }

    var brush: Brush
        get() = brushes[type] ?: defaultBrush(type)
        set(value) { brushes[value.type] = value }
}

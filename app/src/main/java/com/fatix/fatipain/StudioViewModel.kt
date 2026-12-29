package com.fatix.fatipain

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import com.fatix.fatipain.canvas.Viewport
import com.fatix.fatipain.engine.*

class StudioViewModel : ViewModel() {
    val viewport = Viewport()
    val engine = DrawingEngine()
    val frame = mutableIntStateOf(0)
    var dark by mutableStateOf(true)
    var color by mutableLongStateOf(0xFF1B1B1F)
    var type by mutableStateOf(BrushType.Pen)
    private val brushes = mutableStateMapOf<BrushType, Brush>()
    var brush: Brush
        get() = brushes[type] ?: defaultBrush(type)
        set(value) { brushes[value.type] = value }
}

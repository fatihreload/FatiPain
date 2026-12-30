package com.fatix.fatipain.engine

enum class Texture { Smooth, Grain, Bristle, Wet }
enum class BrushType { Pencil, Pen, Ink, Watercolor, Oil, Acrylic, Airbrush, Marker, Charcoal, Eraser, Blur, Clone, Liquify;
    /** Retouch brushes change the layer's own pixels instead of adding paint. */
    val retouch get() = ordinal >= Eraser.ordinal
}

data class Brush(
    val type: BrushType, val size: Float, val opacity: Float, val flow: Float, val spacing: Float,
    val stabilizer: Float, val hardness: Float, val texture: Texture,
    val pressureSize: Boolean, val pressureFlow: Boolean,
    /** How strongly the brush picks up paint already on the layer. */
    val wet: Float = 0f,
    /** Height of the tip relative to its width; below 1 makes a calligraphy nib held at [nib] degrees. */
    val flat: Float = 1f,
    val nib: Float = 0f,
    /** Random spread of each dab, in brush widths. */
    val scatter: Float = 0f
)

fun defaultBrush(t: BrushType): Brush {
    fun b(size: Float, opacity: Float, flow: Float, spacing: Float, hard: Float,
          texture: Texture = Texture.Smooth, ps: Boolean = true, pf: Boolean = false, stab: Float = 0.2f) =
        Brush(t, size, opacity, flow, spacing, stab, hard, texture, ps, pf)
    val brush = when (t) {
        BrushType.Pencil -> b(8f, 0.9f, 0.7f, 0.12f, 0.6f, Texture.Grain, pf = true)
        BrushType.Pen -> b(6f, 1f, 1f, 0.06f, 0.92f)
        BrushType.Ink -> b(18f, 1f, 1f, 0.05f, 0.9f, stab = 0.45f)
        BrushType.Watercolor -> b(70f, 0.65f, 0.12f, 0.1f, 0.8f, Texture.Wet, pf = true)
        BrushType.Oil -> b(48f, 1f, 0.7f, 0.04f, 0.8f, Texture.Bristle)
        BrushType.Acrylic -> b(42f, 1f, 0.9f, 0.07f, 0.85f, Texture.Grain)
        BrushType.Airbrush -> b(120f, 1f, 0.08f, 0.08f, 0f, ps = false, pf = true)
        BrushType.Marker -> b(30f, 0.6f, 1f, 0.06f, 0.85f, ps = false)
        BrushType.Charcoal -> b(36f, 0.95f, 0.5f, 0.1f, 0.5f, Texture.Grain, pf = true)
        BrushType.Eraser -> b(40f, 1f, 1f, 0.08f, 0.8f)
        BrushType.Blur -> b(80f, 0.7f, 1f, 0.2f, 0.4f, ps = false)
        BrushType.Clone -> b(60f, 1f, 1f, 0.15f, 0.7f, ps = false, stab = 0f)
        BrushType.Liquify -> b(120f, 0.8f, 1f, 0.06f, 0.2f, ps = false, stab = 0f)
    }
    return brush.copy(wet = when (t) {
        BrushType.Watercolor -> 0.5f
        BrushType.Oil -> 0.65f
        BrushType.Acrylic -> 0.25f
        else -> 0f
    })
}

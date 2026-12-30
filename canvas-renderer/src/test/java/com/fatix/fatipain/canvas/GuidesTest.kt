package com.fatix.fatipain.canvas

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class GuidesTest {
    @Test fun rulerKeepsPointsOnItsLine() {
        val g = Guides().apply { next(1000f, 1000f) }
        val p = g.constrain(Offset(400f, 900f), 5f)!!
        assertEquals(400f, p.x, 0.01f)
        assertEquals(500f, p.y, 0.01f)
    }
}

package com.fatix.fatipain.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewportTest {
    private fun viewport() = Viewport().apply { resize(IntSize(1000, 1600)) }

    @Test fun screenCentreIsDocumentCentre() {
        val p = viewport().toDocument(Offset(500f, 800f))
        assertEquals(1024f, p.x, 0.01f)
        assertEquals(1024f, p.y, 0.01f)
    }

    @Test fun pointUnderFingersStaysThere() {
        val v = viewport()
        val centroid = Offset(300f, 500f)
        val pan = Offset(40f, -25f)
        val before = v.toDocument(centroid)
        v.transform(centroid, pan, 1.7f, 33f)
        val after = v.toDocument(centroid + pan)
        assertEquals(before.x, after.x, 0.05f)
        assertEquals(before.y, after.y, 0.05f)
    }
}

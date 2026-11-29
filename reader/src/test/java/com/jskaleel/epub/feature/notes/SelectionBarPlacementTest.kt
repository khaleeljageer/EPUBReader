package com.jskaleel.epub.feature.notes

import com.jskaleel.epub.model.PageRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionBarPlacementTest {
    private fun place(anchor: PageRect, barWidth: Int = 300) = SelectionBarPlacement.place(
        anchor = anchor,
        barWidth = barWidth,
        barHeight = 64,
        containerWidth = 400,
        containerHeight = 800,
        minTop = 40,
        margin = 8,
        gap = 14,
        pointerInset = 25,
    )

    @Test
    fun `goes above the selection when there is room`() {
        val placement = place(PageRect(100f, 300f, 200f, 330f))
        assertTrue(placement.above)
        assertEquals(300 - 14 - 64, placement.y)
    }

    @Test
    fun `goes below when the selection is near the top`() {
        val placement = place(PageRect(100f, 60f, 200f, 90f))
        assertFalse(placement.above)
        assertEquals(90 + 14, placement.y)
    }

    @Test
    fun `stays inside the screen and points at the selection`() {
        val nearLeft = place(PageRect(0f, 300f, 40f, 330f))
        assertEquals(8, nearLeft.x)
        assertEquals(25, nearLeft.pointerX) // clamped away from the rounded corner

        val nearRight = place(PageRect(360f, 300f, 400f, 330f))
        assertEquals(400 - 8 - 300, nearRight.x)

        val centred = place(PageRect(150f, 300f, 250f, 330f))
        assertEquals(200 - centred.x, centred.pointerX)
    }
}

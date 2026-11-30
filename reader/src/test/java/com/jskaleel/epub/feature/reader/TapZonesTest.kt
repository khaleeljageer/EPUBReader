package com.jskaleel.epub.feature.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class TapZonesTest {
    private val width = 1000f

    @Test
    fun `left 28 percent goes back, right 28 percent goes forward, centre toggles bars`() {
        assertEquals(TapZone.PREVIOUS, TapZones.zoneAt(0f, width, isRightToLeft = false))
        assertEquals(TapZone.PREVIOUS, TapZones.zoneAt(279f, width, isRightToLeft = false))
        assertEquals(TapZone.CENTER, TapZones.zoneAt(280f, width, isRightToLeft = false))
        assertEquals(TapZone.CENTER, TapZones.zoneAt(500f, width, isRightToLeft = false))
        assertEquals(TapZone.CENTER, TapZones.zoneAt(720f, width, isRightToLeft = false))
        assertEquals(TapZone.NEXT, TapZones.zoneAt(721f, width, isRightToLeft = false))
        assertEquals(TapZone.NEXT, TapZones.zoneAt(1000f, width, isRightToLeft = false))
    }

    @Test
    fun `right-to-left books mirror the edges`() {
        assertEquals(TapZone.NEXT, TapZones.zoneAt(100f, width, isRightToLeft = true))
        assertEquals(TapZone.PREVIOUS, TapZones.zoneAt(900f, width, isRightToLeft = true))
        assertEquals(TapZone.CENTER, TapZones.zoneAt(500f, width, isRightToLeft = true))
    }

    @Test
    fun `out-of-range taps and an unmeasured page are safe`() {
        assertEquals(TapZone.PREVIOUS, TapZones.zoneAt(-20f, width, isRightToLeft = false))
        assertEquals(TapZone.NEXT, TapZones.zoneAt(2000f, width, isRightToLeft = false))
        assertEquals(TapZone.CENTER, TapZones.zoneAt(10f, 0f, isRightToLeft = false))
    }
}

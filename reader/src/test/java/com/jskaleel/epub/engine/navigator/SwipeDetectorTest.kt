package com.jskaleel.epub.engine.navigator

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeDetectorTest {
    private val detector = SwipeDetector(touchSlop = 10f, longPressMillis = 400)

    @Test
    fun `a quick horizontal drag is a swipe, reported once`() {
        detector.onDown(500f, 800f, time = 0)
        assertFalse(detector.onMove(505f, 801f, time = 16))
        assertTrue(detector.onMove(470f, 803f, time = 32))
        assertFalse(detector.onMove(400f, 805f, time = 48))
    }

    @Test
    fun `swipes in both directions count`() {
        detector.onDown(100f, 800f, time = 0)
        assertTrue(detector.onMove(160f, 800f, time = 30))
    }

    @Test
    fun `a vertical drag is not a page swipe`() {
        detector.onDown(500f, 800f, time = 0)
        assertFalse(detector.onMove(505f, 700f, time = 30))
        assertFalse(detector.onMove(400f, 650f, time = 60))
    }

    @Test
    fun `dragging after a long press selects text instead`() {
        detector.onDown(500f, 800f, time = 0)
        assertFalse(detector.onMove(502f, 800f, time = 450))
        assertFalse(detector.onMove(600f, 800f, time = 500))
    }

    @Test
    fun `a tap is not a swipe and the next gesture starts fresh`() {
        detector.onDown(500f, 800f, time = 0)
        detector.onUp()
        assertFalse(detector.onMove(600f, 800f, time = 50))
        detector.onDown(500f, 800f, time = 1_000)
        assertTrue(detector.onMove(440f, 800f, time = 1_030))
    }
}

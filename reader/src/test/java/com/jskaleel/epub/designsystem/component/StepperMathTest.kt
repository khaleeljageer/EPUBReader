package com.jskaleel.epub.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepperMathTest {
    private val fontSize = StepperSpec(min = 14.0, max = 28.0, step = 1.0)
    private val lineHeight = StepperSpec(min = 1.2, max = 2.2, step = 0.1)
    private val letterSpacing = StepperSpec(min = -0.5, max = 2.0, step = 0.1)
    private val margins = StepperSpec(min = 12.0, max = 56.0, step = 4.0)
    private val speed = StepperSpec(min = 0.5, max = 2.0, step = 0.25)

    @Test
    fun `decimals follow the step`() {
        assertEquals(0, fontSize.decimals)
        assertEquals(1, lineHeight.decimals)
        assertEquals(2, speed.decimals)
    }

    @Test
    fun `stepping through the whole line-height range never drifts`() {
        var value = lineHeight.min
        val seen = mutableListOf(value)
        while (StepperMath.canIncrement(value, lineHeight)) {
            value = StepperMath.increment(value, lineHeight)
            seen += value
        }
        val expected = (12..22).map { it / 10.0 }
        assertEquals(expected, seen)
    }

    @Test
    fun `float noise is snapped away`() {
        assertEquals(1.6, StepperMath.snap(1.6000000001, lineHeight), 0.0)
        assertEquals(1.8, StepperMath.increment(1.7, lineHeight), 0.0)
        assertEquals(0.0, StepperMath.increment(-0.1, letterSpacing), 0.0)
    }

    @Test
    fun `values clamp at both ends`() {
        assertEquals(28.0, StepperMath.increment(28.0, fontSize), 0.0)
        assertEquals(14.0, StepperMath.decrement(14.0, fontSize), 0.0)
        assertEquals(-0.5, StepperMath.decrement(-0.5, letterSpacing), 0.0)
    }

    @Test
    fun `off-grid values snap to the nearest step from the minimum`() {
        assertEquals(24.0, StepperMath.snap(25.0, margins), 0.0)
        assertEquals(28.0, StepperMath.snap(27.0, margins), 0.0)
        assertEquals(1.25, StepperMath.increment(1.0, speed), 0.0)
    }

    @Test
    fun `buttons enable and disable at the ends`() {
        assertFalse(StepperMath.canDecrement(14.0, fontSize))
        assertTrue(StepperMath.canIncrement(14.0, fontSize))
        assertFalse(StepperMath.canIncrement(2.2, lineHeight))
        assertFalse(StepperMath.canIncrement(2.2000000001, lineHeight))
        assertTrue(StepperMath.canDecrement(2.2, lineHeight))
    }
}

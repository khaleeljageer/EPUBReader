package com.jskaleel.epub.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderSettingsTest {
    @Test
    fun `tamil raises the minimum line height and forbids negative letter spacing`() {
        val tight = ReaderSettings(lineHeight = 1.2, letterSpacingSp = -0.3)

        val tamil = tight.effectiveFor("ta")
        assertEquals(1.6, tamil.lineHeight, 0.0)
        assertEquals(0.0, tamil.letterSpacingSp, 0.0)

        val english = tight.effectiveFor("en")
        assertEquals(1.2, english.lineHeight, 0.0)
        assertEquals(-0.3, english.letterSpacingSp, 0.0)
    }

    @Test
    fun `language detection accepts region and case variants`() {
        assertTrue(ReaderSettings.isTamil("ta"))
        assertTrue(ReaderSettings.isTamil("ta-IN"))
        assertTrue(ReaderSettings.isTamil("TA"))
        assertFalse(ReaderSettings.isTamil("tam"))
        assertFalse(ReaderSettings.isTamil(null))
    }

    @Test
    fun `stepper ranges follow the language`() {
        assertEquals(1.6, ReaderSettings.Ranges.forLanguage("ta").lineHeight.min, 0.0)
        assertEquals(0.0, ReaderSettings.Ranges.forLanguage("ta").letterSpacing.min, 0.0)
        assertEquals(1.2, ReaderSettings.Ranges.forLanguage("en").lineHeight.min, 0.0)
    }

    @Test
    fun `tts settings clamp speed and pitch`() {
        val clamped = TtsSettings(speed = 3.0, pitch = 0.1).clamped()
        assertEquals(2.0, clamped.speed, 0.0)
        assertEquals(0.5, clamped.pitch, 0.0)
    }
}

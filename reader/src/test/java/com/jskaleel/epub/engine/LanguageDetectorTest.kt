package com.jskaleel.epub.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageDetectorTest {
    @Test
    fun `tamil text overrides a wrong declared language`() {
        val samples = listOf("Dheerkadharisi", "கலீல் ஜிப்ரான்", "பொது முன்னுரை", "1. தோற்றுவாய்", "2. அன்பு")
        assertEquals("ta", LanguageDetector.detect(declared = "en", samples = samples))
    }

    @Test
    fun `a matching declared language keeps its region`() {
        assertEquals("ta-IN", LanguageDetector.detect("ta-IN", listOf("தமிழ் நூல்")))
    }

    @Test
    fun `latin text keeps the declared language`() {
        assertEquals("en-GB", LanguageDetector.detect("en-GB", listOf("Pride and Prejudice", "Chapter 1")))
    }

    @Test
    fun `a few tamil words in an english book do not change it`() {
        val samples = listOf("A Grammar of the Tamil Language", "Introduction", "Chapter One", "தமிழ்")
        assertEquals("en", LanguageDetector.detect("en", samples))
    }

    @Test
    fun `no declared language and no text stays unknown`() {
        assertEquals(null, LanguageDetector.detect(null, emptyList()))
        assertEquals("ta", LanguageDetector.detect(null, listOf("திருக்குறள்")))
    }
}

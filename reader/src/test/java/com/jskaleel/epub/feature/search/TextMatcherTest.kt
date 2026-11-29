package com.jskaleel.epub.feature.search

import org.junit.Assert.assertEquals
import org.junit.Test

class TextMatcherTest {
    @Test
    fun `case is ignored`() {
        assertEquals(4, TextMatcher.indexOf("The Prophet", "prophet", ignoreDiacritics = true, wholeWord = false))
    }

    @Test
    fun `diacritics are ignored for latin text`() {
        assertEquals(0, TextMatcher.indexOf("Café society", "cafe", ignoreDiacritics = true, wholeWord = false))
        assertEquals(5, TextMatcher.indexOf("über café", "cafe", ignoreDiacritics = true, wholeWord = false))
    }

    @Test
    fun `tamil vowel signs stay significant`() {
        // கல் (stone) must not match கால் (leg).
        assertEquals(-1, TextMatcher.indexOf("கால் வலி", "கல்", ignoreDiacritics = false, wholeWord = false))
        assertEquals(0, TextMatcher.indexOf("கல் உடைந்தது", "கல்", ignoreDiacritics = false, wholeWord = false))
    }

    @Test
    fun `decomposed and composed tamil vowels match after nfc`() {
        val composed = "கொ" // கொ as one vowel sign
        val decomposed = "கொ" // the same as two signs
        assertEquals(0, TextMatcher.indexOf("${composed}ம்பு", decomposed, ignoreDiacritics = false, wholeWord = false))
    }

    @Test
    fun `whole word skips matches inside longer words`() {
        assertEquals(-1, TextMatcher.indexOf("carpet", "car", ignoreDiacritics = true, wholeWord = true))
        assertEquals(7, TextMatcher.indexOf("carpet car", "car", ignoreDiacritics = true, wholeWord = true))
    }

    @Test
    fun `blank queries never match`() {
        assertEquals(-1, TextMatcher.indexOf("text", "  ", ignoreDiacritics = true, wholeWord = false))
    }
}

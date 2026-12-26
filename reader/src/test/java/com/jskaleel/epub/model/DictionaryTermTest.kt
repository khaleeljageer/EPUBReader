package com.jskaleel.epub.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DictionaryTermTest {
    @Test
    fun `punctuation around and inside the word is dropped`() {
        assertEquals("Computer", dictionaryTerm(" “Computer,” "))
        assertEquals("well known", dictionaryTerm("well-known"))
        assertEquals("don't", dictionaryTerm("don’t"))
        assertEquals("அன்பு", dictionaryTerm("அன்பு.\n"))
        assertEquals("தமிழ்", dictionaryTerm("த\u00ADமிழ்"))
    }

    @Test
    fun `short phrases are looked up, passages are not`() {
        assertEquals("good morning", dictionaryTerm("good\n morning"))
        assertNull(dictionaryTerm("one two three four"))
    }

    @Test
    fun `text without letters is not looked up`() {
        assertNull(dictionaryTerm("1947"))
        assertNull(dictionaryTerm("…"))
    }
}

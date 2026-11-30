package com.jskaleel.epub.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterIndexTest {
    @Test
    fun `one entry per file maps each file to its entry`() {
        val toc = listOf(0, 1, 2)
        assertEquals(0, chapterIndexFor(toc, 0))
        assertEquals(1, chapterIndexFor(toc, 1))
        assertEquals(2, chapterIndexFor(toc, 2))
    }

    @Test
    fun `section entries inside a chapter file don't replace the chapter`() {
        // "1: Introduction" (file 4) followed by its sections, all in file 4; then chapter 2 in file 5.
        val toc = listOf(0, 1, 4, 4, 4, 4, 5)
        assertEquals(2, chapterIndexFor(toc, 4))
        assertEquals(6, chapterIndexFor(toc, 5))
    }

    @Test
    fun `files without their own entry belong to the previous chapter`() {
        val toc = listOf(0, 3, 3)
        assertEquals(1, chapterIndexFor(toc, 5))
        assertEquals(0, chapterIndexFor(toc, 2))
    }

    @Test
    fun `before the first entry there is no chapter`() {
        assertNull(chapterIndexFor(listOf(2, 3), 1))
        assertNull(chapterIndexFor(listOf(null, null), 0))
    }

    @Test
    fun `entries outside the reading order are skipped`() {
        assertEquals(1, chapterIndexFor(listOf(null, 0, null, 1), 0))
        assertEquals(3, chapterIndexFor(listOf(null, 0, null, 1), 1))
    }
}

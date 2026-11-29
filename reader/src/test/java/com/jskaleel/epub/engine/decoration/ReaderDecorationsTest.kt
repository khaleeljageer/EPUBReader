package com.jskaleel.epub.engine.decoration

import androidx.compose.ui.graphics.Color
import com.jskaleel.epub.model.Highlight
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.testing.locationJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReaderDecorationsTest {
    private fun highlight(id: Long, note: String?) = Highlight(
        id = id,
        bookId = "b",
        location = locationJson(highlight = "text"),
        color = HighlightColor.YELLOW,
        text = "text",
        note = note,
        chapterTitle = null,
        progression = 0.1,
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun `colours become css rgba`() {
        assertEquals("rgba(255, 208, 0, 0.42)", Color(255, 208, 0).copy(alpha = 0.42f).toCss())
        assertEquals("rgba(36, 87, 197, 1.0)", Color(0xFF2457C5).toCss())
    }

    @Test
    fun `only highlights with a note get a marker, and both map back to the highlight`() {
        val decorations = ReaderDecorations.decorationsFor(
            listOf(highlight(1, note = null), highlight(2, note = "a note")),
            isDarkTheme = false,
            accent = Color(0xFF2457C5),
        )
        assertEquals(listOf("hl-1", "hl-2", "note-2"), decorations.map { it.id })
        assertEquals(HighlightFillStyle("rgba(255, 208, 0, 0.42)"), decorations[0].style)
        assertEquals(2L, ReaderDecorations.highlightIdOf("note-2"))
        assertEquals(1L, ReaderDecorations.highlightIdOf("hl-1"))
        assertNull(ReaderDecorations.highlightIdOf("search-3"))
    }

    @Test
    fun `dark themes use the dark fill`() {
        val decoration = ReaderDecorations.decorationsFor(listOf(highlight(1, null)), true, Color.White).single()
        assertEquals(HighlightFillStyle("rgba(255, 208, 0, 0.28)"), decoration.style)
    }
}

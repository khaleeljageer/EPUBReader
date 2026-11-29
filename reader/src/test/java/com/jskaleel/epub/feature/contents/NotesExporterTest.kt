package com.jskaleel.epub.feature.contents

import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.Highlight
import com.jskaleel.epub.model.HighlightColor
import org.junit.Assert.assertEquals
import org.junit.Test

class NotesExporterTest {
    private val labels = NotesExporter.Labels(note = "Note", page = { "Page $it" }, untitledChapter = "Highlights")

    private fun highlight(text: String, chapter: String?, note: String? = null) = Highlight(
        bookId = "b",
        location = BookLocation("{}"),
        color = HighlightColor.YELLOW,
        text = text,
        note = note,
        chapterTitle = chapter,
        progression = 0.0,
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun `groups by chapter with quotes, notes and pages`() {
        val markdown = NotesExporter.toMarkdown(
            title = "தீர்க்கதரிசி",
            author = "கலீல் ஜிப்ரான்",
            highlights = listOf(
                highlight("அன்பு", "2. அன்பு", note = "nice") to 15,
                highlight("line one\nline two", "2. அன்பு") to 16,
                highlight("loose", null) to null,
            ),
            labels = labels,
        )
        val expected = """
            # தீர்க்கதரிசி

            _கலீல் ஜிப்ரான்_

            ## 2. அன்பு

            > அன்பு

            **Note:** nice

            _Page 15_

            > line one
            > line two

            _Page 16_

            ## Highlights

            > loose

        """.trimIndent()
        assertEquals(expected, markdown)
    }
}

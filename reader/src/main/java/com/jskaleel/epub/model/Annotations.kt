package com.jskaleel.epub.model

internal data class Bookmark(
    val id: Long = 0,
    val bookId: String,
    val location: BookLocation,
    val chapterTitle: String?,
    /** Start of the page text, shown in the Bookmarks list. */
    val excerpt: String,
    /** 0.0–1.0 through the book, used to sort bookmarks in reading order. */
    val progression: Double,
    val createdAt: Long,
)

/** A highlight, optionally with a note. A note always has a highlight behind it (CLAUDE.md §6.6). */
internal data class Highlight(
    val id: Long = 0,
    val bookId: String,
    /** Includes the text before, the highlighted text and the text after. */
    val location: BookLocation,
    val color: HighlightColor,
    /** The highlighted passage, kept for lists and for searching notes & highlights. */
    val text: String,
    /** Non-blank ⇒ shown in the Notes tab. */
    val note: String?,
    val chapterTitle: String?,
    val progression: Double,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val hasNote: Boolean get() = !note.isNullOrBlank()
}

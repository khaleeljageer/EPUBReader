package com.jskaleel.epub.engine

import com.jskaleel.epub.model.Book
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.TocEntry

/** What screens need from an open book. Implemented by [OpenedBook]; faked in tests. */
internal interface ReadableBook {
    val book: Book
    val tableOfContents: List<TocEntry>

    /** Right-to-left books mirror the tap zones. */
    val isRightToLeft: Boolean

    /** Index in [tableOfContents] of the chapter containing [location], or null before the first chapter. */
    fun chapterIndexAt(location: BookLocation): Int?

    /** Total Readium positions in the book (the "page" count of the position slider). */
    suspend fun positionCount(): Int

    /** The location at [progression] (0–1) through the book, for the position slider. */
    suspend fun locationAt(progression: Double): BookLocation?

    /** The book page (Readium position, 1-based) that contains [location]. */
    suspend fun pageOf(location: BookLocation): Int?

    /** The start of book page [page] (1-based), for "Go to page…". */
    suspend fun locationOfPage(page: Int): BookLocation?

    /**
     * Starts a case-insensitive search for [query] (already NFC-normalised). Returns null when the book can't be
     * searched. Diacritics are ignored except in Tamil, where vowel signs are letters (CLAUDE.md §6.4, §11).
     */
    suspend fun search(query: String, wholeWord: Boolean): BookSearch?
}

package com.jskaleel.epub.model

/** One row of the table of contents, flattened with its nesting [level] (0 = top). */
internal data class TocEntry(
    val title: String,
    val level: Int,
    /** Null for section headers that don't point anywhere in the book. */
    val location: BookLocation?,
    /** Resource the entry points to, used to detect the current chapter. */
    val href: String?,
)

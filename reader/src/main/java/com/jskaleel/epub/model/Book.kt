package com.jskaleel.epub.model

/** A book the reader has opened. */
internal data class Book(
    val id: String,
    val title: String,
    val author: String?,
    /** Where the book was opened from (see `EpubSource`), serialised. */
    val source: String,
    val coverPath: String?,
    /** BCP-47 language from the metadata, e.g. "ta", "en". */
    val language: String?,
    val lastLocation: BookLocation?,
    /** 0.0–1.0 through the whole book. */
    val progression: Double,
    val addedAt: Long,
    val openedAt: Long?,
)

/** What the reader knows about a book when it opens it. */
internal data class BookMetadata(
    val id: String,
    val title: String,
    val author: String?,
    val source: String,
    val coverPath: String?,
    val language: String?,
)

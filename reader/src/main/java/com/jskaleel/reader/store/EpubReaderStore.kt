/*
 * Persistence seam. The library never owns a database. The host app supplies one
 * implementation (Room, DataStore, server-synced, or the bundled in-memory default).
 *
 * Locators are stored as their Readium JSON string so this interface has no Readium type
 * dependency leaking into the host's storage layer.
 */
package com.jskaleel.reader.store

import kotlinx.coroutines.flow.Flow

/** A persisted color highlight or underline over a text range. */
data class StoredHighlight(
    val id: String,
    val bookId: String,
    /** Readium Locator serialized via Locator.toJSON().toString(). */
    val locatorJson: String,
    /** ARGB color, e.g. 0xFFFFD54F. */
    val tint: Long,
    val style: Style,
    /** Plain text of the selected range, shown in the குறிப்புகள் list. */
    val quote: String,
    /** Optional attached note (the "Note" action in the selection popover). */
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    enum class Style { HIGHLIGHT, UNDERLINE }
}

/** A page/position bookmark created from the top-bar bookmark toggle. */
data class StoredBookmark(
    val id: String,
    val bookId: String,
    val locatorJson: String,
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * The only contract the host must satisfy. Keep it suspend/Flow based so any backend works.
 * Use [InMemoryReaderStore] for prototyping or a Room-backed impl in production.
 */
interface EpubReaderStore {

    /** Last reading position, so the reader resumes where the user left off. */
    suspend fun lastLocator(bookId: String): String?
    suspend fun saveLocator(bookId: String, locatorJson: String)

    fun highlights(bookId: String): Flow<List<StoredHighlight>>
    suspend fun upsertHighlight(highlight: StoredHighlight)
    suspend fun deleteHighlight(id: String)
    suspend fun highlight(id: String): StoredHighlight?

    fun bookmarks(bookId: String): Flow<List<StoredBookmark>>
    suspend fun addBookmark(bookmark: StoredBookmark)
    suspend fun deleteBookmark(id: String)

    /** Serialized reader preferences (EpubPreferences JSON) so settings persist per book/app. */
    suspend fun preferencesJson(bookId: String): String?
    suspend fun savePreferencesJson(bookId: String, json: String)
}

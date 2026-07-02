/*
 * Zero-dependency default store. Good for previews, tests, and a "just works" first run.
 * Swap for a Room-backed implementation in production (see README).
 */
package com.jskaleel.reader.store

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.concurrent.ConcurrentHashMap

class InMemoryReaderStore : EpubReaderStore {

    private val locators = ConcurrentHashMap<String, String>()
    private val prefs = ConcurrentHashMap<String, String>()
    private val highlightState = MutableStateFlow<List<StoredHighlight>>(emptyList())
    private val bookmarkState = MutableStateFlow<List<StoredBookmark>>(emptyList())

    override suspend fun lastLocator(bookId: String): String? = locators[bookId]
    override suspend fun saveLocator(bookId: String, locatorJson: String) {
        locators[bookId] = locatorJson
    }

    override fun highlights(bookId: String) =
        highlightState.map { list -> list.filter { it.bookId == bookId } }

    override suspend fun upsertHighlight(highlight: StoredHighlight) {
        highlightState.value = highlightState.value.filterNot { it.id == highlight.id } + highlight
    }

    override suspend fun deleteHighlight(id: String) {
        highlightState.value = highlightState.value.filterNot { it.id == id }
    }

    override suspend fun highlight(id: String): StoredHighlight? =
        highlightState.value.firstOrNull { it.id == id }

    override fun bookmarks(bookId: String) =
        bookmarkState.map { list -> list.filter { it.bookId == bookId } }

    override suspend fun addBookmark(bookmark: StoredBookmark) {
        bookmarkState.value = bookmarkState.value + bookmark
    }

    override suspend fun deleteBookmark(id: String) {
        bookmarkState.value = bookmarkState.value.filterNot { it.id == id }
    }

    override suspend fun preferencesJson(bookId: String): String? = prefs[bookId]
    override suspend fun savePreferencesJson(bookId: String, json: String) {
        prefs[bookId] = json
    }
}

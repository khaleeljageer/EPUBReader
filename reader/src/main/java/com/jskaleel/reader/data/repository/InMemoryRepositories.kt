/*
 * Zero-dependency implementations of all four repository interfaces. Useful for Compose
 * previews, unit tests, and as a documented "swap the Hilt binding" example — Room stays
 * the shipped production default (see di/RepositoryModule.kt).
 */
package com.jskaleel.reader.data.repository

import com.jskaleel.reader.domain.model.Bookmark
import com.jskaleel.reader.domain.model.Highlight
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.repository.BookmarkRepository
import com.jskaleel.reader.domain.repository.HighlightRepository
import com.jskaleel.reader.domain.repository.PreferencesRepository
import com.jskaleel.reader.domain.repository.ReadingPositionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

class InMemoryReadingPositionRepository : ReadingPositionRepository {
    private val state = MutableStateFlow<Map<String, String>>(emptyMap())

    override fun observeLastLocator(bookId: String) = state.map { it[bookId] }
    override suspend fun lastLocator(bookId: String): String? = state.value[bookId]
    override suspend fun saveLocator(bookId: String, locatorJson: String) {
        state.value = state.value + (bookId to locatorJson)
    }
}

class InMemoryBookmarkRepository : BookmarkRepository {
    private val state = MutableStateFlow<List<Bookmark>>(emptyList())
    private val toggleMutex = Mutex()

    override fun observeBookmarks(bookId: String) = state.map { list -> list.filter { it.bookId == bookId } }

    override suspend fun bookmarkAt(bookId: String, locatorJson: String): Bookmark? =
        state.value.firstOrNull { it.bookId == bookId && it.locatorJson == locatorJson }

    override suspend fun addBookmark(bookmark: Bookmark) {
        state.value = state.value + bookmark
    }

    override suspend fun deleteBookmark(id: String) {
        state.value = state.value.filterNot { it.id == id }
    }

    override suspend fun toggleBookmark(bookmark: Bookmark): Boolean = toggleMutex.withLock {
        val existing = bookmarkAt(bookmark.bookId, bookmark.locatorJson)
        if (existing != null) {
            deleteBookmark(existing.id)
            false
        } else {
            addBookmark(bookmark)
            true
        }
    }
}

class InMemoryHighlightRepository : HighlightRepository {
    private val state = MutableStateFlow<List<Highlight>>(emptyList())

    override fun observeHighlights(bookId: String) = state.map { list -> list.filter { it.bookId == bookId } }

    override suspend fun highlight(id: String): Highlight? = state.value.firstOrNull { it.id == id }

    override suspend fun upsertHighlight(highlight: Highlight) {
        state.value = state.value.filterNot { it.id == highlight.id } + highlight
    }

    override suspend fun deleteHighlight(id: String) {
        state.value = state.value.filterNot { it.id == id }
    }
}

class InMemoryPreferencesRepository : PreferencesRepository {
    private val store = ConcurrentHashMap<String, ReaderPreferences>()
    private val state = MutableStateFlow<Map<String, ReaderPreferences>>(emptyMap())

    override fun observePreferences(bookId: String) = state.map { it[bookId] }
    override suspend fun preferences(bookId: String): ReaderPreferences? = store[bookId]
    override suspend fun savePreferences(bookId: String, preferences: ReaderPreferences) {
        store[bookId] = preferences
        state.value = state.value + (bookId to preferences)
    }
}

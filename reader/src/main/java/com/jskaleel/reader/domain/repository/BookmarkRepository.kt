package com.jskaleel.reader.domain.repository

import com.jskaleel.reader.domain.model.Bookmark
import kotlinx.coroutines.flow.Flow

interface BookmarkRepository {

    fun observeBookmarks(bookId: String): Flow<List<Bookmark>>

    suspend fun bookmarkAt(bookId: String, locatorJson: String): Bookmark?

    suspend fun addBookmark(bookmark: Bookmark)

    suspend fun deleteBookmark(id: String)

    /**
     * Atomically adds [bookmark] if none exists at its locator yet, or removes the existing
     * one there. Returns true if a bookmark now exists, false if it was removed. Implementations
     * must guarantee the check-and-write happens without an interleaving write (e.g. via a Room
     * @Transaction), not as two separate suspend calls.
     */
    suspend fun toggleBookmark(bookmark: Bookmark): Boolean
}

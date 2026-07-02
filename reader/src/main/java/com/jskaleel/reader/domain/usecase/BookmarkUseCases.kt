package com.jskaleel.reader.domain.usecase

import com.jskaleel.reader.domain.model.Bookmark
import com.jskaleel.reader.domain.repository.BookmarkRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject

class ObserveBookmarksUseCase @Inject constructor(
    private val repository: BookmarkRepository,
) {
    operator fun invoke(bookId: String): Flow<List<Bookmark>> = repository.observeBookmarks(bookId)
}

/**
 * Adds a bookmark at [locatorJson] if none exists there yet, otherwise removes the existing
 * one. This is the single source of truth for the top-bar bookmark toggle's on/off behavior.
 *
 * The check-and-write is delegated whole to [BookmarkRepository.toggleBookmark] rather than
 * done here as two separate suspend calls (bookmarkAt then add/delete) — that sequence is a
 * race under a fast double-tap. The candidate [Bookmark] is only ever persisted if no
 * bookmark already existed at this locator; its id is discarded otherwise.
 */
class ToggleBookmarkUseCase @Inject constructor(
    private val repository: BookmarkRepository,
) {
    suspend operator fun invoke(bookId: String, locatorJson: String, label: String): Boolean {
        val candidate = Bookmark(
            id = UUID.randomUUID().toString(),
            bookId = bookId,
            locatorJson = locatorJson,
            label = label,
        )
        return repository.toggleBookmark(candidate)
    }
}

class DeleteBookmarkUseCase @Inject constructor(
    private val repository: BookmarkRepository,
) {
    suspend operator fun invoke(id: String) = repository.deleteBookmark(id)
}

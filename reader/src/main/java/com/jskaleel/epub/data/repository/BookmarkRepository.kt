package com.jskaleel.epub.data.repository

import com.jskaleel.epub.data.Clock
import com.jskaleel.epub.data.db.BookmarkDao
import com.jskaleel.epub.data.db.toEntity
import com.jskaleel.epub.data.db.toModel
import com.jskaleel.epub.model.Bookmark
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal interface BookmarkRepository {
    /** Bookmarks of a book in reading order. */
    fun observe(bookId: String): Flow<List<Bookmark>>

    /** Saves [bookmark] (stamped with the current time) and returns its id. */
    suspend fun add(bookmark: Bookmark): Long

    /** Deletes a bookmark and returns it, so the caller can offer Undo through [restore]. */
    suspend fun delete(id: Long): Bookmark?

    /** Puts a deleted bookmark back with its original id. */
    suspend fun restore(bookmark: Bookmark)
}

internal class DefaultBookmarkRepository @Inject constructor(private val dao: BookmarkDao, private val clock: Clock) :
    BookmarkRepository {
    override fun observe(bookId: String): Flow<List<Bookmark>> = dao.observe(bookId).map { list ->
        list.map { it.toModel() }
    }

    override suspend fun add(bookmark: Bookmark): Long =
        dao.insert(bookmark.copy(id = 0, createdAt = clock.now()).toEntity())

    override suspend fun delete(id: Long): Bookmark? {
        val existing = dao.get(id) ?: return null
        dao.delete(id)
        return existing.toModel()
    }

    override suspend fun restore(bookmark: Bookmark) {
        dao.insert(bookmark.toEntity())
    }
}

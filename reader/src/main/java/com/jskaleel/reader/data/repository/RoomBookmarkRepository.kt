package com.jskaleel.reader.data.repository

import com.jskaleel.reader.data.db.BookmarkDao
import com.jskaleel.reader.data.db.BookmarkEntity
import com.jskaleel.reader.di.IoDispatcher
import com.jskaleel.reader.domain.model.Bookmark
import com.jskaleel.reader.domain.repository.BookmarkRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

class RoomBookmarkRepository @Inject constructor(
    private val dao: BookmarkDao,
    @IoDispatcher private val io: CoroutineDispatcher,
) : BookmarkRepository {

    override fun observeBookmarks(bookId: String): Flow<List<Bookmark>> =
        dao.observeAll(bookId).map { list -> list.map { it.toDomain() } }

    override suspend fun bookmarkAt(bookId: String, locatorJson: String): Bookmark? =
        withContext(io) { dao.findAt(bookId, locatorJson)?.toDomain() }

    override suspend fun addBookmark(bookmark: Bookmark) = withContext(io) {
        dao.insert(bookmark.toEntity())
    }

    override suspend fun deleteBookmark(id: String) = withContext(io) { dao.delete(id) }

    override suspend fun toggleBookmark(bookmark: Bookmark): Boolean =
        withContext(io) { dao.toggle(bookmark.toEntity()) }
}

private fun BookmarkEntity.toDomain() = Bookmark(
    id = id,
    bookId = bookId,
    locatorJson = locatorJson,
    label = label,
    createdAt = createdAt,
)

private fun Bookmark.toEntity() = BookmarkEntity(
    id = id,
    bookId = bookId,
    locatorJson = locatorJson,
    label = label,
    createdAt = createdAt,
)

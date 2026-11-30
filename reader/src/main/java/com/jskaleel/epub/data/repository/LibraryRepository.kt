package com.jskaleel.epub.data.repository

import androidx.room.withTransaction
import com.jskaleel.epub.data.Clock
import com.jskaleel.epub.data.db.BookEntity
import com.jskaleel.epub.data.db.EpubReaderDatabase
import com.jskaleel.epub.data.db.toModel
import com.jskaleel.epub.model.Book
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.BookMetadata
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Books the reader has opened, and where the reader left each one. */
internal interface LibraryRepository {
    fun observeBooks(): Flow<List<Book>>

    fun observeBook(id: String): Flow<Book?>

    suspend fun getBook(id: String): Book?

    /** Adds the book if new, refreshes its metadata and marks it as opened now. */
    suspend fun onBookOpened(metadata: BookMetadata): Book

    suspend fun savePosition(bookId: String, location: BookLocation, progression: Double)

    /** Deletes the book with all its bookmarks, highlights, notes and recent searches. */
    suspend fun deleteBook(id: String)
}

internal class DefaultLibraryRepository @Inject constructor(
    private val database: EpubReaderDatabase,
    private val clock: Clock,
) : LibraryRepository {
    private val dao = database.bookDao()

    override fun observeBooks(): Flow<List<Book>> = dao.observeAll().map { books -> books.map { it.toModel() } }

    override fun observeBook(id: String): Flow<Book?> = dao.observe(id).map { it?.toModel() }

    override suspend fun getBook(id: String): Book? = dao.get(id)?.toModel()

    override suspend fun onBookOpened(metadata: BookMetadata): Book = database.withTransaction {
        val now = clock.now()
        dao.insertIfAbsent(
            BookEntity(
                id = metadata.id,
                title = metadata.title,
                author = metadata.author,
                source = metadata.source,
                coverPath = metadata.coverPath,
                language = metadata.language,
                lastLocatorJson = null,
                progression = 0.0,
                addedAt = now,
                openedAt = now,
            ),
        )
        dao.updateMetadata(
            id = metadata.id,
            title = metadata.title,
            author = metadata.author,
            source = metadata.source,
            coverPath = metadata.coverPath,
            language = metadata.language,
        )
        dao.markOpened(metadata.id, now)
        checkNotNull(dao.get(metadata.id)).toModel()
    }

    override suspend fun savePosition(bookId: String, location: BookLocation, progression: Double) {
        dao.updatePosition(bookId, location.json, progression.coerceIn(0.0, 1.0))
    }

    override suspend fun deleteBook(id: String) = dao.delete(id)
}

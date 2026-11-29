package com.jskaleel.epub.data.repository

import androidx.room.withTransaction
import com.jskaleel.epub.data.Clock
import com.jskaleel.epub.data.db.EpubReaderDatabase
import com.jskaleel.epub.data.db.RecentSearchEntity
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The last [MAX_RECENT] searches per book, newest first (CLAUDE.md §6.4). */
internal interface RecentSearchRepository {
    fun observe(bookId: String): Flow<List<String>>

    /** Records [query]; a repeated query moves to the front instead of appearing twice. */
    suspend fun record(bookId: String, query: String)

    suspend fun clear(bookId: String)

    companion object {
        const val MAX_RECENT = 10
    }
}

internal class DefaultRecentSearchRepository @Inject constructor(
    private val database: EpubReaderDatabase,
    private val clock: Clock,
) : RecentSearchRepository {
    private val dao = database.recentSearchDao()

    override fun observe(bookId: String): Flow<List<String>> =
        dao.observe(bookId, RecentSearchRepository.MAX_RECENT).map { list -> list.map { it.query } }

    override suspend fun record(bookId: String, query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        database.withTransaction {
            dao.deleteQuery(bookId, trimmed)
            dao.insert(RecentSearchEntity(bookId = bookId, query = trimmed, searchedAt = clock.now()))
            dao.trim(bookId, RecentSearchRepository.MAX_RECENT)
        }
    }

    override suspend fun clear(bookId: String) = dao.clear(bookId)
}

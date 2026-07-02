package com.jskaleel.reader.data.repository

import com.jskaleel.reader.data.db.ReadingPositionDao
import com.jskaleel.reader.data.db.ReadingPositionEntity
import com.jskaleel.reader.di.IoDispatcher
import com.jskaleel.reader.domain.repository.ReadingPositionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

class RoomReadingPositionRepository @Inject constructor(
    private val dao: ReadingPositionDao,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ReadingPositionRepository {

    override fun observeLastLocator(bookId: String): Flow<String?> =
        dao.observe(bookId).map { it?.locatorJson }

    override suspend fun lastLocator(bookId: String): String? =
        withContext(io) { dao.get(bookId)?.locatorJson }

    override suspend fun saveLocator(bookId: String, locatorJson: String) = withContext(io) {
        dao.upsert(
            ReadingPositionEntity(
                bookId = bookId,
                locatorJson = locatorJson,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }
}

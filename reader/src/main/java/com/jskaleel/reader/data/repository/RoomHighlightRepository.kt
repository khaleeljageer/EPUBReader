package com.jskaleel.reader.data.repository

import com.jskaleel.reader.data.db.HighlightDao
import com.jskaleel.reader.data.db.HighlightEntity
import com.jskaleel.reader.di.IoDispatcher
import com.jskaleel.reader.domain.model.Highlight
import com.jskaleel.reader.domain.model.HighlightStyle
import com.jskaleel.reader.domain.repository.HighlightRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

class RoomHighlightRepository @Inject constructor(
    private val dao: HighlightDao,
    @IoDispatcher private val io: CoroutineDispatcher,
) : HighlightRepository {

    override fun observeHighlights(bookId: String): Flow<List<Highlight>> =
        dao.observeAll(bookId).map { list -> list.map { it.toDomain() } }

    override suspend fun highlight(id: String): Highlight? =
        withContext(io) { dao.find(id)?.toDomain() }

    override suspend fun upsertHighlight(highlight: Highlight) = withContext(io) {
        dao.upsert(highlight.toEntity())
    }

    override suspend fun deleteHighlight(id: String) = withContext(io) { dao.delete(id) }
}

private fun HighlightEntity.toDomain() = Highlight(
    id = id,
    bookId = bookId,
    locatorJson = locatorJson,
    tint = tint,
    style = runCatching { HighlightStyle.valueOf(style) }.getOrDefault(HighlightStyle.HIGHLIGHT),
    quote = quote,
    note = note,
    createdAt = createdAt,
)

private fun Highlight.toEntity() = HighlightEntity(
    id = id,
    bookId = bookId,
    locatorJson = locatorJson,
    tint = tint,
    style = style.name,
    quote = quote,
    note = note,
    createdAt = createdAt,
)

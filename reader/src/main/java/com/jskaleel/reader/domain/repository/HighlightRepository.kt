package com.jskaleel.reader.domain.repository

import com.jskaleel.reader.domain.model.Highlight
import kotlinx.coroutines.flow.Flow

interface HighlightRepository {

    fun observeHighlights(bookId: String): Flow<List<Highlight>>

    suspend fun highlight(id: String): Highlight?

    suspend fun upsertHighlight(highlight: Highlight)

    suspend fun deleteHighlight(id: String)
}

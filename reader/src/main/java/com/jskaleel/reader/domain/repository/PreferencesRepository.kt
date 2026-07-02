package com.jskaleel.reader.domain.repository

import com.jskaleel.reader.domain.model.ReaderPreferences
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {

    /** Emits null until the reader has saved preferences at least once for [bookId]. */
    fun observePreferences(bookId: String): Flow<ReaderPreferences?>

    suspend fun preferences(bookId: String): ReaderPreferences?

    suspend fun savePreferences(bookId: String, preferences: ReaderPreferences)
}

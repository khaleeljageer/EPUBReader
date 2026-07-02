package com.jskaleel.reader.data.repository

import com.jskaleel.reader.api.ReaderFontFamily
import com.jskaleel.reader.api.ReaderLineHeight
import com.jskaleel.reader.api.ReaderMargin
import com.jskaleel.reader.api.ReaderTextAlign
import com.jskaleel.reader.api.ReaderTheme
import com.jskaleel.reader.data.db.PreferencesDao
import com.jskaleel.reader.data.db.PreferencesEntity
import com.jskaleel.reader.di.IoDispatcher
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.repository.PreferencesRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

class RoomPreferencesRepository @Inject constructor(
    private val dao: PreferencesDao,
    @IoDispatcher private val io: CoroutineDispatcher,
) : PreferencesRepository {

    override fun observePreferences(bookId: String): Flow<ReaderPreferences?> =
        dao.observe(bookId).map { it?.toDomain() }

    override suspend fun preferences(bookId: String): ReaderPreferences? =
        withContext(io) { dao.get(bookId)?.toDomain() }

    override suspend fun savePreferences(bookId: String, preferences: ReaderPreferences) =
        withContext(io) {
            dao.upsert(preferences.toEntity(bookId))
        }
}

/**
 * Enum columns are parsed defensively: a value written by a future app version that this
 * build doesn't recognize falls back to the corresponding default rather than crashing.
 */
private fun PreferencesEntity.toDomain() = ReaderPreferences(
    theme = enumOrDefault(theme, ReaderTheme.LIGHT),
    fontFamily = enumOrDefault(fontFamily, ReaderFontFamily.ORIGINAL),
    fontSizePt = fontSizePt.coerceIn(ReaderPreferences.FONT_SIZE_MIN, ReaderPreferences.FONT_SIZE_MAX),
    lineHeight = enumOrDefault(lineHeight, ReaderLineHeight.NORMAL),
    textAlign = enumOrDefault(textAlign, ReaderTextAlign.JUSTIFY),
    margin = enumOrDefault(margin, ReaderMargin.MEDIUM),
)

private fun ReaderPreferences.toEntity(bookId: String) = PreferencesEntity(
    bookId = bookId,
    theme = theme.name,
    fontFamily = fontFamily.name,
    fontSizePt = fontSizePt,
    lineHeight = lineHeight.name,
    textAlign = textAlign.name,
    margin = margin.name,
    updatedAt = System.currentTimeMillis(),
)

private inline fun <reified E : Enum<E>> enumOrDefault(name: String, default: E): E =
    runCatching { enumValueOf<E>(name) }.getOrDefault(default)

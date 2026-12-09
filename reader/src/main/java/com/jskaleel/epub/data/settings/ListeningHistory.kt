package com.jskaleel.epub.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.jskaleel.epub.data.di.ReaderSettingsStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

/** The book read aloud last, so "play" on a car or headset can resume it after a restart. */
@Singleton
internal class ListeningHistory @Inject constructor(
    @param:ReaderSettingsStore private val dataStore: DataStore<Preferences>,
) {
    suspend fun lastBookId(): String? =
        dataStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.first()[LAST_BOOK]

    suspend fun setLastBookId(bookId: String) {
        try {
            dataStore.edit { it[LAST_BOOK] = bookId }
        } catch (_: IOException) {
            // Losing this only means "play" after a restart doesn't resume; never stop the voice for it.
        }
    }

    private companion object {
        val LAST_BOOK = stringPreferencesKey("last_listened_book_id")
    }
}

package com.jskaleel.reader.domain.usecase

import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Observes preferences for [bookId], falling back to [fallback] (defaulting to
 * [ReaderPreferences.default]) until something has been saved for this book. The reader
 * passes the launch-time [com.jskaleel.reader.api.EpubReaderConfig]'s values here so a book's
 * very first open honors the host's configured defaults rather than the library's generic ones.
 */
class ObservePreferencesUseCase @Inject constructor(
    private val repository: PreferencesRepository,
) {
    operator fun invoke(
        bookId: String,
        fallback: ReaderPreferences = ReaderPreferences.default(),
    ): Flow<ReaderPreferences> = repository.observePreferences(bookId).map { it ?: fallback }
}

class GetPreferencesUseCase @Inject constructor(
    private val repository: PreferencesRepository,
) {
    suspend operator fun invoke(
        bookId: String,
        fallback: ReaderPreferences = ReaderPreferences.default(),
    ): ReaderPreferences = repository.preferences(bookId) ?: fallback
}

/** Persists a change made on the காட்சி (Display) sheet so it survives across sessions, per book. */
class SavePreferencesUseCase @Inject constructor(
    private val repository: PreferencesRepository,
) {
    suspend operator fun invoke(bookId: String, preferences: ReaderPreferences) =
        repository.savePreferences(bookId, preferences)
}

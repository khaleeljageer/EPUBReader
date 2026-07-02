package com.jskaleel.reader.domain.usecase

import com.jskaleel.reader.domain.repository.ReadingPositionRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Reads the last saved locator so the reader can resume at the exact word. */
class GetLastReadingPositionUseCase @Inject constructor(
    private val repository: ReadingPositionRepository,
) {
    suspend operator fun invoke(bookId: String): String? = repository.lastLocator(bookId)
}

/** Observes the last saved locator, e.g. for a "Continue reading" affordance elsewhere in the host app. */
class ObserveReadingPositionUseCase @Inject constructor(
    private val repository: ReadingPositionRepository,
) {
    operator fun invoke(bookId: String): Flow<String?> = repository.observeLastLocator(bookId)
}

/** Persists the current locator on every navigator position change. */
class SaveReadingPositionUseCase @Inject constructor(
    private val repository: ReadingPositionRepository,
) {
    suspend operator fun invoke(bookId: String, locatorJson: String) =
        repository.saveLocator(bookId, locatorJson)
}

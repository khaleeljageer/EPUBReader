/*
 * Interface Segregation: a consumer that only needs "where did they leave off" (e.g. a
 * library-shelf screen showing progress) depends on this alone, not the whole storage surface.
 */
package com.jskaleel.reader.domain.repository

import kotlinx.coroutines.flow.Flow

interface ReadingPositionRepository {

    /** Emits the last saved locator JSON for [bookId], or null before any position exists. */
    fun observeLastLocator(bookId: String): Flow<String?>

    suspend fun lastLocator(bookId: String): String?

    suspend fun saveLocator(bookId: String, locatorJson: String)
}

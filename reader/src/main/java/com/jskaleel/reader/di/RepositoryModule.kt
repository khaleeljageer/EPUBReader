/*
 * The Liskov/DIP seam: every use case depends on the domain repository interface, never on
 * Room. Swapping persistence (e.g. a sync-backed store) is a one-file change here — nothing
 * in domain/ or presentation/ is touched.
 */
package com.jskaleel.reader.di

import com.jskaleel.reader.data.repository.RoomBookmarkRepository
import com.jskaleel.reader.data.repository.RoomHighlightRepository
import com.jskaleel.reader.data.repository.RoomPreferencesRepository
import com.jskaleel.reader.data.repository.RoomReadingPositionRepository
import com.jskaleel.reader.domain.repository.BookmarkRepository
import com.jskaleel.reader.domain.repository.HighlightRepository
import com.jskaleel.reader.domain.repository.PreferencesRepository
import com.jskaleel.reader.domain.repository.ReadingPositionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindReadingPositionRepository(
        impl: RoomReadingPositionRepository,
    ): ReadingPositionRepository

    @Binds
    @Singleton
    abstract fun bindBookmarkRepository(
        impl: RoomBookmarkRepository,
    ): BookmarkRepository

    @Binds
    @Singleton
    abstract fun bindHighlightRepository(
        impl: RoomHighlightRepository,
    ): HighlightRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(
        impl: RoomPreferencesRepository,
    ): PreferencesRepository
}

package com.jskaleel.epub.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.jskaleel.epub.data.Clock
import com.jskaleel.epub.data.db.BookmarkDao
import com.jskaleel.epub.data.db.EpubReaderDatabase
import com.jskaleel.epub.data.db.HighlightDao
import com.jskaleel.epub.data.dictionary.DictionaryRepository
import com.jskaleel.epub.data.dictionary.SorkuvaiDictionaryRepository
import com.jskaleel.epub.data.repository.BookmarkRepository
import com.jskaleel.epub.data.repository.DefaultBookmarkRepository
import com.jskaleel.epub.data.repository.DefaultHighlightRepository
import com.jskaleel.epub.data.repository.DefaultLibraryRepository
import com.jskaleel.epub.data.repository.DefaultRecentSearchRepository
import com.jskaleel.epub.data.repository.HighlightRepository
import com.jskaleel.epub.data.repository.LibraryRepository
import com.jskaleel.epub.data.repository.RecentSearchRepository
import com.jskaleel.epub.data.settings.DataStoreReaderSettingsRepository
import com.jskaleel.epub.data.settings.ReaderSettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * One DataStore per process, however many DI graphs ask for it: DataStore forbids two on one file, and a host's Hilt
 * tests build a new graph for every test. Same file as before (`datastore/epub_reader_settings.preferences_pb`).
 */
private val Context.readerSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    DataStoreReaderSettingsRepository.FILE_NAME,
)

/** Qualifies the reader's own DataStore so it never collides with a host app's `DataStore<Preferences>`. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class ReaderSettingsStore

@Module
@InstallIn(SingletonComponent::class)
internal object DataProvidesModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): EpubReaderDatabase =
        Room.databaseBuilder(context, EpubReaderDatabase::class.java, EpubReaderDatabase.NAME).build()

    @Provides
    fun provideBookmarkDao(database: EpubReaderDatabase): BookmarkDao = database.bookmarkDao()

    @Provides
    fun provideHighlightDao(database: EpubReaderDatabase): HighlightDao = database.highlightDao()

    @Provides
    @Singleton
    @ReaderSettingsStore
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.applicationContext.readerSettingsDataStore

    @Provides
    fun provideClock(): Clock = Clock.System

    @Provides
    @Singleton
    fun provideSettingsRepository(@ReaderSettingsStore dataStore: DataStore<Preferences>): ReaderSettingsRepository =
        DataStoreReaderSettingsRepository(dataStore)
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataBindsModule {
    @Binds
    abstract fun bindLibraryRepository(impl: DefaultLibraryRepository): LibraryRepository

    @Binds
    abstract fun bindBookmarkRepository(impl: DefaultBookmarkRepository): BookmarkRepository

    @Binds
    abstract fun bindHighlightRepository(impl: DefaultHighlightRepository): HighlightRepository

    @Binds
    abstract fun bindRecentSearchRepository(impl: DefaultRecentSearchRepository): RecentSearchRepository

    @Binds
    abstract fun bindDictionaryRepository(impl: SorkuvaiDictionaryRepository): DictionaryRepository
}

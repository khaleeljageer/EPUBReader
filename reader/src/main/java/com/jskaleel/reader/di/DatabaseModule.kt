package com.jskaleel.reader.di

import android.content.Context
import androidx.room.Room
import com.jskaleel.reader.data.db.BookmarkDao
import com.jskaleel.reader.data.db.HighlightDao
import com.jskaleel.reader.data.db.PreferencesDao
import com.jskaleel.reader.data.db.ReaderDatabase
import com.jskaleel.reader.data.db.ReadingPositionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideReaderDatabase(@ApplicationContext context: Context): ReaderDatabase =
        Room.databaseBuilder(context, ReaderDatabase::class.java, ReaderDatabase.DATABASE_NAME)
            .addMigrations(*ReaderDatabase.MIGRATIONS)
            .build()

    @Provides
    fun provideReadingPositionDao(db: ReaderDatabase): ReadingPositionDao = db.readingPositionDao()

    @Provides
    fun provideBookmarkDao(db: ReaderDatabase): BookmarkDao = db.bookmarkDao()

    @Provides
    fun provideHighlightDao(db: ReaderDatabase): HighlightDao = db.highlightDao()

    @Provides
    fun providePreferencesDao(db: ReaderDatabase): PreferencesDao = db.preferencesDao()
}

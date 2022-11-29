package com.jskaleel.reader.data.di

import android.content.Context
import androidx.room.Room
import com.jskaleel.reader.data.db.BookDatabase
import com.jskaleel.reader.data.db.BooksDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Created by Khaleel Jageer on 28/11/22.
 */

@Module
@InstallIn(SingletonComponent::class)
class DatabaseModule {

    @Provides
    @Singleton
    fun appDataBase(@ApplicationContext context: Context): BookDatabase {
        return Room.databaseBuilder(
            context,
            BookDatabase::class.java,
            APP_DATABASE_NAME,
        ).fallbackToDestructiveMigration().build()
    }

    @Provides
    @Singleton
    fun getBooksDao(appDatabase: BookDatabase): BooksDao {
        return appDatabase.booksDao()
    }

    companion object {
        private const val APP_DATABASE_NAME = "reader-database"
    }
}
package com.jskaleel.reader.data.di

import android.content.Context
import com.jskaleel.reader.data.db.BooksDao
import com.jskaleel.reader.data.repository.BookRepository
import com.jskaleel.reader.data.repository.ReaderRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import org.readium.r2.streamer.Streamer
import org.readium.r2.streamer.server.Server
import javax.inject.Singleton

/**
 * Created by Khaleel Jageer on 28/11/22.
 */

@Module
@InstallIn(SingletonComponent::class)
class ReadiumModule {

    @Singleton
    @Provides
    fun provideStreamer(@ApplicationContext context: Context): Streamer {
        return Streamer(context)
    }

    @Singleton
    @Provides
    fun provideServer(@ApplicationContext context: Context): Server {
        return Server(8080, context = context)
    }

    @Singleton
    @Provides
    fun provideBookRepository(
        @ApplicationContext context: Context,
        server: Server,
        streamer: Streamer
    ): BookRepository {
        return BookRepository(context, server, streamer)
    }

    @Singleton
    @Provides
    fun provideReaderRepository(
        @ApplicationContext context: Context,
        server: Server,
        streamer: Streamer,
        booksDao: BooksDao
    ): ReaderRepository {
        return ReaderRepository(context, server, streamer, booksDao)
    }
}
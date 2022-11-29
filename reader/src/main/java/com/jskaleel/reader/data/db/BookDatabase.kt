package com.jskaleel.reader.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.jskaleel.reader.domain.model.Book
import com.jskaleel.reader.domain.model.Bookmark
import com.jskaleel.reader.domain.model.Highlight
import com.jskaleel.reader.domain.model.HighlightConverters

@Database(
    entities = [Book::class, Bookmark::class, Highlight::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(HighlightConverters::class)
abstract class BookDatabase : RoomDatabase() {

    abstract fun booksDao(): BooksDao
}
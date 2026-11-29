package com.jskaleel.epub.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jskaleel.epub.data.db.EpubReaderDatabase
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.BookMetadata
import com.jskaleel.epub.model.Bookmark
import com.jskaleel.epub.model.Highlight
import com.jskaleel.epub.model.HighlightColor

internal class FakeClock(var time: Long = 1_000L) : Clock {
    override fun now(): Long = time
}

internal fun inMemoryDatabase(): EpubReaderDatabase = Room
    .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), EpubReaderDatabase::class.java)
    .allowMainThreadQueries()
    .build()

internal fun metadata(id: String = "book-1", title: String = "Title") = BookMetadata(
    id = id,
    title = title,
    author = "Author",
    source = "asset:sample.epub",
    coverPath = null,
    language = "ta",
)

internal fun bookmark(bookId: String = "book-1", progression: Double = 0.5, excerpt: String = "excerpt") = Bookmark(
    bookId = bookId,
    location = BookLocation("""{"href":"ch1.xhtml","progression":$progression}"""),
    chapterTitle = "Chapter 1",
    excerpt = excerpt,
    progression = progression,
    createdAt = 5L,
)

internal fun highlight(bookId: String = "book-1", progression: Double = 0.5, note: String? = null) = Highlight(
    bookId = bookId,
    location = BookLocation("""{"href":"ch1.xhtml","text":{"highlight":"தமிழ்"}}"""),
    color = HighlightColor.YELLOW,
    text = "தமிழ்",
    note = note,
    chapterTitle = "Chapter 1",
    progression = progression,
    createdAt = 0L,
    updatedAt = 0L,
)

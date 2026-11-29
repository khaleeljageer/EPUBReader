package com.jskaleel.epub.data

import app.cash.turbine.test
import com.jskaleel.epub.data.db.EpubReaderDatabase
import com.jskaleel.epub.data.repository.DefaultBookmarkRepository
import com.jskaleel.epub.data.repository.DefaultHighlightRepository
import com.jskaleel.epub.data.repository.DefaultLibraryRepository
import com.jskaleel.epub.data.repository.DefaultRecentSearchRepository
import com.jskaleel.epub.data.repository.RecentSearchRepository
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.HighlightColor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RepositoriesTest {
    private lateinit var db: EpubReaderDatabase
    private val clock = FakeClock()
    private lateinit var library: DefaultLibraryRepository
    private lateinit var bookmarks: DefaultBookmarkRepository
    private lateinit var highlights: DefaultHighlightRepository
    private lateinit var recent: DefaultRecentSearchRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        library = DefaultLibraryRepository(db, clock)
        bookmarks = DefaultBookmarkRepository(db.bookmarkDao(), clock)
        highlights = DefaultHighlightRepository(db.highlightDao(), clock)
        recent = DefaultRecentSearchRepository(db, clock)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `reopening a book keeps its position and refreshes metadata`() = runTest {
        library.onBookOpened(metadata(title = "Old"))
        library.savePosition("book-1", BookLocation("{}"), progression = 0.4)
        clock.time = 2_000L

        val reopened = library.onBookOpened(metadata(title = "New"))

        assertEquals("New", reopened.title)
        assertEquals(BookLocation("{}"), reopened.lastLocation)
        assertEquals(0.4, reopened.progression, 0.0)
        assertEquals(1_000L, reopened.addedAt)
        assertEquals(2_000L, reopened.openedAt)
    }

    @Test
    fun `progression is clamped to 0-1`() = runTest {
        library.onBookOpened(metadata())
        library.savePosition("book-1", BookLocation("{}"), progression = 1.7)
        assertEquals(1.0, library.getBook("book-1")!!.progression, 0.0)
    }

    @Test
    fun `books are listed most recently opened first`() = runTest {
        library.onBookOpened(metadata(id = "a"))
        clock.time = 2_000L
        library.onBookOpened(metadata(id = "b"))
        assertEquals(listOf("b", "a"), library.observeBooks().first().map { it.id })
    }

    @Test
    fun `deleting a book removes its annotations`() = runTest {
        library.onBookOpened(metadata())
        bookmarks.add(bookmark())
        highlights.add(highlight(note = "note"))
        recent.record("book-1", "query")

        library.deleteBook("book-1")

        assertTrue(bookmarks.observe("book-1").first().isEmpty())
        assertTrue(highlights.observe("book-1").first().isEmpty())
        assertTrue(recent.observe("book-1").first().isEmpty())
    }

    @Test
    fun `bookmarks come back in reading order and undo restores the same bookmark`() = runTest {
        library.onBookOpened(metadata())
        val later = bookmarks.add(bookmark(progression = 0.8, excerpt = "later"))
        bookmarks.add(bookmark(progression = 0.2, excerpt = "earlier"))

        bookmarks.observe("book-1").test {
            assertEquals(listOf("earlier", "later"), awaitItem().map { it.excerpt })

            val deleted = bookmarks.delete(later)!!
            assertEquals(listOf("earlier"), awaitItem().map { it.excerpt })

            bookmarks.restore(deleted)
            val restored = awaitItem()
            assertEquals(listOf("earlier", "later"), restored.map { it.excerpt })
            assertEquals(later, restored.last().id)
        }
    }

    @Test
    fun `notes are highlights with non-blank note text`() = runTest {
        library.onBookOpened(metadata())
        val plain = highlights.add(highlight(note = "   "))
        highlights.add(highlight(note = " my note "))

        val notes = highlights.observeNotes("book-1").first()
        assertEquals(listOf("my note"), notes.map { it.note })
        assertNull(highlights.get(plain)!!.note)
        assertEquals(2, highlights.observe("book-1").first().size)
    }

    @Test
    fun `changing colour or note updates the timestamp`() = runTest {
        library.onBookOpened(metadata())
        val id = highlights.add(highlight())
        clock.time = 9_000L

        highlights.setColor(id, HighlightColor.PINK)
        highlights.setNote(id, "note")

        val updated = highlights.get(id)!!
        assertEquals(HighlightColor.PINK, updated.color)
        assertEquals("note", updated.note)
        assertEquals(1_000L, updated.createdAt)
        assertEquals(9_000L, updated.updatedAt)

        highlights.setNote(id, "")
        assertNull(highlights.get(id)!!.note)
    }

    @Test
    fun `recent searches keep the newest ten without duplicates`() = runTest {
        library.onBookOpened(metadata())
        (1..12).forEach { i ->
            clock.time = i.toLong()
            recent.record("book-1", "q$i")
        }
        clock.time = 100L
        recent.record("book-1", "  q5 ")
        recent.record("book-1", "   ")

        val list = recent.observe("book-1").first()
        assertEquals(RecentSearchRepository.MAX_RECENT, list.size)
        assertEquals("q5", list.first())
        assertEquals(1, list.count { it == "q5" })
        assertEquals(listOf("q5", "q12", "q11", "q10", "q9", "q8", "q7", "q6", "q4", "q3"), list)
    }
}

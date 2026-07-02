/*
 * Robolectric so Room runs its real SQLite in-memory on the JVM (no device needed). The point
 * of interest is toggle(): the @Transaction add-or-remove introduced in Phase 1.5.
 */
package com.jskaleel.reader.data.db

import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BookmarkDaoTest {

    private lateinit var db: ReaderDatabase
    private lateinit var dao: BookmarkDao

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, ReaderDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.bookmarkDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun entity(id: String, locator: String) = BookmarkEntity(
        id = id,
        bookId = "b1",
        locatorJson = locator,
        label = "Ch",
        createdAt = 0L,
    )

    @Test
    fun `toggle adds when nothing exists at the locator`() = runTest {
        val nowExists = dao.toggle(entity("1", "{loc}"))
        assertTrue(nowExists)
        assertEquals(1, dao.observeAll("b1").first().size)
    }

    @Test
    fun `toggle removes when one already exists at the locator`() = runTest {
        dao.toggle(entity("1", "{loc}"))
        // A second toggle with a *different id* but the same locator must still remove the first.
        val nowExists = dao.toggle(entity("2", "{loc}"))
        assertFalse(nowExists)
        assertTrue(dao.observeAll("b1").first().isEmpty())
    }

    @Test
    fun `findAt matches on book and locator`() = runTest {
        dao.insert(entity("1", "{loc}"))
        assertEquals("1", dao.findAt("b1", "{loc}")?.id)
        assertNull(dao.findAt("b1", "{other}"))
    }
}

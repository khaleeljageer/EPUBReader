package com.jskaleel.reader.domain.usecase

import com.jskaleel.reader.data.repository.InMemoryBookmarkRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkUseCasesTest {

    private val repository = InMemoryBookmarkRepository()
    private val toggle = ToggleBookmarkUseCase(repository)
    private val observe = ObserveBookmarksUseCase(repository)

    @Test
    fun `toggle adds when absent and reports added`() = runTest {
        val added = toggle(bookId = "b1", locatorJson = "{loc}", label = "Ch 1")
        assertTrue("first toggle at a locator should add", added)
        assertEquals(1, observe("b1").first().size)
    }

    @Test
    fun `toggle at the same locator removes and reports removed`() = runTest {
        toggle("b1", "{loc}", "Ch 1")
        val secondResult = toggle("b1", "{loc}", "Ch 1")
        assertFalse("second toggle at the same locator should remove", secondResult)
        assertEquals(0, observe("b1").first().size)
    }

    @Test
    fun `toggles at different locators accumulate`() = runTest {
        toggle("b1", "{loc-1}", "Ch 1")
        toggle("b1", "{loc-2}", "Ch 2")
        assertEquals(2, observe("b1").first().size)
    }

    @Test
    fun `bookmarks are scoped per book`() = runTest {
        toggle("b1", "{loc}", "Ch 1")
        toggle("b2", "{loc}", "Ch 1")
        assertEquals(1, observe("b1").first().size)
        assertEquals(1, observe("b2").first().size)
    }
}

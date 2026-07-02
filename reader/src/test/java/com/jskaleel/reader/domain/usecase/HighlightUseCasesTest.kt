package com.jskaleel.reader.domain.usecase

import com.jskaleel.reader.data.repository.InMemoryHighlightRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightUseCasesTest {

    private val repository = InMemoryHighlightRepository()
    private val add = AddHighlightUseCase(repository)
    private val recolor = RecolorHighlightUseCase(repository)
    private val updateNote = UpdateHighlightNoteUseCase(repository)
    private val remove = RemoveHighlightUseCase(repository)
    private val observe = ObserveHighlightsUseCase(repository)

    @Test
    fun `add creates a highlight with the given color and quote`() = runTest {
        val created = add(bookId = "b1", locatorJson = "{loc}", quote = "hello", tint = 0xFFFFD54F)
        val stored = observe("b1").first().single()
        assertEquals(created.id, stored.id)
        assertEquals("hello", stored.quote)
        assertEquals(0xFFFFD54F, stored.tint)
    }

    @Test
    fun `recolor changes tint in place keeping the same id and quote`() = runTest {
        val created = add("b1", "{loc}", "hello", 0xFFFFD54F)
        recolor(created.id, 0xFF64B5F6)
        val stored = observe("b1").first().single()
        assertEquals("id must be preserved across recolor", created.id, stored.id)
        assertEquals("quote must survive recolor", "hello", stored.quote)
        assertEquals(0xFF64B5F6, stored.tint)
    }

    @Test
    fun `note attaches to an existing highlight and survives a later recolor`() = runTest {
        val created = add("b1", "{loc}", "hello", 0xFFFFD54F)
        updateNote(created.id, "my note")
        recolor(created.id, 0xFF81C784)
        val stored = observe("b1").first().single()
        assertEquals("my note", stored.note)
        assertEquals(0xFF81C784, stored.tint)
    }

    @Test
    fun `clearing a note sets it back to null`() = runTest {
        val created = add("b1", "{loc}", "hello", 0xFFFFD54F)
        updateNote(created.id, "temp")
        updateNote(created.id, null)
        assertNull(observe("b1").first().single().note)
    }

    @Test
    fun `remove deletes the highlight`() = runTest {
        val created = add("b1", "{loc}", "hello", 0xFFFFD54F)
        remove(created.id)
        assertTrue(observe("b1").first().isEmpty())
    }
}

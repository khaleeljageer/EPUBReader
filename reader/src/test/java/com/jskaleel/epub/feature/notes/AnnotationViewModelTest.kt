package com.jskaleel.epub.feature.notes

import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.PageRect
import com.jskaleel.epub.model.TextSelection
import com.jskaleel.epub.testing.FakeBookmarkRepository
import com.jskaleel.epub.testing.FakeHighlightRepository
import com.jskaleel.epub.testing.FakeReaderSession
import com.jskaleel.epub.testing.MainDispatcherRule
import com.jskaleel.epub.testing.locationJson
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric because locations are parsed with org.json. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AnnotationViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val highlights = FakeHighlightRepository()
    private val bookmarks = FakeBookmarkRepository()
    private val selection = TextSelection(locationJson(highlight = "தமிழ்"), " தமிழ் ", PageRect(0f, 100f, 50f, 120f))

    private fun viewModel() = AnnotationViewModel(FakeReaderSession(), highlights, bookmarks)

    @Test
    fun `a colour dot highlights the selection and closes the bar`() = runTest(main.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onSelectionChanged(selection)
        assertTrue(vm.active.value is ActiveSelection.NewText)

        vm.applyColor(HighlightColor.BLUE)
        advanceUntilIdle()

        val saved = highlights.items.value.single()
        assertEquals(HighlightColor.BLUE, saved.color)
        assertEquals("தமிழ்", saved.text)
        assertEquals(0.3, saved.progression, 0.0)
        assertNull(vm.active.value)
    }

    @Test
    fun `tapping a highlight allows recolouring and deleting it`() = runTest(main.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onSelectionChanged(selection)
        vm.applyColor(HighlightColor.YELLOW)
        advanceUntilIdle()
        val id = highlights.items.value.single().id

        vm.onHighlightTapped(id, null)
        vm.applyColor(HighlightColor.PINK)
        advanceUntilIdle()
        assertEquals(HighlightColor.PINK, highlights.items.value.single().color)

        vm.onHighlightTapped(id, null)
        vm.deleteHighlight()
        advanceUntilIdle()
        assertTrue(highlights.items.value.isEmpty())
    }

    @Test
    fun `a note on new text creates its highlight and can bookmark the page`() = runTest(main.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onSelectionChanged(selection)
        vm.openNoteEditor()
        assertNull(vm.active.value)

        vm.updateNote { it.copy(note = "  my note ", color = HighlightColor.GREEN, alsoBookmark = true) }
        vm.saveNote()
        advanceUntilIdle()

        val saved = highlights.items.value.single()
        assertEquals("my note", saved.note)
        assertEquals(HighlightColor.GREEN, saved.color)
        assertEquals("தமிழ்", bookmarks.items.value.single().excerpt)
        assertNull(vm.noteEditor.value)
    }

    @Test
    fun `cancelling the note editor saves nothing`() = runTest(main.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onSelectionChanged(selection)
        vm.openNoteEditor()
        vm.updateNote { it.copy(note = "draft") }
        vm.cancelNote()
        advanceUntilIdle()
        assertTrue(highlights.items.value.isEmpty())
    }

    @Test
    fun `clearing the page selection hides a new-text bar but not a tapped-highlight bar`() = runTest(main.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onSelectionChanged(selection)
        vm.onSelectionChanged(null)
        assertNull(vm.active.value)

        vm.onSelectionChanged(selection)
        vm.applyColor(HighlightColor.YELLOW)
        advanceUntilIdle()
        vm.onHighlightTapped(highlights.items.value.single().id, null)
        vm.onSelectionChanged(null)
        assertTrue(vm.active.value is ActiveSelection.ExistingHighlight)

        vm.onSelectionChanged(selection.copy(text = "   "))
        assertTrue(vm.active.value is ActiveSelection.ExistingHighlight)
    }
}

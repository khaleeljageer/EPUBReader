package com.jskaleel.epub.feature.contents

import app.cash.turbine.test
import com.jskaleel.epub.model.Bookmark
import com.jskaleel.epub.model.Highlight
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.TocEntry
import com.jskaleel.epub.testing.FakeBookmarkRepository
import com.jskaleel.epub.testing.FakeHighlightRepository
import com.jskaleel.epub.testing.FakeReadableBook
import com.jskaleel.epub.testing.FakeReaderSession
import com.jskaleel.epub.testing.MainDispatcherRule
import com.jskaleel.epub.testing.locationJson
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ContentsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val bookmarks = FakeBookmarkRepository()
    private val highlights = FakeHighlightRepository()
    private val chapter2 = locationJson(href = "ch2.xhtml", position = 9)
    private val book = FakeReadableBook(
        tableOfContents = listOf(
            TocEntry("Part one", 0, null, null),
            TocEntry("Chapter 1", 1, locationJson(href = "ch1.xhtml", position = 1), "ch1.xhtml"),
            TocEntry("Chapter 2", 1, chapter2, "ch2.xhtml"),
        ),
        positions = 40,
    ).apply { pages[chapter2] = 9 }
    private val session = FakeReaderSession(book)

    private fun viewModel() = ContentsViewModel(session, bookmarks, highlights)

    private fun highlight(color: HighlightColor, note: String? = null) = Highlight(
        bookId = "book-1",
        location = locationJson(position = 5),
        color = color,
        text = "quote",
        note = note,
        chapterTitle = "Chapter 1",
        progression = 0.1,
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun `toc rows carry page numbers and section headers`() = runTest(main.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val toc = vm.uiState.value.toc
        assertEquals(listOf(null, null, 9), toc.map { it.page })
        assertEquals(0, vm.uiState.value.chapterCount) // only level-0 entries with a location count
        assertEquals(40, vm.uiState.value.pageCount)
    }

    @Test
    fun `notes tab only lists highlights with a note and the filter narrows highlights`() = runTest(main.dispatcher) {
        highlights.add(highlight(HighlightColor.YELLOW, note = "n"))
        highlights.add(highlight(HighlightColor.PINK))
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.notes.size)
        assertEquals(2, vm.uiState.value.highlights.size)
        vm.selectFilter(HighlightColor.PINK)
        advanceUntilIdle()
        assertEquals(listOf(HighlightColor.PINK), vm.uiState.value.filteredHighlights.map { it.highlight.color })
        assertEquals(5, vm.uiState.value.highlights.first().page)
    }

    @Test
    fun `deleting a bookmark can be undone`() = runTest(main.dispatcher) {
        bookmarks.add(
            Bookmark(
                bookId = "book-1",
                location = chapter2,
                chapterTitle = null,
                excerpt = "e",
                progression = 0.2,
                createdAt = 0,
            ),
        )
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.deleteBookmark(vm.uiState.value.bookmarks.single().bookmark)
            assertEquals(ContentsEffect.Deleted, awaitItem())
            advanceUntilIdle()
            assertTrue(vm.uiState.value.bookmarks.isEmpty())

            vm.undoDelete()
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.bookmarks.size)
        }
    }

    @Test
    fun `going to a page asks the reader to jump and closes contents`() = runTest(main.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        assertFalse(vm.goToPage(41))
        vm.effects.test {
            assertTrue(vm.goToPage(12))
            advanceUntilIdle()
            assertEquals(ContentsEffect.Navigated, awaitItem())
        }
        assertEquals(locationJson(position = 12), session.requestedLocations.first())
    }

    @Test
    fun `editing a note from contents updates the highlight`() = runTest(main.dispatcher) {
        highlights.add(highlight(HighlightColor.YELLOW, note = "old"))
        val vm = viewModel()
        advanceUntilIdle()
        vm.editNote(vm.uiState.value.notes.single())
        vm.updateNote { it.copy(note = "new", color = HighlightColor.BLUE) }
        vm.saveNote()
        advanceUntilIdle()
        val saved = highlights.items.value.single()
        assertEquals("new", saved.note)
        assertEquals(HighlightColor.BLUE, saved.color)
    }
}

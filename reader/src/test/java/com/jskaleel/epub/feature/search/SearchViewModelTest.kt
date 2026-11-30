package com.jskaleel.epub.feature.search

import com.jskaleel.epub.data.repository.RecentSearchRepository
import com.jskaleel.epub.engine.SearchHit
import com.jskaleel.epub.model.Highlight
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.testing.FakeHighlightRepository
import com.jskaleel.epub.testing.FakeReadableBook
import com.jskaleel.epub.testing.FakeReaderSession
import com.jskaleel.epub.testing.MainDispatcherRule
import com.jskaleel.epub.testing.locationJson
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SearchViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private class FakeRecent : RecentSearchRepository {
        val items = MutableStateFlow<List<String>>(emptyList())

        override fun observe(bookId: String) = items.map { it }

        override suspend fun record(bookId: String, query: String) {
            items.value = listOf(query) + (items.value - query)
        }

        override suspend fun clear(bookId: String) {
            items.value = emptyList()
        }
    }

    private fun hit(href: String, n: Int) =
        SearchHit(locationJson(href = href, position = n), href, "before ", "word", " after")

    private val book = FakeReadableBook(positions = 100)
    private val session = FakeReaderSession(book)
    private val highlights = FakeHighlightRepository()
    private val recent = FakeRecent()

    private fun viewModel() = SearchViewModel(session, highlights, recent)

    @Test
    fun `typing is debounced and only the last query is searched, normalised to nfc`() = runTest(main.dispatcher) {
        book.searchPages = listOf(listOf(hit("ch1.xhtml", 1)))
        val vm = viewModel()
        vm.setQuery("க")
        advanceTimeBy(100)
        vm.setQuery("கொ ")
        advanceTimeBy(301)
        advanceUntilIdle()

        assertEquals(listOf("கொ" to false), book.searchQueries)
        assertEquals(1, vm.uiState.value.results.results.size)
        assertTrue(vm.uiState.value.results.isComplete)
    }

    @Test
    fun `results are fetched lazily, more on demand`() = runTest(main.dispatcher) {
        book.searchPages = List(5) { page -> List(10) { hit("ch$page.xhtml", page * 10 + it) } }
        val vm = viewModel()
        vm.setQuery("word")
        advanceTimeBy(301)
        advanceUntilIdle()
        assertEquals(30, vm.uiState.value.results.results.size)
        assertEquals(false, vm.uiState.value.results.isComplete)

        vm.loadMore()
        advanceUntilIdle()
        assertEquals(50, vm.uiState.value.results.results.size)
        vm.loadMore()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.results.isComplete)
    }

    @Test
    fun `this chapter keeps only hits in the current resource`() = runTest(main.dispatcher) {
        book.searchPages = listOf(listOf(hit("ch1.xhtml", 1), hit("ch2.xhtml", 2), hit("ch2.xhtml", 3)))
        session.currentLocation.value = locationJson(href = "ch2.xhtml")
        val vm = viewModel()
        vm.setScope(SearchScope.CHAPTER)
        vm.setQuery("word")
        advanceTimeBy(301)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.results.results.size)
    }

    @Test
    fun `notes and highlights scope searches room, including note text`() = runTest(main.dispatcher) {
        fun highlight(text: String, note: String?) = Highlight(
            bookId = "book-1",
            location = locationJson(position = 3),
            color = HighlightColor.GREEN,
            text = text,
            note = note,
            chapterTitle = "Chapter",
            progression = 0.0,
            createdAt = 0,
            updatedAt = 0,
        )
        highlights.add(highlight("அன்பு உங்களை", null))
        highlights.add(highlight("other", "remember அன்பு"))
        highlights.add(highlight("unrelated", null))
        val vm = viewModel()
        vm.setScope(SearchScope.ANNOTATIONS)
        vm.setQuery("அன்பு")
        advanceTimeBy(301)
        advanceUntilIdle()

        val results = vm.uiState.value.results.results
        assertEquals(2, results.size)
        assertEquals(HighlightColor.GREEN, results.first().highlightColor)
        assertEquals("அன்பு", results.last().match)
    }

    @Test
    fun `opening a result marks it in the reader and remembers the query`() = runTest(main.dispatcher) {
        book.searchPages = listOf(listOf(hit("ch1.xhtml", 1)))
        val vm = viewModel()
        vm.setQuery("word")
        advanceTimeBy(301)
        advanceUntilIdle()
        vm.open(vm.uiState.value.results.results.single())
        runCurrent()
        advanceUntilIdle()

        assertEquals(locationJson(href = "ch1.xhtml", position = 1), session.searchHit.value)
        assertEquals(listOf("word"), recent.items.value)
    }
}

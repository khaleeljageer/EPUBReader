package com.jskaleel.epub.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.epub.data.repository.HighlightRepository
import com.jskaleel.epub.data.repository.RecentSearchRepository
import com.jskaleel.epub.designsystem.theme.Motion
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.engine.SearchHit
import com.jskaleel.epub.engine.info
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.session.OpenState
import com.jskaleel.epub.session.ReaderSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal enum class SearchScope { BOOK, CHAPTER, ANNOTATIONS }

internal data class SearchResult(
    val location: BookLocation,
    val chapterTitle: String?,
    val before: String,
    val match: String,
    val after: String,
    val page: Int?,
    /** Set for "Notes & highlights" results. */
    val highlightColor: HighlightColor? = null,
)

internal data class SearchResults(
    val results: List<SearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val isComplete: Boolean = true,
)

internal data class SearchUiState(
    val query: String = "",
    val scope: SearchScope = SearchScope.BOOK,
    val wholeWord: Boolean = false,
    val results: SearchResults = SearchResults(),
    val recent: List<String> = emptyList(),
) {
    val chapterCount: Int get() = results.results.map { it.chapterTitle }.distinct().size
}

private data class SearchRequest(val query: String, val scope: SearchScope, val wholeWord: Boolean)

/** Search in the book (feature 6, CLAUDE.md §6.4). */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
internal class SearchViewModel @Inject constructor(
    private val session: ReaderSession,
    private val highlightRepository: HighlightRepository,
    private val recentSearches: RecentSearchRepository,
) : ViewModel() {
    private val book: Flow<ReadableBook> =
        session.openState.mapNotNull { (it as? OpenState.Ready)?.book }.distinctUntilChanged()

    private val query = MutableStateFlow("")
    private val scope = MutableStateFlow(SearchScope.BOOK)
    private val wholeWord = MutableStateFlow(false)
    private val loadMore = Channel<Unit>(Channel.CONFLATED)

    private val results: StateFlow<SearchResults> = combine(
        query.debounce(Motion.SEARCH_DEBOUNCE_MILLIS),
        scope,
        wholeWord,
    ) { q, s, w -> SearchRequest(TextMatcher.nfc(q.trim()), s, w) }
        .distinctUntilChanged()
        .flatMapLatest { request ->
            if (request.query.isEmpty()) flowOf(SearchResults()) else search(book.first(), request)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SearchResults())

    private val recent: Flow<List<String>> = book.flatMapLatest { recentSearches.observe(it.book.id) }

    val uiState: StateFlow<SearchUiState> = combine(query, scope, wholeWord, results, recent) { q, s, w, r, recent ->
        SearchUiState(query = q, scope = s, wholeWord = w, results = r, recent = recent)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SearchUiState())

    fun setQuery(text: String) {
        query.value = text
    }

    fun setScope(value: SearchScope) {
        scope.value = value
    }

    fun toggleWholeWord() {
        wholeWord.value = !wholeWord.value
    }

    /** The list scrolled near its end: fetch the next part of the book. */
    fun loadMore() {
        loadMore.trySend(Unit)
    }

    /** The user pressed the keyboard's search key: remember the query. */
    fun submit() {
        val text = query.value.trim()
        if (text.isEmpty()) return
        viewModelScope.launch { recentSearches.record(book.first().book.id, text) }
    }

    /** Opens a result in the reader and marks it until the reader leaves that page. */
    fun open(result: SearchResult) {
        submit()
        if (result.highlightColor !=
            null
        ) {
            session.requestLocation(result.location)
        } else {
            session.showSearchHit(result.location)
        }
    }

    private fun search(book: ReadableBook, request: SearchRequest): Flow<SearchResults> = when (request.scope) {
        SearchScope.ANNOTATIONS -> channelFlow { send(searchAnnotations(book, request)) }
        SearchScope.BOOK, SearchScope.CHAPTER -> searchBook(book, request)
    }

    /** Lazily pages through Readium's results: [PAGE_SIZE] at first, more on [loadMore]. */
    private fun searchBook(book: ReadableBook, request: SearchRequest): Flow<SearchResults> = channelFlow {
        send(SearchResults(isSearching = true, isComplete = false))
        val search = book.search(request.query, request.wholeWord)
        if (search == null) {
            send(SearchResults())
            return@channelFlow
        }
        val chapterHref = if (request.scope == SearchScope.CHAPTER) {
            session.currentLocation.value?.info()?.href
        } else {
            null
        }
        val found = mutableListOf<SearchResult>()
        var done = false
        suspend fun fetchUntil(target: Int) {
            while (!done && found.size < target) {
                val hits = search.next()
                if (hits == null) {
                    done = true
                } else {
                    hits.filter { chapterHref == null || it.href == chapterHref }.mapTo(found) { it.toResult(book) }
                    send(SearchResults(found.toList(), isSearching = !done, isComplete = done))
                }
            }
            send(SearchResults(found.toList(), isSearching = false, isComplete = done))
        }
        search.use {
            fetchUntil(PAGE_SIZE)
            for (request in loadMore) {
                if (done) break
                fetchUntil(found.size + PAGE_SIZE)
            }
        }
    }

    private suspend fun searchAnnotations(book: ReadableBook, request: SearchRequest): SearchResults {
        val ignoreDiacritics = !ReaderSettings.isTamil(book.book.language)
        val results = highlightRepository.observe(book.book.id).first().mapNotNull { highlight ->
            val haystacks = listOfNotNull(highlight.text, highlight.note)
            haystacks.firstNotNullOfOrNull { text ->
                val index = TextMatcher.indexOf(text, request.query, ignoreDiacritics, request.wholeWord)
                if (index < 0) return@firstNotNullOfOrNull null
                val end = (index + request.query.length).coerceAtMost(text.length)
                SearchResult(
                    location = highlight.location,
                    chapterTitle = highlight.chapterTitle,
                    before = text.substring(0, index),
                    match = text.substring(index, end),
                    after = text.substring(end),
                    page = highlight.location.info()?.position,
                    highlightColor = highlight.color,
                )
            }
        }
        return SearchResults(results, isSearching = false, isComplete = true)
    }

    private suspend fun SearchHit.toResult(book: ReadableBook) = SearchResult(
        location = location,
        chapterTitle = book.chapterIndexAt(location)?.let {
            book.tableOfContents[it].title
        }?.takeIf { it.isNotBlank() },
        before = before,
        match = match,
        after = after,
        page = book.pageOf(location),
    )

    private companion object {
        const val PAGE_SIZE = 30
    }
}

/*
 * The reader's single source of truth. Owns:
 *  - opening the publication and building the EpubNavigatorFactory
 *  - the current locator (persisted via EpubReaderStore so reading resumes)
 *  - display settings <-> EpubPreferences
 *  - highlights / bookmarks / notes (read from the store, projected to Decorations)
 *  - in-book search
 *
 * It implements EpubNavigatorFragment.Listener so the navigator reports link/error events here.
 * The Compose UI observes [uiState] and never touches Readium types directly.
 *
 * API confirmed against readium-kotlin-toolkit 3.1.2.
 */
package com.jskaleel.reader.engine

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.reader.api.EpubReaderConfig
import com.jskaleel.reader.store.EpubReaderStore
import com.jskaleel.reader.store.StoredBookmark
import com.jskaleel.reader.store.StoredHighlight
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.search.SearchIterator
import org.readium.r2.shared.publication.services.search.search
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.data.ReadError
import org.readium.r2.shared.util.fromEpubHref
import java.util.UUID

@OptIn(ExperimentalReadiumApi::class)
class EpubReaderViewModel(
    app: Application,
    private val bookId: String,
    private val source: Uri,
    private val config: EpubReaderConfig,
    private val store: EpubReaderStore,
) : AndroidViewModel(app), EpubNavigatorFragment.Listener {

    private val services = ReadiumServices(app)
    private val opener = EpubOpener(services)

    private val _uiState = MutableStateFlow(ReaderUiState(config = config))
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    /** Available once [load] succeeds; the screen builds the navigator fragment from it. */
    var navigatorFactory: EpubNavigatorFactory? = null
        private set
    var initialLocator: Locator? = null
        private set

    private lateinit var publication: Publication
    private var searchIterator: SearchIterator? = null
    private var navigator: EpubNavigatorFragment? = null

    /** The screen calls this once the navigator fragment is committed. */
    fun bindNavigator(nav: EpubNavigatorFragment) { navigator = nav }

    fun goToLocatorJson(json: String) {
        val locator = runCatching { Locator.fromJSON(org.json.JSONObject(json)) }.getOrNull() ?: return
        navigator?.go(locator)
    }

    fun goToToc(href: String) {
        Url(href)?.let { url ->
            val link = publication.linkWithHref(url) ?: return
            val locator = publication.locatorFromLink(link) ?: return
            navigator?.go(locator)
        }
    }

    fun load() {
        viewModelScope.launch {
            when (val result = opener.open(source)) {
                is OpenResult.Failure ->
                    _uiState.value = _uiState.value.copy(error = result.message, loading = false)

                is OpenResult.Success -> {
                    publication = result.publication
                    navigatorFactory = EpubNavigatorFactory(publication)
                    initialLocator = store.lastLocator(bookId)?.let { Locator.fromJSON(org.json.JSONObject(it)) }
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        bookTitle = publication.metadata.title ?: "",
                        toc = publication.tableOfContents.map { it.toTocEntry() },
                    )
                    observeStore()
                }
            }
        }
    }

    private fun observeStore() {
        combine(
            store.highlights(bookId),
            store.bookmarks(bookId),
        ) { highlights, bookmarks ->
            _uiState.value = _uiState.value.copy(highlights = highlights, bookmarks = bookmarks)
        }.launchIn(viewModelScope)

        store.highlights(bookId)
            .onEach { applyHighlightDecorations(it) }
            .launchIn(viewModelScope)
    }

    // --- Locator / progress -------------------------------------------------

    fun onLocatorChanged(locator: Locator) {
        _uiState.value = _uiState.value.copy(currentLocator = locator)
        viewModelScope.launch { store.saveLocator(bookId, locator.toJSON().toString()) }
    }

    // --- Display settings ---------------------------------------------------

    fun updateDisplay(settings: DisplaySettings) {
        _uiState.value = _uiState.value.copy(display = settings)
        // Persisting EpubPreferences uses Readium's EpubPreferences.Companion serializer
        // (kotlinx.serialization). See README "Persisting preferences" for the one-liner.
    }

    fun currentEpubPreferences() = ReaderPreferenceMapper.toEpub(_uiState.value.display)

    // --- Bookmarks ----------------------------------------------------------

    fun toggleBookmark() {
        val locator = _uiState.value.currentLocator ?: return
        viewModelScope.launch {
            val existing = _uiState.value.bookmarks.firstOrNull {
                it.locatorJson == locator.toJSON().toString()
            }
            if (existing != null) {
                store.deleteBookmark(existing.id)
            } else {
                store.addBookmark(
                    StoredBookmark(
                        id = UUID.randomUUID().toString(),
                        bookId = bookId,
                        locatorJson = locator.toJSON().toString(),
                        label = locator.title ?: _uiState.value.bookTitle,
                    )
                )
            }
        }
    }

    // --- Highlights / notes -------------------------------------------------

    fun addHighlight(locator: Locator, tint: Long, style: StoredHighlight.Style, note: String? = null) {
        viewModelScope.launch {
            store.upsertHighlight(
                StoredHighlight(
                    id = UUID.randomUUID().toString(),
                    bookId = bookId,
                    locatorJson = locator.toJSON().toString(),
                    tint = tint,
                    style = style,
                    quote = locator.text.highlight ?: "",
                    note = note,
                )
            )
        }
    }

    fun removeHighlight(id: String) = viewModelScope.launch { store.deleteHighlight(id) }

    private fun applyHighlightDecorations(highlights: List<StoredHighlight>) {
        val decorations = highlights.mapNotNull { hl ->
            val loc = runCatching { Locator.fromJSON(org.json.JSONObject(hl.locatorJson)) }.getOrNull()
                ?: return@mapNotNull null
            Decoration(
                id = hl.id,
                locator = loc,
                style = when (hl.style) {
                    StoredHighlight.Style.HIGHLIGHT -> Decoration.Style.Highlight(tint = hl.tint.toInt())
                    StoredHighlight.Style.UNDERLINE -> Decoration.Style.Underline(tint = hl.tint.toInt())
                },
            )
        }
        _uiState.value = _uiState.value.copy(highlightDecorations = decorations)
    }

    // --- Search -------------------------------------------------------------

    fun search(query: String) {
        if (query.isBlank()) {
            clearSearch(); return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(searchQuery = query, searchResults = emptyList())
            searchIterator = publication.search(query)
            collectMoreResults()
        }
    }

    fun clearSearch() {
        viewModelScope.launch {
            searchIterator?.close(); searchIterator = null
            _uiState.value = _uiState.value.copy(searchQuery = "", searchResults = emptyList())
        }
    }

    private suspend fun collectMoreResults() {
        val iterator = searchIterator ?: return
        val page = iterator.next().getOrNull() ?: return
        val locators = page.locators
        if (locators.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(
                searchResults = _uiState.value.searchResults + locators.map { it.toSearchResult() }
            )
            collectMoreResults()
        }
    }

    // --- EpubNavigatorFragment.Listener -------------------------------------

    override fun onResourceLoadFailed(href: Url, error: ReadError) {
        _uiState.value = _uiState.value.copy(error = "A page failed to load.")
    }

    override fun onExternalLinkActivated(url: AbsoluteUrl) { /* host can open a browser */ }

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch { searchIterator?.close() }
    }
}

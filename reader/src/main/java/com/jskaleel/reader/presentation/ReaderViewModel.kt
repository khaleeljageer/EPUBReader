/*
 * The reader's single source of truth. Owns opening the publication, forwarding navigator
 * position changes into persistence, applying/persisting display preferences, and the
 * bookmark toggle — by delegating every one of those to the Phase 1/2 use cases, never by
 * touching a repository or Readium type directly.
 *
 * It NEVER holds an EpubNavigatorFragment reference. NavigatorFragmentHost commits the
 * fragment, wraps it in an EpubNavigatorControllerImpl, and hands that up as a plain
 * NavigatorController via ReaderIntent.OnNavigatorReady — this class only ever calls methods
 * on the interface. That's what makes it unit-testable with a fake NavigatorController and
 * safe across configuration changes (a Fragment reference surviving a config change is exactly
 * the leak this design avoids).
 *
 * ON SavedStateHandle: this relies on androidx.activity.ComponentActivity's default
 * ViewModelProvider.Factory populating SavedStateHandle's initial keys from
 * `activity.intent?.extras` (true since AndroidX Activity 1.7+; the catalog pins 1.11.0). That
 * means the same three extras EpubReaderContract.createIntent() writes — EXTRA_BOOK_ID,
 * EXTRA_URI, EXTRA_CONFIG — are already present here with zero extra plumbing. This is the one
 * piece of Phase 3 that could not be verified against a live build in this environment; if a
 * fresh launch ever reaches requireX() below and throws, this assumption is the first thing to
 * check on-device.
 */
package com.jskaleel.reader.presentation

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.reader.api.EpubReaderConfig
import com.jskaleel.reader.api.EpubReaderContract
import com.jskaleel.reader.domain.model.OpenPublicationResult
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.model.toReaderPreferences
import com.jskaleel.reader.domain.navigator.NavigatorController
import com.jskaleel.reader.domain.navigator.TtsController
import com.jskaleel.reader.domain.navigator.TtsControllerFactory
import com.jskaleel.reader.domain.usecase.AddHighlightUseCase
import com.jskaleel.reader.domain.usecase.DeleteBookmarkUseCase
import com.jskaleel.reader.domain.usecase.GetLastReadingPositionUseCase
import com.jskaleel.reader.domain.usecase.ObserveBookmarksUseCase
import com.jskaleel.reader.domain.usecase.ObserveHighlightsUseCase
import com.jskaleel.reader.domain.usecase.ObservePreferencesUseCase
import com.jskaleel.reader.domain.usecase.OpenPublicationUseCase
import com.jskaleel.reader.domain.usecase.RecolorHighlightUseCase
import com.jskaleel.reader.domain.usecase.RemoveHighlightUseCase
import com.jskaleel.reader.domain.usecase.SavePreferencesUseCase
import com.jskaleel.reader.domain.usecase.SaveReadingPositionUseCase
import com.jskaleel.reader.domain.usecase.ToggleBookmarkUseCase
import com.jskaleel.reader.domain.usecase.UpdateHighlightNoteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.services.search.SearchIterator
import org.readium.r2.shared.publication.services.search.search
import org.readium.r2.shared.util.Url
import javax.inject.Inject

@OptIn(ExperimentalReadiumApi::class)
@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val openPublication: OpenPublicationUseCase,
    private val getLastReadingPosition: GetLastReadingPositionUseCase,
    private val saveReadingPosition: SaveReadingPositionUseCase,
    private val observeBookmarks: ObserveBookmarksUseCase,
    private val toggleBookmarkUseCase: ToggleBookmarkUseCase,
    private val deleteBookmarkUseCase: DeleteBookmarkUseCase,
    private val observeHighlights: ObserveHighlightsUseCase,
    private val addHighlightUseCase: AddHighlightUseCase,
    private val removeHighlightUseCase: RemoveHighlightUseCase,
    private val recolorHighlightUseCase: RecolorHighlightUseCase,
    private val updateHighlightNoteUseCase: UpdateHighlightNoteUseCase,
    private val observePreferences: ObservePreferencesUseCase,
    private val savePreferences: SavePreferencesUseCase,
    private val ttsControllerFactory: TtsControllerFactory,
) : ViewModel() {

    private val bookId: String = savedStateHandle.requireString(EpubReaderContract.EXTRA_BOOK_ID)
    private val source: Uri = savedStateHandle.requireUri(EpubReaderContract.EXTRA_URI)
    private val config: EpubReaderConfig =
        savedStateHandle.get<EpubReaderConfig>(EpubReaderContract.EXTRA_CONFIG) ?: EpubReaderConfig()

    private val _state = MutableStateFlow(ReaderState(bookId = bookId, config = config))
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    private val _effects = Channel<ReaderEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    /** Set once NavigatorFragmentHost reports the fragment is live. Never a Fragment itself. */
    private var navigatorController: NavigatorController? = null

    /** Debounced so search doesn't re-run the (potentially expensive) publication scan per keystroke. */
    private val searchQueryFlow = MutableStateFlow("")
    private var searchIterator: SearchIterator? = null

    /** Created lazily the first time வாசி is started; released in onCleared. */
    private var ttsController: TtsController? = null

    init {
        observeBookmarks(bookId)
            .onEach { list -> _state.update { it.copy(bookmarks = list) } }
            .launchIn(viewModelScope)

        observeHighlights(bookId)
            .onEach { list ->
                _state.update { it.copy(highlights = list) }
                navigatorController?.applyHighlightDecorations(list)
            }
            .launchIn(viewModelScope)

        observePreferences(bookId, fallback = config.toReaderPreferences())
            .onEach { prefs ->
                _state.update { it.copy(display = prefs) }
                navigatorController?.applyPreferences(prefs)
            }
            .launchIn(viewModelScope)

        searchQueryFlow
            .debounce(SEARCH_DEBOUNCE_MS)
            .distinctUntilChanged()
            .onEach { query -> runSearch(query) }
            .launchIn(viewModelScope)

        loadPublication()
    }

    fun onIntent(intent: ReaderIntent) {
        when (intent) {
            ReaderIntent.Retry -> loadPublication()
            is ReaderIntent.OnNavigatorReady -> onNavigatorReady(intent.controller)
            is ReaderIntent.OnLocatorChanged -> onLocatorChanged(intent.locator)
            ReaderIntent.ToggleBookmark -> onToggleBookmark()
            is ReaderIntent.OnDisplayPreferencesChanged -> onDisplayPreferencesChanged(intent.preferences)
            ReaderIntent.ToggleChrome -> _state.update { it.copy(chromeVisible = !it.chromeVisible) }
            ReaderIntent.GoBackward -> onPageTurn(forward = false)
            ReaderIntent.GoForward -> onPageTurn(forward = true)
            is ReaderIntent.OpenSheet -> _state.update { it.copy(activeSheet = intent.sheet) }
            ReaderIntent.CloseSheet -> onCloseSheet()
            is ReaderIntent.OnTocEntrySelected -> onTocEntrySelected(intent.href)
            is ReaderIntent.OnSearchQueryChanged -> onSearchQueryChanged(intent.query)
            is ReaderIntent.OnSearchResultSelected -> onSearchResultSelected(intent.locatorJson)
            ReaderIntent.OnSelectionActionInvoked -> onSelectionActionInvoked()
            is ReaderIntent.OnHighlightActivated -> onHighlightActivated(intent.highlightId)
            is ReaderIntent.OnHighlightColorPicked -> onHighlightColorPicked(intent.tint)
            ReaderIntent.OnCopySelection -> onCopySelection()
            ReaderIntent.OnAddNoteRequested -> onAddNoteRequested()
            is ReaderIntent.OnNoteSaved -> onNoteSaved(intent.note)
            ReaderIntent.OnNoteEditorDismissed -> _state.update { it.copy(noteEditorHighlightId = null) }
            is ReaderIntent.OnRemoveHighlight -> onRemoveHighlight(intent.highlightId)
            ReaderIntent.OnSelectionDismissed -> onSelectionDismissed()
            is ReaderIntent.OnMarksTabChanged -> _state.update { it.copy(marksTab = intent.tab) }
            is ReaderIntent.OnBookmarkSelected -> onSearchResultSelected(intent.locatorJson)
            is ReaderIntent.OnDeleteBookmark -> viewModelScope.launch { deleteBookmarkUseCase(intent.bookmarkId) }
            ReaderIntent.StartTts -> onStartTts()
            ReaderIntent.ToggleTtsPlayback -> onToggleTtsPlayback()
            is ReaderIntent.SetTtsRate -> onSetTtsRate(intent.rate)
            ReaderIntent.StopTts -> onStopTts()
            is ReaderIntent.OnBrightnessChanged -> _state.update { it.copy(brightness = intent.value) }
            ReaderIntent.Close -> onClose()
        }
    }

    private fun loadPublication() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }

            when (val result = openPublication(source)) {
                is OpenPublicationResult.Success -> {
                    val lastLocatorJson = getLastReadingPosition(bookId)
                    val initialLocator = lastLocatorJson?.toLocatorOrNull()
                    _state.update {
                        it.copy(
                            loading = false,
                            error = null,
                            publication = result.publication,
                            bookTitle = result.publication.metadata.title.orEmpty(),
                            initialLocator = initialLocator,
                            currentLocator = initialLocator,
                            toc = result.publication.tableOfContents.toTocEntries(),
                        )
                    }
                }

                is OpenPublicationResult.Failure -> {
                    _state.update { it.copy(loading = false, publication = null, error = result.message) }
                    _effects.trySend(ReaderEffect.ShowMessage(result.message))
                }
            }
        }
    }

    private fun onNavigatorReady(controller: NavigatorController) {
        navigatorController = controller
        controller.applyPreferences(_state.value.display)
        viewModelScope.launch {
            controller.applyHighlightDecorations(_state.value.highlights)
        }
    }

    private fun onLocatorChanged(locator: Locator) {
        _state.update { it.copy(currentLocator = locator) }
        viewModelScope.launch { saveReadingPosition(bookId, locator.toLocatorJson()) }
    }

    private fun onToggleBookmark() {
        val locator = _state.value.currentLocator ?: return
        val label = locator.title.orEmpty().ifBlank { _state.value.bookTitle }
        viewModelScope.launch {
            toggleBookmarkUseCase(bookId, locator.toLocatorJson(), label)
        }
    }

    /**
     * Page-turning is driven entirely by us calling NavigatorController.goForward/goBackward
     * rather than relying on any built-in tap behavior inside the navigator's WebView — see
     * presentation/ui/TapZoneOverlay.kt for why. A `false` result means the turn wasn't
     * possible (already at the very start/end of the book), surfaced as a brief message
     * instead of silently doing nothing.
     */
    private fun onPageTurn(forward: Boolean) {
        val controller = navigatorController ?: return
        viewModelScope.launch {
            val moved = if (forward) controller.goForward() else controller.goBackward()
            if (!moved) {
                val message = if (forward) "You're at the end of the book." else "You're at the start of the book."
                _effects.send(ReaderEffect.ShowMessage(message))
            }
        }
    }

    private fun onDisplayPreferencesChanged(preferences: ReaderPreferences) {
        _state.update { it.copy(display = preferences) }
        navigatorController?.applyPreferences(preferences)
        viewModelScope.launch { savePreferences(bookId, preferences) }
    }

    /**
     * The navigator's selection menu fired "Highlight". Read the selection now (before it can
     * be cleared) and stash it so the popover can offer a color. The selection is intentionally
     * NOT yet persisted — nothing is written until the reader picks a color.
     */
    private fun onSelectionActionInvoked() {
        val controller = navigatorController ?: return
        viewModelScope.launch {
            val selection = controller.currentSelection() ?: return@launch
            _state.update { it.copy(pendingSelection = selection, activeHighlightId = null) }
        }
    }

    private fun onHighlightActivated(highlightId: String) {
        _state.update { it.copy(activeHighlightId = highlightId, pendingSelection = null) }
    }

    private fun onHighlightColorPicked(tint: Long) {
        val state = _state.value
        when {
            // New highlight from a fresh selection.
            state.pendingSelection != null -> {
                val selection = state.pendingSelection
                viewModelScope.launch {
                    addHighlightUseCase(
                        bookId = bookId,
                        locatorJson = selection.locatorJson,
                        quote = selection.quote,
                        tint = tint,
                    )
                }
                navigatorController?.clearSelection()
                _state.update { it.copy(pendingSelection = null) }
            }
            // Recolor an existing highlight in place (same id, via repository upsert).
            state.activeHighlightId != null -> {
                val id = state.activeHighlightId
                viewModelScope.launch { recolorHighlightUseCase(id, tint) }
                _state.update { it.copy(activeHighlightId = null) }
            }
        }
    }

    private fun onCopySelection() {
        val text = _state.value.pendingSelection?.quote
            ?: _state.value.highlights.firstOrNull { it.id == _state.value.activeHighlightId }?.quote
        if (!text.isNullOrBlank()) {
            _effects.trySend(ReaderEffect.CopyToClipboard(text))
        }
        navigatorController?.clearSelection()
        _state.update { it.copy(pendingSelection = null, activeHighlightId = null) }
    }

    /**
     * "Note" was tapped. A note attaches to a highlight, so if the reader is noting a fresh
     * selection we first create a default (yellow) highlight to attach it to, then open the
     * editor on that highlight's id.
     */
    private fun onAddNoteRequested() {
        val state = _state.value
        when {
            state.activeHighlightId != null -> {
                _state.update { it.copy(noteEditorHighlightId = state.activeHighlightId, activeHighlightId = null) }
            }
            state.pendingSelection != null -> {
                val selection = state.pendingSelection
                viewModelScope.launch {
                    val created = addHighlightUseCase(
                        bookId = bookId,
                        locatorJson = selection.locatorJson,
                        quote = selection.quote,
                        tint = DEFAULT_HIGHLIGHT_TINT,
                    )
                    _state.update { it.copy(pendingSelection = null, noteEditorHighlightId = created.id) }
                }
                navigatorController?.clearSelection()
            }
        }
    }

    private fun onNoteSaved(note: String) {
        val highlightId = _state.value.noteEditorHighlightId ?: return
        viewModelScope.launch {
            updateHighlightNoteUseCase(highlightId, note.ifBlank { null })
        }
        _state.update { it.copy(noteEditorHighlightId = null) }
    }

    private fun onRemoveHighlight(highlightId: String) {
        viewModelScope.launch { removeHighlightUseCase(highlightId) }
        navigatorController?.clearSelection()
        _state.update { it.copy(activeHighlightId = null, pendingSelection = null) }
    }

    private fun onSelectionDismissed() {
        navigatorController?.clearSelection()
        _state.update { it.copy(pendingSelection = null, activeHighlightId = null) }
    }

    /** Closing the Search sheet cancels any in-flight search rather than leaving it running unseen. */
    private fun onCloseSheet() {
        if (_state.value.activeSheet == ReaderSheet.SEARCH) {
            clearSearch()
        }
        _state.update { it.copy(activeSheet = null) }
    }

    private fun onTocEntrySelected(href: String) {
        val publication = _state.value.publication ?: return
        Url(href)?.let { ref ->
            val link = publication.linkWithHref(ref) ?: return
            val locator = publication.locatorFromLink(link) ?: return
            viewModelScope.launch { navigatorController?.go(locator) }
            _state.update { it.copy(activeSheet = null) }
        }
    }

    private fun onSearchQueryChanged(query: String) {
        _state.update { it.copy(searchQuery = query) }
        searchQueryFlow.value = query
    }

    private fun onSearchResultSelected(locatorJson: String) {
        val locator = locatorJson.toLocatorOrNull() ?: return
        viewModelScope.launch { navigatorController?.go(locator) }
        _state.update { it.copy(activeSheet = null) }
    }

    private fun runSearch(query: String) {
        viewModelScope.launch {
            searchIterator?.close()
            searchIterator = null

            if (query.isBlank()) {
                _state.update { it.copy(searchResults = emptyList(), isSearching = false) }
                return@launch
            }

            val publication = _state.value.publication ?: return@launch
            _state.update { it.copy(isSearching = true, searchResults = emptyList()) }

            searchIterator = publication.search(query)
            if (searchIterator == null) {
                _state.update { it.copy(isSearching = false) }
                return@launch
            }
            collectSearchResults()
        }
    }

    private suspend fun collectSearchResults() {
        val iterator = searchIterator ?: run {
            _state.update { it.copy(isSearching = false) }
            return
        }

        val page = iterator.next().getOrNull()
        val locators = page?.locators.orEmpty()

        if (locators.isEmpty()) {
            _state.update { it.copy(isSearching = false) }
            return
        }

        val updated = _state.value.searchResults + locators.map { it.toSearchResult() }
        _state.update { it.copy(searchResults = updated) }

        // Guards against paging an unbounded number of results into memory for a very large
        // book or a very common query term.
        if (updated.size < MAX_SEARCH_RESULTS) {
            collectSearchResults()
        } else {
            _state.update { it.copy(isSearching = false) }
        }
    }

    private fun clearSearch() {
        viewModelScope.launch { searchIterator?.close() }
        searchIterator = null
        searchQueryFlow.value = ""
        _state.update { it.copy(searchQuery = "", searchResults = emptyList(), isSearching = false) }
    }

    private fun onClose() {
        viewModelScope.launch {
            _effects.send(ReaderEffect.Finish(_state.value.currentLocator?.toLocatorJson()))
        }
    }

    /**
     * First tap of வாசி: lazily build the TTS controller, wire its two observable streams into
     * state + page-follow, then start reading from the current position.
     */
    private fun onStartTts() {
        val publication = _state.value.publication ?: return
        if (ttsController == null) {
            val controller = ttsControllerFactory.create(publication) ?: run {
                _effects.trySend(ReaderEffect.ShowMessage("இந்த சாதனத்தில் வாசிப்பு ஆதரிக்கப்படவில்லை."))
                return
            }
            ttsController = controller

            controller.isPlaying
                .onEach { playing -> _state.update { it.copy(ttsPlaying = playing) } }
                .launchIn(viewModelScope)

            // Page-follow: keep the visible page on whatever passage is being spoken.
            controller.speakingLocator
                .onEach { locator -> if (locator != null) navigatorController?.go(locator, animated = false) }
                .launchIn(viewModelScope)
        }

        _state.update { it.copy(ttsActive = true) }
        viewModelScope.launch { ttsController?.start(fromLocator = _state.value.currentLocator) }
    }

    private fun onToggleTtsPlayback() {
        val controller = ttsController ?: return
        if (_state.value.ttsPlaying) controller.pause() else controller.play()
    }

    private fun onSetTtsRate(rate: Float) {
        _state.update { it.copy(ttsRate = rate) }
        ttsController?.setRate(rate)
    }

    private fun onStopTts() {
        ttsController?.stop()
        _state.update { it.copy(ttsActive = false, ttsPlaying = false) }
    }

    /**
     * viewModelScope's Job is already cancelled by the time onCleared() runs — AndroidX closes
     * tagged Closeables (including the scope itself) BEFORE invoking onCleared(), not after.
     * A `viewModelScope.launch { ... }` here would create a coroutine under an already-cancelled
     * parent and never actually run its body, silently no-op'ing this cleanup. GlobalScope is a
     * deliberate, narrow exception here: there is no other live scope left to hang this
     * best-effort resource release off of at teardown. TtsController.release() closes its
     * navigator + cancels its own scope synchronously, so it doesn't need a coroutine at all.
     */
    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    override fun onCleared() {
        super.onCleared()
        ttsController?.release()
        ttsController = null
        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { searchIterator?.close() }
        }
    }

    private fun String.toLocatorOrNull(): Locator? =
        runCatching { Locator.fromJSON(JSONObject(this)) }.getOrNull()

    private fun Locator.toLocatorJson(): String = toJSON().toString()

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
        const val MAX_SEARCH_RESULTS = 500
        /** Yellow — matches HighlightSwatches.YELLOW; the default when a note is created from a raw selection. */
        const val DEFAULT_HIGHLIGHT_TINT: Long = 0xFFFFD54F
    }
}

private fun SavedStateHandle.requireString(key: String): String =
    get<String>(key) ?: error(
        "Missing required extra \"$key\". EpubReaderActivity must be launched via " +
            "EpubReaderContract (see api/EpubReaderContract.kt), which always sets it.",
    )

private fun SavedStateHandle.requireUri(key: String): Uri =
    get<Uri>(key) ?: error(
        "Missing required extra \"$key\". EpubReaderActivity must be launched via " +
            "EpubReaderContract (see api/EpubReaderContract.kt), which always sets it.",
    )

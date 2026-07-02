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
import com.jskaleel.reader.domain.usecase.GetLastReadingPositionUseCase
import com.jskaleel.reader.domain.usecase.ObserveBookmarksUseCase
import com.jskaleel.reader.domain.usecase.ObserveHighlightsUseCase
import com.jskaleel.reader.domain.usecase.ObservePreferencesUseCase
import com.jskaleel.reader.domain.usecase.OpenPublicationUseCase
import com.jskaleel.reader.domain.usecase.SavePreferencesUseCase
import com.jskaleel.reader.domain.usecase.SaveReadingPositionUseCase
import com.jskaleel.reader.domain.usecase.ToggleBookmarkUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator
import javax.inject.Inject

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val openPublication: OpenPublicationUseCase,
    private val getLastReadingPosition: GetLastReadingPositionUseCase,
    private val saveReadingPosition: SaveReadingPositionUseCase,
    private val observeBookmarks: ObserveBookmarksUseCase,
    private val toggleBookmarkUseCase: ToggleBookmarkUseCase,
    private val observeHighlights: ObserveHighlightsUseCase,
    private val observePreferences: ObservePreferencesUseCase,
    private val savePreferences: SavePreferencesUseCase,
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

    init {
        observeBookmarks(bookId)
            .onEach { list -> _state.update { it.copy(bookmarks = list) } }
            .launchIn(viewModelScope)

        observeHighlights(bookId)
            .onEach { list -> _state.update { it.copy(highlights = list) } }
            .launchIn(viewModelScope)

        observePreferences(bookId, fallback = config.toReaderPreferences())
            .onEach { prefs ->
                _state.update { it.copy(display = prefs) }
                navigatorController?.applyPreferences(prefs)
            }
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
            ReaderIntent.CloseSheet -> _state.update { it.copy(activeSheet = null) }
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

    private fun onClose() {
        viewModelScope.launch {
            _effects.send(ReaderEffect.Finish(_state.value.currentLocator?.toLocatorJson()))
        }
    }

    private fun String.toLocatorOrNull(): Locator? =
        runCatching { Locator.fromJSON(JSONObject(this)) }.getOrNull()

    private fun Locator.toLocatorJson(): String = toJSON().toString()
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

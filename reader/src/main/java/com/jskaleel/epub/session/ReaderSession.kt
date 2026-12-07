package com.jskaleel.epub.session

import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.engine.BookOpener
import com.jskaleel.epub.engine.OpenBookError
import com.jskaleel.epub.engine.OpenBookResult
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.engine.tts.ReadAloud
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.ReaderSettings
import dagger.hilt.android.ActivityRetainedLifecycle
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

internal sealed interface OpenState {
    data object Loading : OpenState

    data class Failed(val error: OpenBookError) : OpenState

    data class Ready(val book: ReadableBook) : OpenState
}

/**
 * The book open in one reader activity, shared by every screen inside it (Reader, Contents, Search, Listen).
 * Survives configuration changes and closes the book when the activity finishes for good.
 */
internal interface ReaderSession {
    val openState: StateFlow<OpenState>

    /** Where the reader is now; other screens use it to mark the current chapter or scope a search. */
    val currentLocation: StateFlow<BookLocation?>

    /** Locations other screens asked the reader to go to (a TOC entry, a search result…). */
    val requestedLocations: Flow<BookLocation>

    /** Opens the book once; later calls (e.g. after rotation) are ignored. */
    fun open(config: EpubReaderConfig)

    fun onLocationChanged(location: BookLocation)

    fun requestLocation(location: BookLocation)

    /** The search hit the reader is showing, until the reader leaves its page. */
    val searchHit: StateFlow<BookLocation?>

    /** Goes to a search result and marks it on the page. */
    fun showSearchHit(location: BookLocation)

    fun clearSearchHit()

    /**
     * Settings being edited in the Appearance sheet, shown on the page at once and before they are saved, so a
     * stepper tap repaints the page without waiting for the disk (CLAUDE.md §12: < 150 ms). Null when none.
     */
    val settingsPreview: StateFlow<ReaderSettings?>

    fun previewSettings(settings: ReaderSettings?)
}

@ActivityRetainedScoped
internal class DefaultReaderSession @Inject constructor(
    private val bookOpener: BookOpener,
    private val readAloud: ReadAloud,
    lifecycle: ActivityRetainedLifecycle,
) : ReaderSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _openState = MutableStateFlow<OpenState>(OpenState.Loading)
    override val openState: StateFlow<OpenState> = _openState.asStateFlow()

    private val _currentLocation = MutableStateFlow<BookLocation?>(null)
    override val currentLocation: StateFlow<BookLocation?> = _currentLocation.asStateFlow()

    private val navigationRequests = Channel<BookLocation>(Channel.CONFLATED)
    override val requestedLocations: Flow<BookLocation> = navigationRequests.receiveAsFlow()

    private var started = false

    init {
        lifecycle.addOnClearedListener {
            scope.cancel()
            (openState.value as? OpenState.Ready)?.book?.let { book ->
                // Read-aloud uses this publication; stop it before the book is closed.
                // A session started without the reader screen (a car) reads its own copy and keeps going.
                if (readAloud.isReading(book)) readAloud.stop()
                (book as? AutoCloseable)?.close()
            }
        }
    }

    override fun open(config: EpubReaderConfig) {
        if (started) return
        started = true
        scope.launch {
            _openState.value = when (val result = bookOpener.open(config)) {
                is OpenBookResult.Success -> OpenState.Ready(result.book)
                is OpenBookResult.Failure -> OpenState.Failed(result.error)
            }
        }
    }

    override fun onLocationChanged(location: BookLocation) {
        _currentLocation.value = location
    }

    override fun requestLocation(location: BookLocation) {
        navigationRequests.trySend(location)
    }

    private val _searchHit = MutableStateFlow<BookLocation?>(null)
    override val searchHit: StateFlow<BookLocation?> = _searchHit.asStateFlow()

    override fun showSearchHit(location: BookLocation) {
        _searchHit.value = location
        requestLocation(location)
    }

    override fun clearSearchHit() {
        _searchHit.value = null
    }

    private val _settingsPreview = MutableStateFlow<ReaderSettings?>(null)
    override val settingsPreview: StateFlow<ReaderSettings?> = _settingsPreview.asStateFlow()

    override fun previewSettings(settings: ReaderSettings?) {
        _settingsPreview.value = settings
    }
}

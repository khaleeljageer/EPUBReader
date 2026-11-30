package com.jskaleel.epub.feature.reader

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.epub.data.repository.BookmarkRepository
import com.jskaleel.epub.data.repository.LibraryRepository
import com.jskaleel.epub.data.settings.ReaderSettingsRepository
import com.jskaleel.epub.engine.LocationInfo
import com.jskaleel.epub.engine.PageMatcher
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.engine.info
import com.jskaleel.epub.engine.tts.ReadAloud
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.Bookmark
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.session.OpenState
import com.jskaleel.epub.session.ReaderSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

internal data class ReaderUiState(
    val title: String = "",
    val author: String? = null,
    val barsVisible: Boolean = true,
    /** Page inside the current chapter file (1-based), for the page counter. */
    val pageInChapter: Int? = null,
    val pagesInChapter: Int? = null,
    /** Page through the whole book (Readium position, 1-based), for the bottom bar and slider. */
    val page: Int? = null,
    val pageCount: Int? = null,
    val chapterNumber: Int? = null,
    /** Title of the current TOC entry; shown instead of the number when present. */
    val chapterTitle: String? = null,
    val progression: Double = 0.0,
    val isBookmarked: Boolean = false,
)

/** One-off navigation the screen performs on the navigator. */
internal sealed interface ReaderCommand {
    data object Next : ReaderCommand

    data object Previous : ReaderCommand

    data class GoTo(val location: BookLocation) : ReaderCommand
}

private data class ReadingPosition(
    val location: BookLocation?,
    val info: LocationInfo?,
    val progression: Double,
    val pageInResource: Int?,
    val pagesInResource: Int?,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
internal class ReaderViewModel @Inject constructor(
    private val session: ReaderSession,
    settingsRepository: ReaderSettingsRepository,
    private val bookmarks: BookmarkRepository,
    private val library: LibraryRepository,
    private val readAloud: ReadAloud,
) : ViewModel() {
    val openState: StateFlow<OpenState> = session.openState

    /**
     * Null until the stored settings are read, so the first page is laid out once with the right style. Settings
     * being edited in the Appearance sheet win over the stored ones until they are saved.
     */
    val settings: StateFlow<ReaderSettings?> =
        combine(settingsRepository.settings, session.settingsPreview) { saved, preview -> preview ?: saved }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val position = MutableStateFlow(ReadingPosition(null, null, 0.0, null, null))
    private val barsVisible = MutableStateFlow(true)
    private val commandChannel = Channel<ReaderCommand>(Channel.BUFFERED)
    val commands: Flow<ReaderCommand> = commandChannel.receiveAsFlow()

    private val readyBook: Flow<ReadableBook> =
        openState.mapNotNull { (it as? OpenState.Ready)?.book }.distinctUntilChanged()

    private val pageCount: StateFlow<Int?> =
        readyBook.map<ReadableBook, Int?> { it.positionCount() }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val bookBookmarks: StateFlow<List<Bookmark>> = readyBook
        .flatMapLatest { bookmarks.observe(it.book.id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val uiState: StateFlow<ReaderUiState> = combine(
        readyBook,
        position,
        barsVisible,
        pageCount,
        bookBookmarks,
    ) { book, pos, bars, count, marks ->
        val chapterIndex = pos.location?.let(book::chapterIndexAt)
        ReaderUiState(
            title = book.book.title,
            author = book.book.author,
            barsVisible = bars,
            pageInChapter = pos.pageInResource,
            pagesInChapter = pos.pagesInResource,
            page = pos.info?.position ?: count?.let { (pos.progression * it).roundToInt().coerceIn(1, it) },
            pageCount = count,
            chapterNumber = chapterIndex?.plus(1),
            chapterTitle = chapterIndex?.let { book.tableOfContents[it].title }?.takeIf { it.isNotBlank() },
            progression = pos.progression,
            isBookmarked = pos.info != null && marks.any { it.isOn(pos) },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ReaderUiState())

    init {
        viewModelScope.launch {
            position.mapNotNull { it.location }.distinctUntilChanged().debounce(POSITION_SAVE_DEBOUNCE_MILLIS)
                .collect { savePosition() }
        }
        viewModelScope.launch {
            session.requestedLocations.collect { commandChannel.send(ReaderCommand.GoTo(it)) }
        }
        viewModelScope.launch { followReadAloud() }
    }

    /** The sentence being read aloud in this book, marked on the page. */
    val ttsUtterance: StateFlow<BookLocation?> = combine(readyBook, readAloud.state) { book, tts ->
        tts?.takeIf { it.bookId == book.book.id }?.utteranceLocation
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The search hit to mark on the page (cleared once the reader leaves its page). */
    val searchHit: StateFlow<BookLocation?> = session.searchHit

    /** For the cold-open budget (CLAUDE.md §12: first page < 1.5 s). */
    private val createdAt = SystemClock.elapsedRealtime()
    private var firstPageAt: Long? = null

    /** Set once the reader has shown the page of the current search hit. */
    private var searchHitVisited = false

    /** Where to open: the saved position on first open. */
    fun initialLocation(book: ReadableBook): BookLocation? = position.value.location ?: book.book.lastLocation

    fun onLocationChanged(location: BookLocation, progression: Double) {
        position.update { it.copy(location = location, info = location.info(), progression = progression) }
        session.onLocationChanged(location)
        updateSearchHit()
    }

    fun onPageChanged(pageIndex: Int, pageCount: Int) {
        if (firstPageAt == null) {
            firstPageAt = SystemClock.elapsedRealtime()
            Timber.i("First page shown %d ms after the reader started", firstPageAt!! - createdAt)
        }
        position.update { it.copy(pageInResource = pageIndex + 1, pagesInResource = pageCount) }
        updateSearchHit()
    }

    /**
     * While reading aloud, turns to the page of the spoken sentence; when reading stops, stays on the last spoken
     * page (CLAUDE.md §6.7).
     */
    private suspend fun followReadAloud() {
        var lastSpoken: BookLocation? = null
        readAloud.state.collect { state ->
            val book = (openState.value as? OpenState.Ready)?.book
            val mine = state?.takeIf { book != null && it.bookId == book.book.id }
            val spoken = mine?.utteranceLocation
            if (mine == null) {
                lastSpoken?.let { commandChannel.send(ReaderCommand.GoTo(it)) }
                lastSpoken = null
                return@collect
            }
            lastSpoken = spoken ?: lastSpoken
            if (mine.isPlaying && spoken != null && !isOnCurrentPage(spoken)) {
                commandChannel.send(ReaderCommand.GoTo(spoken))
            }
        }
    }

    private fun isOnCurrentPage(location: BookLocation): Boolean {
        val target = location.info() ?: return true
        val current = position.value.info ?: return false
        return PageMatcher.isOnPage(target, current, position.value.pagesInResource)
    }

    /** Clears the search mark when the reader leaves the page it was shown on (CLAUDE.md §6.4). */
    private fun updateSearchHit() {
        val hit = session.searchHit.value?.info()
        if (hit == null) {
            searchHitVisited = false
            return
        }
        val current = position.value.info ?: return
        val onHitPage = PageMatcher.isOnPage(hit, current, position.value.pagesInResource)
        when {
            onHitPage -> searchHitVisited = true

            searchHitVisited -> {
                searchHitVisited = false
                session.clearSearchHit()
            }
        }
    }

    fun onTap(x: Float, width: Float) {
        val book = (openState.value as? OpenState.Ready)?.book ?: return
        when (TapZones.zoneAt(x, width, book.isRightToLeft)) {
            TapZone.PREVIOUS -> turnPage(ReaderCommand.Previous)
            TapZone.NEXT -> turnPage(ReaderCommand.Next)
            TapZone.CENTER -> barsVisible.update { !it }
        }
    }

    /**
     * The user started swiping a page. Turning pages means they're reading, so the bars step aside (as in most
     * reading apps); a centre tap brings them back. Jumps (slider, Contents, Search, read-aloud) keep them.
     */
    fun onPageSwipe() {
        barsVisible.value = false
    }

    private fun turnPage(command: ReaderCommand) {
        barsVisible.value = false
        commandChannel.trySend(command)
    }

    /** Adds a bookmark on the current page, or removes the ones already on it. */
    fun toggleBookmark(visibleText: String?) {
        val book = (openState.value as? OpenState.Ready)?.book ?: return
        val pos = position.value
        val location = pos.location ?: return
        viewModelScope.launch {
            val onPage = bookBookmarks.value.filter { it.isOn(pos) }
            if (onPage.isNotEmpty()) {
                onPage.forEach { bookmarks.delete(it.id) }
                return@launch
            }
            val chapterTitle = book.chapterIndexAt(location)?.let { book.tableOfContents[it].title }
            bookmarks.add(
                Bookmark(
                    bookId = book.book.id,
                    location = location,
                    chapterTitle = chapterTitle,
                    excerpt = visibleText ?: chapterTitle.orEmpty(),
                    progression = pos.progression,
                    createdAt = 0,
                ),
            )
        }
    }

    /** The position slider was released at [progression] (0–1). */
    fun scrubTo(progression: Float) {
        val book = (openState.value as? OpenState.Ready)?.book ?: return
        viewModelScope.launch {
            book.locationAt(progression.toDouble())?.let { commandChannel.send(ReaderCommand.GoTo(it)) }
        }
    }

    /** A volume key was pressed while volume-key paging is on. */
    fun onPageKey(forward: Boolean) {
        turnPage(if (forward) ReaderCommand.Next else ReaderCommand.Previous)
    }

    /** Saves the position right away (the activity is going to the background). */
    fun onStop() {
        viewModelScope.launch { savePosition() }
    }

    private suspend fun savePosition() {
        val book = readyBook.first()
        val pos = position.value
        val location = pos.location ?: return
        library.savePosition(book.book.id, location, pos.progression)
    }

    private fun Bookmark.isOn(pos: ReadingPosition): Boolean {
        val current = pos.info ?: return false
        val saved = location.info() ?: return false
        return PageMatcher.isOnPage(saved, current, pos.pagesInResource)
    }

    private companion object {
        const val POSITION_SAVE_DEBOUNCE_MILLIS = 500L
    }
}

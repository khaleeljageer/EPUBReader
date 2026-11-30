package com.jskaleel.epub.testing

import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.data.settings.ReaderSettingsRepository
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.model.Book
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.model.TocEntry
import com.jskaleel.epub.model.TtsSettings
import com.jskaleel.epub.session.OpenState
import com.jskaleel.epub.session.ReaderSession
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow

internal fun testBook(language: String? = "ta") = Book(
    id = "book-1",
    title = "Title",
    author = "Author",
    source = "asset:book.epub",
    coverPath = null,
    language = language,
    lastLocation = null,
    progression = 0.0,
    addedAt = 0,
    openedAt = 0,
)

internal class FakeReadableBook(
    override val book: Book = testBook(),
    override val tableOfContents: List<TocEntry> = emptyList(),
    override val isRightToLeft: Boolean = false,
    private val positions: Int = 100,
) : ReadableBook {
    override fun chapterIndexAt(location: BookLocation): Int? = null

    override suspend fun positionCount(): Int = positions

    override suspend fun locationAt(progression: Double): BookLocation? = BookLocation("""{"p":$progression}""")

    override suspend fun pageOf(location: BookLocation): Int? = pages[location]

    override suspend fun locationOfPage(page: Int): BookLocation? =
        if (page in 1..positions) locationJson(position = page) else null

    /** Page numbers the fake reports for given locations. */
    val pages = mutableMapOf<BookLocation, Int>()

    /** Hits the fake search returns, one list per call to next(). */
    var searchPages: List<List<com.jskaleel.epub.engine.SearchHit>> = emptyList()
    val searchQueries = mutableListOf<Pair<String, Boolean>>()

    override suspend fun search(query: String, wholeWord: Boolean): com.jskaleel.epub.engine.BookSearch {
        searchQueries += query to wholeWord
        val remaining = ArrayDeque(searchPages)
        return object : com.jskaleel.epub.engine.BookSearch {
            override suspend fun next() = remaining.removeFirstOrNull()

            override fun close() = Unit
        }
    }
}

internal class FakeReaderSession(book: ReadableBook? = FakeReadableBook()) : ReaderSession {
    override val openState = MutableStateFlow<OpenState>(book?.let { OpenState.Ready(it) } ?: OpenState.Loading)
    override val currentLocation = MutableStateFlow<BookLocation?>(null)
    private val requests = Channel<BookLocation>(Channel.UNLIMITED)
    override val requestedLocations: Flow<BookLocation> = requests.receiveAsFlow()

    override fun open(config: EpubReaderConfig) = Unit

    override fun onLocationChanged(location: BookLocation) {
        currentLocation.value = location
    }

    override fun requestLocation(location: BookLocation) {
        requests.trySend(location)
    }

    override val searchHit = MutableStateFlow<BookLocation?>(null)

    override fun showSearchHit(location: BookLocation) {
        searchHit.value = location
        requestLocation(location)
    }

    override fun clearSearchHit() {
        searchHit.value = null
    }

    override val settingsPreview = MutableStateFlow<ReaderSettings?>(null)

    override fun previewSettings(settings: ReaderSettings?) {
        settingsPreview.value = settings
    }
}

internal class FakeSettingsRepository(initial: ReaderSettings = ReaderSettings.DEFAULT) : ReaderSettingsRepository {
    val state = MutableStateFlow(initial)
    var writes = 0
    private val tts = MutableStateFlow<Map<String, TtsSettings>>(emptyMap())

    override val settings: StateFlow<ReaderSettings> = state

    override suspend fun update(transform: (ReaderSettings) -> ReaderSettings) {
        writes++
        state.value = transform(state.value).clamped()
    }

    override suspend fun reset() {
        state.value = ReaderSettings.DEFAULT.copy(volumeKeysTurnPages = state.value.volumeKeysTurnPages)
    }

    override fun ttsSettings(language: String): Flow<TtsSettings> = tts.map { it[language] ?: TtsSettings.DEFAULT }

    override suspend fun updateTts(language: String, transform: (TtsSettings) -> TtsSettings) {
        tts.value = tts.value + (language to transform(tts.value[language] ?: TtsSettings.DEFAULT))
    }
}

/** A Readium locator as the engine stores it. */
internal fun locationJson(
    href: String = "ch1.xhtml",
    progression: Double = 0.5,
    totalProgression: Double = 0.3,
    position: Int = 7,
    highlight: String? = null,
): BookLocation {
    val text = if (highlight == null) "" else ""","text":{"highlight":"$highlight"}"""
    val locations = """"progression":$progression,"totalProgression":$totalProgression,"position":$position"""
    return BookLocation("""{"href":"$href","type":"application/xhtml+xml","locations":{$locations}$text}""")
}

internal class FakeHighlightRepository : com.jskaleel.epub.data.repository.HighlightRepository {
    val items = MutableStateFlow<List<com.jskaleel.epub.model.Highlight>>(emptyList())
    private var nextId = 1L

    override fun observe(bookId: String) = items.map { list -> list.filter { it.bookId == bookId } }

    override fun observeNotes(bookId: String) = items.map { list -> list.filter { it.bookId == bookId && it.hasNote } }

    override suspend fun get(id: Long) = items.value.firstOrNull { it.id == id }

    override suspend fun add(highlight: com.jskaleel.epub.model.Highlight): Long {
        val id = nextId++
        items.value = items.value + highlight.copy(id = id, note = highlight.note?.trim()?.ifEmpty { null })
        return id
    }

    override suspend fun setColor(id: Long, color: com.jskaleel.epub.model.HighlightColor) {
        items.value = items.value.map { if (it.id == id) it.copy(color = color) else it }
    }

    override suspend fun setNote(id: Long, note: String?) {
        items.value = items.value.map { if (it.id == id) it.copy(note = note?.trim()?.ifEmpty { null }) else it }
    }

    override suspend fun delete(id: Long): com.jskaleel.epub.model.Highlight? {
        val existing = get(id) ?: return null
        items.value = items.value - existing
        return existing
    }

    override suspend fun restore(highlight: com.jskaleel.epub.model.Highlight) {
        items.value = items.value + highlight
    }
}

internal class FakeBookmarkRepository : com.jskaleel.epub.data.repository.BookmarkRepository {
    val items = MutableStateFlow<List<com.jskaleel.epub.model.Bookmark>>(emptyList())
    private var nextId = 1L

    override fun observe(bookId: String) = items.map { list -> list.filter { it.bookId == bookId } }

    override suspend fun add(bookmark: com.jskaleel.epub.model.Bookmark): Long {
        val id = nextId++
        items.value = items.value + bookmark.copy(id = id)
        return id
    }

    override suspend fun delete(id: Long): com.jskaleel.epub.model.Bookmark? {
        val existing = items.value.firstOrNull { it.id == id } ?: return null
        items.value = items.value - existing
        return existing
    }

    override suspend fun restore(bookmark: com.jskaleel.epub.model.Bookmark) {
        items.value = items.value + bookmark
    }
}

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

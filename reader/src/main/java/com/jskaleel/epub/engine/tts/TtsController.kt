package com.jskaleel.epub.engine.tts

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.media3.common.Player
import com.jskaleel.epub.data.repository.LibraryRepository
import com.jskaleel.epub.data.settings.ListeningHistory
import com.jskaleel.epub.engine.OpenedBook
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.engine.info
import com.jskaleel.epub.engine.toBookLocation
import com.jskaleel.epub.engine.toLocator
import com.jskaleel.epub.engine.tts.indic.IndicTtsEngine
import com.jskaleel.epub.engine.tts.indic.IndicTtsEngineProvider
import com.jskaleel.epub.engine.tts.indic.IndicTtsModelStore
import com.jskaleel.epub.engine.tts.indic.IndicTtsPreferences
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.TtsSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.readium.navigator.media.common.DefaultMediaMetadataProvider
import org.readium.navigator.media.tts.TtsNavigator
import org.readium.navigator.media.tts.TtsNavigatorFactory
import org.readium.navigator.media.tts.android.AndroidTtsEngine
import org.readium.navigator.media.tts.android.AndroidTtsPreferences
import org.readium.r2.shared.publication.services.content.Content
import org.readium.r2.shared.publication.services.content.content
import org.readium.r2.shared.util.Language
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.tokenizer.DefaultTextContentTokenizer
import org.readium.r2.shared.util.tokenizer.TextUnit
import timber.log.Timber

/**
 * Readium's TTS navigator behind [ReadAloud]; [player] is published by [ReaderMediaService]. The navigator runs on
 * Android's TextToSpeech, or on the on-device natural voice ([IndicTtsEngineProvider]) when an `indic:` voice is
 * chosen.
 */
@OptIn(FlowPreview::class)
@Singleton
internal class TtsController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val naturalVoices: IndicTtsModelStore,
    private val library: LibraryRepository,
    private val history: ListeningHistory,
) : ReadAloud {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var navigator: TtsNavigator<*, *, *, *>? = null

    /** A book this controller opened for itself (listening without the reader screen); closed when reading ends. */
    private var ownedBook: OpenedBook? = null

    /** Submits [TtsSettings] to [navigator] in its engine's preference type. */
    private var submit: (TtsSettings) -> Unit = {}
    private var openedBook: OpenedBook? = null
    private var natural = false
    private var sessionJob: Job? = null
    private var language: Language? = null

    private val _state = MutableStateFlow<TtsState?>(null)
    override val state: StateFlow<TtsState?> = _state.asStateFlow()

    private val _player = MutableStateFlow<Player?>(null)

    /** The Media3 player for the media session (notification, lock screen, headset buttons). */
    val player: StateFlow<Player?> = _player.asStateFlow()

    override suspend fun start(
        book: ReadableBook,
        from: BookLocation?,
        settings: TtsSettings,
        playWhenReady: Boolean,
        closeWhenDone: Boolean,
    ) {
        val opened = book as OpenedBook
        // Switching engines restarts the session on the same book: keep it open.
        val owned = closeWhenDone || opened === ownedBook
        release(closeOwnedBook = opened !== ownedBook)
        if (owned) ownedBook = opened
        language = opened.book.language?.let(::Language)
        val application = context.applicationContext as Application
        val listener = object : TtsNavigator.Listener {
            override fun onStopRequested() = stop()
        }
        val result: Try<TtsNavigator<*, *, *, *>, TtsNavigatorFactory.Error>? = if (settings.isNatural()) {
            // The natural voice model is Tamil only; books without dc:language are detected as Tamil upstream.
            val lang = language ?: Language("ta")
            TtsNavigatorFactory(
                application,
                opened.publication,
                IndicTtsEngineProvider(naturalVoices, lang, ::upcoming),
                metadataProvider = opened.metadataProvider(),
            )
                ?.createNavigator(listener, from?.toLocator(), settings.toIndicPreferences())
                ?.onSuccess { nav -> submit = { nav.submitPreferences(it.toIndicPreferences()) } }
        } else {
            TtsNavigatorFactory(application, opened.publication, metadataProvider = opened.metadataProvider())
                ?.createNavigator(listener, from?.toLocator(), settings.toPreferences())
                ?.onSuccess { nav -> submit = { nav.submitPreferences(it.toPreferences()) } }
        }
        val created = when (result) {
            null -> {
                closeOwnedBook()
                _state.value = TtsState(opened.book.id, isPlaying = false, problem = TtsProblem.Failed(null))
                return
            }

            is Try.Success -> result.value

            is Try.Failure -> {
                Timber.w("TTS couldn't start: %s", result.value.message)
                closeOwnedBook()
                _state.value =
                    TtsState(opened.book.id, isPlaying = false, problem = TtsProblem.MissingVoice(opened.book.language))
                return
            }
        }
        navigator = created
        openedBook = opened
        natural = settings.isNatural()
        _state.value = TtsState(opened.book.id, isPlaying = false)
        sessionJob = scope.launch {
            launch {
                combine(created.playback, created.location) { playback, location -> playback to location }
                    .collect { (playback, location) -> onUpdate(opened, playback, location) }
            }
            // The reader screen saves its page, but nobody does while listening in a car or with the screen off.
            created.location.map { it.utteranceLocator }.distinctUntilChanged().drop(1)
                .debounce(POSITION_SAVE_DEBOUNCE_MILLIS)
                .collect { savePosition(opened.book.id, it.toBookLocation()) }
        }
        scope.launch { history.setLastBookId(opened.book.id) }
        _player.value = created.asMedia3Player()
        try {
            context.startService(Intent(context, ReaderMediaService::class.java))
        } catch (e: IllegalStateException) {
            // Started from the background (a car or headset): the media session puts the service in the foreground
            // itself once it plays.
            Timber.d(e, "Media service not started from the background")
        }
        if (playWhenReady) created.play()
    }

    override fun isReading(book: ReadableBook): Boolean = navigator != null && openedBook === book

    /** Title and author for the notification and car screens; the cover comes from the publication. */
    private fun OpenedBook.metadataProvider() = DefaultMediaMetadataProvider(title = book.title, author = book.author)

    private suspend fun savePosition(bookId: String, location: BookLocation) {
        val progression = location.info()?.totalProgression ?: return
        library.savePosition(bookId, location, progression)
    }

    private fun onUpdate(book: OpenedBook, playback: TtsNavigator.Playback, location: TtsNavigator.Location) {
        val problem = when (val state = playback.state) {
            is TtsNavigator.State.Failure -> state.error.toProblem()
            else -> null
        }
        val utteranceLocation = location.utteranceLocator.toBookLocation()
        _state.value = TtsState(
            bookId = book.book.id,
            isPlaying = playback.playWhenReady && problem == null,
            utterance = location.utterance,
            utteranceLocation = utteranceLocation,
            chapterTitle = book.chapterIndexAt(utteranceLocation)
                ?.let { book.tableOfContents[it].title }
                ?.takeIf { it.isNotBlank() },
            problem = problem,
            ended = playback.state is TtsNavigator.State.Ended,
        )
    }

    private fun TtsNavigator.Error.toProblem(): TtsProblem = when (this) {
        is TtsNavigator.Error.EngineError<*> -> when (cause) {
            is AndroidTtsEngine.Error.LanguageMissingData, is AndroidTtsEngine.Error.NotInstalledYet ->
                TtsProblem.MissingVoice(language?.code)

            else -> TtsProblem.Failed(message)
        }

        is TtsNavigator.Error.ContentError -> TtsProblem.Failed(message)
    }

    override fun play() {
        navigator?.play()
    }

    override fun pause() {
        navigator?.pause()
    }

    override fun next() {
        navigator?.skipToNextUtterance()
    }

    override fun previous() {
        navigator?.skipToPreviousUtterance()
    }

    override fun back(sentences: Int) {
        val nav = navigator ?: return
        repeat(sentences) { nav.skipToPreviousUtterance() }
    }

    override fun nextChapter() {
        val nav = navigator ?: return
        val publication = openedBook?.publication ?: return
        val href = nav.location.value.utteranceLocator.href.removeFragment().toString()
        val order = publication.readingOrder
        val current = order.indexOfFirst { it.url().removeFragment().toString() == href }
        if (current < 0) return
        val next = order.getOrNull(current + 1) ?: return
        publication.locatorFromLink(next)?.let(nav::go)
        nav.play()
    }

    override fun jumpTo(location: BookLocation) {
        val nav = navigator ?: return
        location.toLocator()?.let(nav::go)
        nav.play()
    }

    override fun apply(settings: TtsSettings, restartSentence: Boolean) {
        val nav = navigator ?: return
        if (settings.isNatural() != natural) {
            // Another engine: a new session from the sentence being spoken.
            val opened = openedBook ?: return
            val at = nav.location.value.utteranceLocator.toBookLocation()
            val playing = nav.playback.value.playWhenReady
            scope.launch { start(opened, at, settings, playWhenReady = playing) }
            return
        }
        submit(settings)
        if (restartSentence && nav.playback.value.playWhenReady) {
            // Re-speak the current sentence so a new voice, speed or pitch is heard immediately.
            nav.go(nav.location.value.utteranceLocator)
            nav.play()
        }
    }

    override suspend fun chapterText(book: ReadableBook, location: BookLocation): List<ReadAlongParagraph> {
        val opened = book as OpenedBook
        val start = location.toLocator() ?: return emptyList()
        val href = start.href.removeFragment()
        val chapterStart = start.copy(
            locations = start.locations.copy(progression = 0.0, position = null, fragments = emptyList()),
        )
        val content = opened.publication.content(chapterStart) ?: return emptyList()
        val tokenizer = DefaultTextContentTokenizer(TextUnit.Sentence, opened.book.language?.let(::Language))
        val paragraphs = mutableListOf<ReadAlongParagraph>()
        val iterator = content.iterator()
        while (iterator.hasNext()) {
            val element = iterator.next()
            if (element.locator.href.removeFragment() != href) break
            val text = element as? Content.TextElement ?: continue
            val sentences = text.segments.flatMap { segment ->
                tokenizer.tokenize(segment.text).mapNotNull { range ->
                    val sentence = segment.text.substring(range).trim()
                    if (sentence.isEmpty()) return@mapNotNull null
                    val sentenceLocator = segment.locator.copy(text = segment.locator.text.copy(highlight = sentence))
                    Sentence(sentence, sentenceLocator.toBookLocation())
                }
            }
            if (sentences.isNotEmpty()) paragraphs += ReadAlongParagraph(sentences)
        }
        return paragraphs
    }

    /**
     * Read-ahead for the natural voice's prefetch: one content iterator kept across calls (creating one parses the
     * whole resource, which is slow for big single-file books), and the sentences read from it but not spoken yet.
     */
    private var lookahead: Content.Iterator? = null
    private val ahead = ArrayDeque<String>()
    private val lookaheadMutex = Mutex()

    /** Set by [stop] (main thread); the read-ahead is dropped under [lookaheadMutex] on the next call. */
    @Volatile
    private var resetLookahead = false

    /**
     * The (up to [PREFETCH_SENTENCES]) sentences after [utterance], split the way Readium splits utterances.
     * Empty when [utterance] can't be found near the read-ahead position (the next call starts over from there).
     */
    private suspend fun upcoming(utterance: String): List<String> = lookaheadMutex.withLock {
        if (resetLookahead) {
            resetLookahead = false
            lookahead = null
            ahead.clear()
        }
        val key = IndicTtsEngine.normalizeKey(utterance)
        val start = withContext(Dispatchers.Main) {
            val nav = navigator ?: return@withContext null
            val book = openedBook ?: return@withContext null
            book to nav.location.value.utteranceLocator
        } ?: return emptyList()
        val tokenizer = DefaultTextContentTokenizer(TextUnit.Sentence, language)

        suspend fun readMore(): Boolean {
            val iterator = lookahead ?: return false
            var elements = 0
            while (elements++ < MAX_ELEMENTS && iterator.hasNext()) {
                val text = iterator.next() as? Content.TextElement ?: continue
                for (segment in text.segments) {
                    for (range in tokenizer.tokenize(segment.text)) {
                        IndicTtsEngine.normalizeKey(segment.text.substring(range)).takeIf {
                            it.isNotEmpty()
                        }?.let(ahead::add)
                    }
                }
                return true
            }
            return false
        }

        suspend fun seek(): Boolean {
            while (true) {
                val index = ahead.indexOf(key)
                if (index >= 0) {
                    repeat(index + 1) { ahead.removeFirst() }
                    return true
                }
                if (ahead.size > MAX_AHEAD || !readMore()) return false
            }
        }

        if (lookahead == null || !seek()) {
            // Start over at the utterance being spoken (one parse of its resource).
            ahead.clear()
            lookahead = start.first.publication.content(start.second)?.iterator()
            if (!seek()) {
                Timber.d("indic-tts upcoming: [%s] not found", key.take(30))
                lookahead = null
                return emptyList()
            }
        }
        while (ahead.size < PREFETCH_SENTENCES) {
            if (!readMore()) break
        }
        ahead.take(PREFETCH_SENTENCES)
    }

    override fun stop() = release(closeOwnedBook = true)

    private fun release(closeOwnedBook: Boolean) {
        val nav = navigator
        val book = openedBook
        if (nav != null && book != null) {
            // The last sentence, saved at once: the debounced save above is cancelled with the session.
            val last = nav.location.value.utteranceLocator.toBookLocation()
            scope.launch { withContext(NonCancellable) { savePosition(book.book.id, last) } }
        }
        resetLookahead = true
        sessionJob?.cancel()
        sessionJob = null
        _player.value = null
        nav?.close()
        navigator = null
        openedBook = null
        _state.value = null
        if (closeOwnedBook) closeOwnedBook()
    }

    private fun closeOwnedBook() {
        ownedBook?.close()
        ownedBook = null
    }

    private fun TtsSettings.isNatural() = voiceId?.startsWith(NATURAL_PREFIX) == true

    private fun TtsSettings.toIndicPreferences() = IndicTtsPreferences(
        language = language,
        speed = speed,
        pitch = pitch,
        voice = voiceId?.removePrefix(NATURAL_PREFIX),
    )

    private fun TtsSettings.toPreferences() = AndroidTtsPreferences(
        language = language,
        pitch = pitch,
        speed = speed,
        voices = voiceId?.takeUnless { isNatural() }
            ?.let { id -> language?.let { mapOf(it to AndroidTtsEngine.Voice.Id(id)) } }.orEmpty(),
    )

    companion object {
        /** Voice ids of the on-device natural voices: `indic:female`, `indic:male`. */
        const val NATURAL_PREFIX = "indic:"
        private const val POSITION_SAVE_DEBOUNCE_MILLIS = 2_000L
        private const val PREFETCH_SENTENCES = 3
        private const val MAX_ELEMENTS = 12
        private const val MAX_AHEAD = 200
    }
}

package com.jskaleel.epub.engine.tts

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.media3.common.Player
import com.jskaleel.epub.engine.OpenedBook
import com.jskaleel.epub.engine.ReadableBook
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
@Singleton
internal class TtsController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val naturalVoices: IndicTtsModelStore,
) : ReadAloud {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var navigator: TtsNavigator<*, *, *, *>? = null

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

    override suspend fun start(book: ReadableBook, from: BookLocation?, settings: TtsSettings) {
        stop()
        val opened = book as OpenedBook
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
            )
                ?.createNavigator(listener, from?.toLocator(), settings.toIndicPreferences())
                ?.onSuccess { nav -> submit = { nav.submitPreferences(it.toIndicPreferences()) } }
        } else {
            TtsNavigatorFactory(application, opened.publication)
                ?.createNavigator(listener, from?.toLocator(), settings.toPreferences())
                ?.onSuccess { nav -> submit = { nav.submitPreferences(it.toPreferences()) } }
        }
        val created = when (result) {
            null -> {
                _state.value = TtsState(opened.book.id, isPlaying = false, problem = TtsProblem.Failed(null))
                return
            }

            is Try.Success -> result.value

            is Try.Failure -> {
                Timber.w("TTS couldn't start: %s", result.value.message)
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
            combine(created.playback, created.location) { playback, location -> playback to location }
                .collect { (playback, location) -> onUpdate(opened.book.id, playback, location) }
        }
        _player.value = created.asMedia3Player()
        context.startService(Intent(context, ReaderMediaService::class.java))
        created.play()
    }

    private fun onUpdate(bookId: String, playback: TtsNavigator.Playback, location: TtsNavigator.Location) {
        val problem = when (val state = playback.state) {
            is TtsNavigator.State.Failure -> state.error.toProblem()
            else -> null
        }
        _state.value = TtsState(
            bookId = bookId,
            isPlaying = playback.playWhenReady && problem == null,
            utterance = location.utterance,
            utteranceLocation = location.utteranceLocator.toBookLocation(),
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
            scope.launch {
                start(opened, at, settings)
                if (!playing) pause()
            }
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

    override fun stop() {
        resetLookahead = true
        sessionJob?.cancel()
        sessionJob = null
        _player.value = null
        navigator?.close()
        navigator = null
        openedBook = null
        _state.value = null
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
        private const val PREFETCH_SENTENCES = 3
        private const val MAX_ELEMENTS = 12
        private const val MAX_AHEAD = 200
    }
}

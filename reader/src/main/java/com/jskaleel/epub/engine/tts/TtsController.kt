package com.jskaleel.epub.engine.tts

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.media3.common.Player
import com.jskaleel.epub.engine.OpenedBook
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.engine.toBookLocation
import com.jskaleel.epub.engine.toLocator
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
import org.readium.navigator.media.tts.AndroidTtsNavigator
import org.readium.navigator.media.tts.AndroidTtsNavigatorFactory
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

/** Readium's TTS navigator behind [ReadAloud]; [player] is published by [ReaderMediaService]. */
@Singleton
internal class TtsController @Inject constructor(@ApplicationContext private val context: Context) : ReadAloud {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var navigator: AndroidTtsNavigator? = null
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
        val factory: AndroidTtsNavigatorFactory? =
            TtsNavigatorFactory(context.applicationContext as Application, opened.publication)
        if (factory == null) {
            _state.value = TtsState(opened.book.id, isPlaying = false, problem = TtsProblem.Failed(null))
            return
        }
        val result = factory.createNavigator(
            listener = object : TtsNavigator.Listener {
                override fun onStopRequested() = stop()
            },
            initialLocator = from?.toLocator(),
            initialPreferences = settings.toPreferences(),
        )
        val created = when (result) {
            is Try.Success -> result.value

            is Try.Failure -> {
                Timber.w("TTS couldn't start: %s", result.value.message)
                _state.value =
                    TtsState(opened.book.id, isPlaying = false, problem = TtsProblem.MissingVoice(opened.book.language))
                return
            }
        }
        navigator = created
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
        nav.submitPreferences(settings.toPreferences())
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

    override fun stop() {
        sessionJob?.cancel()
        sessionJob = null
        _player.value = null
        navigator?.close()
        navigator = null
        _state.value = null
    }

    private fun TtsSettings.toPreferences() = AndroidTtsPreferences(
        language = language,
        pitch = pitch,
        speed = speed,
        voices = voiceId?.let { id -> language?.let { mapOf(it to AndroidTtsEngine.Voice.Id(id)) } }.orEmpty(),
    )
}

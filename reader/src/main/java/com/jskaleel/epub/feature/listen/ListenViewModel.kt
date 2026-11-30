package com.jskaleel.epub.feature.listen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.epub.data.settings.ReaderSettingsRepository
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.engine.info
import com.jskaleel.epub.engine.tts.ReadAlongParagraph
import com.jskaleel.epub.engine.tts.ReadAloud
import com.jskaleel.epub.engine.tts.TtsProblem
import com.jskaleel.epub.engine.tts.TtsVoice
import com.jskaleel.epub.engine.tts.VoiceCatalog
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.TtsSettings
import com.jskaleel.epub.session.OpenState
import com.jskaleel.epub.session.ReaderSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A voice card: "Voice N", quality and Online/Offline; online voices are disabled while offline. */
internal data class VoiceOption(val voice: TtsVoice, val number: Int, val enabled: Boolean)

internal data class ListenUiState(
    val title: String = "",
    val language: String? = null,
    val isStarting: Boolean = true,
    val isPlaying: Boolean = false,
    val paragraphs: List<ReadAlongParagraph> = emptyList(),
    /** Index of the spoken sentence across [paragraphs]. */
    val currentSentence: Int? = null,
    val page: Int? = null,
    val pageCount: Int? = null,
    val settings: TtsSettings = TtsSettings.DEFAULT,
    val voices: List<VoiceOption> = emptyList(),
    val highlightSentence: Boolean = true,
    val problem: TtsProblem? = null,
) {
    val sentenceCount: Int get() = paragraphs.sumOf { it.sentences.size }

    /** The chosen voice, or the first usable one when none is chosen. */
    val selectedVoice: VoiceOption?
        get() = voices.firstOrNull { it.voice.id == settings.voiceId } ?: voices.firstOrNull { it.enabled }
}

/** Read aloud (feature 7, CLAUDE.md §6.7). */
@HiltViewModel
internal class ListenViewModel @Inject constructor(
    private val session: ReaderSession,
    private val readAloud: ReadAloud,
    private val voiceCatalog: VoiceCatalog,
    private val settingsRepository: ReaderSettingsRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ListenUiState())
    val uiState: StateFlow<ListenUiState> = _uiState.asStateFlow()

    private val book: StateFlow<ReadableBook?> = session.openState
        .mapNotNull { (it as? OpenState.Ready)?.book }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var chapterHref: String? = null

    /** The voices and the saved voice are known (the session must start with them: they pick the engine). */
    private val settingsReady = CompletableDeferred<Unit>()

    init {
        viewModelScope.launch {
            val book = book.filterNotNull().first()
            val language = book.book.language
            _uiState.update { it.copy(title = book.book.title, language = language, pageCount = book.positionCount()) }
            val online = voiceCatalog.isOnline()
            val voices = voiceCatalog.voicesFor(language).mapIndexed { i, voice ->
                VoiceOption(voice, number = i + 1, enabled = online || !voice.requiresNetwork)
            }
            _uiState.update {
                it.copy(
                    voices = voices,
                    problem = if (voices.isEmpty()) TtsProblem.MissingVoice(language) else it.problem,
                )
            }
            launch {
                settingsRepository.ttsSettings(language ?: DEFAULT_LANGUAGE).collect { settings ->
                    _uiState.update { it.copy(settings = settings) }
                    settingsReady.complete(Unit)
                }
            }
            readAloud.state
                .map { state -> state?.takeIf { it.bookId == book.book.id } }
                .distinctUntilChanged()
                .collect { state ->
                    _uiState.update {
                        it.copy(
                            isStarting = state == null && it.isStarting,
                            isPlaying = state?.isPlaying == true,
                            problem = state?.problem ?: it.problem.takeIf { _ -> it.voices.isEmpty() },
                        )
                    }
                    state?.utteranceLocation?.let { onUtterance(book, it, state.utterance) }
                }
        }
    }

    /** Starts reading at [from] (a selection) or at the reader's current page. Keeps a running session for this book. */
    fun start(from: BookLocation?) {
        viewModelScope.launch {
            val book = book.filterNotNull().first()
            val running = readAloud.state.value?.bookId == book.book.id
            if (running && from == null) return@launch
            settingsReady.await()
            if (_uiState.value.voices.isEmpty() && _uiState.value.problem != null) return@launch
            val settings = _uiState.value.effectiveSettings()
            readAloud.start(book, from ?: session.currentLocation.value, settings)
        }
    }

    fun togglePlay() {
        if (_uiState.value.isPlaying) readAloud.pause() else readAloud.play()
    }

    fun next() = readAloud.next()

    fun previous() = readAloud.previous()

    fun jumpTo(location: BookLocation) = readAloud.jumpTo(location)

    fun toggleHighlight() {
        _uiState.update { it.copy(highlightSentence = !it.highlightSentence) }
    }

    fun setSpeed(speed: Double) = updateSettings(restart = true) { it.copy(speed = speed) }

    fun setPitch(pitch: Double) = updateSettings(restart = true) { it.copy(pitch = pitch) }

    /** Switches voice at once: the sentence being spoken restarts in the new voice (CLAUDE.md §6.7). */
    fun selectVoice(option: VoiceOption) {
        if (!option.enabled) return
        updateSettings(restart = true) { it.copy(voiceId = option.voice.id) }
    }

    /** Speed 1×, pitch 1.0 and the first voice. */
    fun reset() {
        val first = _uiState.value.voices.firstOrNull { it.enabled }?.voice?.id
        updateSettings(restart = true) { TtsSettings(speed = 1.0, pitch = 1.0, voiceId = first) }
    }

    private fun updateSettings(restart: Boolean, transform: (TtsSettings) -> TtsSettings) {
        val updated = transform(_uiState.value.settings).clamped()
        _uiState.update { it.copy(settings = updated) }
        readAloud.apply(_uiState.value.effectiveSettings(), restartSentence = restart)
        viewModelScope.launch {
            settingsRepository.updateTts(_uiState.value.language ?: DEFAULT_LANGUAGE) { updated }
        }
    }

    private fun ListenUiState.effectiveSettings(): TtsSettings = settings.copy(voiceId = selectedVoice?.voice?.id)

    private suspend fun onUtterance(book: ReadableBook, location: BookLocation, utterance: String?) {
        val info = location.info() ?: return
        if (info.href != chapterHref) {
            chapterHref = info.href
            val paragraphs = readAloud.chapterText(book, location)
            _uiState.update { it.copy(paragraphs = paragraphs, currentSentence = null) }
        }
        val sentences = _uiState.value.paragraphs.flatMap { it.sentences }
        val index = SentenceMatcher.indexOf(sentences.map { it.text }, utterance, _uiState.value.currentSentence)
        _uiState.update { it.copy(currentSentence = index ?: it.currentSentence, page = book.pageOf(location)) }
    }

    private companion object {
        /** Settings key when a book has no language. */
        const val DEFAULT_LANGUAGE = "und"
    }
}

/** Finds the spoken sentence in the read-along list, preferring the one after the previous match. */
internal object SentenceMatcher {
    private val WHITESPACE = Regex("\\s+")

    fun indexOf(sentences: List<String>, utterance: String?, previous: Int?): Int? {
        val target = utterance?.normalized()?.takeIf { it.isNotEmpty() } ?: return null
        val normalized = sentences.map { it.normalized() }
        val start = (previous ?: -1) + 1
        val after = (start until normalized.size).firstOrNull { normalized[it] == target }
        return after ?: normalized.indexOf(target).takeIf { it >= 0 }
            ?: normalized.indexOfFirst { it.contains(target) || (target.contains(it) && it.length > target.length / 2) }
                .takeIf { it >= 0 }
    }

    private fun String.normalized() = trim().replace(WHITESPACE, " ")
}

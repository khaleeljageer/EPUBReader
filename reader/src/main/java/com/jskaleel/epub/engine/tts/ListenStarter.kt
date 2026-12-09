package com.jskaleel.epub.engine.tts

import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.ListenProblem
import com.jskaleel.epub.data.settings.ReaderSettingsRepository
import com.jskaleel.epub.engine.BookOpener
import com.jskaleel.epub.engine.OpenBookResult
import com.jskaleel.epub.model.TtsSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Starts reading a book aloud without the reader screen (a car, a headset button, the host's Listen button): opens
 * the book, picks the saved voice and speed for its language the way the Listen screen does, and resumes from the
 * saved position.
 */
@Singleton
internal class ListenStarter @Inject constructor(
    private val opener: BookOpener,
    private val readAloud: ReadAloud,
    private val settings: ReaderSettingsRepository,
    private val voices: VoiceCatalog,
) {
    private val mutex = Mutex()

    /** Null when reading started (or [config]'s book was already being read); otherwise why it couldn't. */
    suspend fun start(config: EpubReaderConfig, playWhenReady: Boolean = true): ListenProblem? = mutex.withLock {
        withContext(Dispatchers.Main.immediate) {
            val running = readAloud.state.value
            if (config.bookId != null && running?.bookId == config.bookId && running.problem == null) {
                if (playWhenReady) readAloud.play()
                return@withContext null
            }
            val book = when (val opened = opener.open(config)) {
                is OpenBookResult.Success -> opened.book
                is OpenBookResult.Failure -> return@withContext ListenProblem.BOOK_NOT_OPENED
            }
            val language = book.book.language
            val saved = settings.ttsSettings(language ?: DEFAULT_LANGUAGE).first()
            val chosen = withUsableVoice(saved, language)
            if (chosen == null) {
                book.close()
                return@withContext ListenProblem.NO_VOICE
            }
            readAloud.start(book, book.book.lastLocation, chosen, playWhenReady, closeWhenDone = true)
            when (readAloud.state.value?.problem) {
                null -> null
                is TtsProblem.MissingVoice -> ListenProblem.NO_VOICE
                is TtsProblem.Failed -> ListenProblem.FAILED
            }
        }
    }

    /**
     * [saved] with a voice that can speak now: the saved one, or the first usable one, as the Listen screen picks it.
     * Null when no voice is installed for [language].
     */
    private suspend fun withUsableVoice(saved: TtsSettings, language: String?): TtsSettings? {
        val online = voices.isOnline()
        val usable = voices.voicesFor(language).filter { online || !it.requiresNetwork }
        val voice = usable.firstOrNull { it.id == saved.voiceId } ?: usable.firstOrNull() ?: return null
        return saved.copy(voiceId = voice.id)
    }

    private companion object {
        /** Settings key when a book has no language (same as the Listen screen). */
        const val DEFAULT_LANGUAGE = "und"
    }
}

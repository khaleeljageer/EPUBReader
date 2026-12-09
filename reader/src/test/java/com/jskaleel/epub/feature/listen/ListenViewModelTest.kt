package com.jskaleel.epub.feature.listen

import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.engine.tts.AndroidVoiceCatalog
import com.jskaleel.epub.engine.tts.ReadAlongParagraph
import com.jskaleel.epub.engine.tts.ReadAloud
import com.jskaleel.epub.engine.tts.Sentence
import com.jskaleel.epub.engine.tts.TtsState
import com.jskaleel.epub.engine.tts.TtsVoice
import com.jskaleel.epub.engine.tts.VoiceCatalog
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.TtsSettings
import com.jskaleel.epub.testing.FakeReaderSession
import com.jskaleel.epub.testing.FakeSettingsRepository
import com.jskaleel.epub.testing.MainDispatcherRule
import com.jskaleel.epub.testing.locationJson
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ListenViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private class FakeReadAloud : ReadAloud {
        override val state = MutableStateFlow<TtsState?>(null)
        val applied = mutableListOf<Pair<TtsSettings, Boolean>>()
        var startedFrom: BookLocation? = null
        var startedWith: TtsSettings? = null
        val chapter = listOf(
            ReadAlongParagraph(
                listOf(Sentence("ஒன்று.", locationJson(position = 1)), Sentence("இரண்டு.", locationJson(position = 1))),
            ),
            ReadAlongParagraph(listOf(Sentence("மூன்று.", locationJson(position = 2)))),
        )

        override suspend fun start(
            book: ReadableBook,
            from: BookLocation?,
            settings: TtsSettings,
            playWhenReady: Boolean,
            closeWhenDone: Boolean,
        ) {
            startedFrom = from
            startedWith = settings
            state.value = TtsState(book.book.id, isPlaying = true)
        }

        override fun play() = Unit

        override fun pause() = Unit

        override fun next() = Unit

        override fun previous() = Unit

        override fun back(sentences: Int) = Unit

        override fun nextChapter() = Unit

        override fun isReading(book: ReadableBook) = state.value?.bookId == book.book.id

        override fun jumpTo(location: BookLocation) = Unit

        override fun apply(settings: TtsSettings, restartSentence: Boolean) {
            applied += settings to restartSentence
        }

        override suspend fun chapterText(book: ReadableBook, location: BookLocation) = chapter

        override fun stop() {
            state.value = null
        }
    }

    private class FakeVoices(private val voices: List<TtsVoice>, private val online: Boolean) : VoiceCatalog {
        override suspend fun voicesFor(language: String?) = AndroidVoiceCatalog.sortVoices(voices)

        override fun isOnline() = online
    }

    private val readAloud = FakeReadAloud()
    private val settings = FakeSettingsRepository()
    private val session = FakeReaderSession()
    private val voices = listOf(
        TtsVoice("ta-in-x-tac-local", isHighQuality = true, requiresNetwork = false),
        TtsVoice("ta-in-x-tad-network", isHighQuality = true, requiresNetwork = true),
        TtsVoice("ta-in-x-taa-local", isHighQuality = false, requiresNetwork = false),
    )

    private fun viewModel(online: Boolean = true) =
        ListenViewModel(session, readAloud, FakeVoices(voices, online), settings)

    @Test
    fun `voices are listed online first and numbered, online ones disabled while offline`() = runTest(main.dispatcher) {
        val vm = viewModel(online = false)
        advanceUntilIdle()
        val options = vm.uiState.value.voices
        assertEquals(
            listOf("ta-in-x-tad-network", "ta-in-x-taa-local", "ta-in-x-tac-local"),
            options.map {
                it.voice.id
            },
        )
        assertEquals(listOf(1, 2, 3), options.map { it.number })
        assertEquals(listOf(false, true, true), options.map { it.enabled })
        // No voice chosen yet: the first usable one is used.
        assertEquals("ta-in-x-taa-local", vm.uiState.value.selectedVoice?.voice?.id)
    }

    @Test
    fun `starting from a selection uses the remembered settings and the chosen voice`() = runTest(main.dispatcher) {
        settings.updateTts("ta") { TtsSettings(speed = 1.5, pitch = 0.9, voiceId = "ta-in-x-tac-local") }
        val vm = viewModel()
        advanceUntilIdle()
        val from = locationJson(position = 4)
        vm.start(from)
        advanceUntilIdle()
        assertEquals(from, readAloud.startedFrom)
        assertEquals(TtsSettings(1.5, 0.9, "ta-in-x-tac-local"), readAloud.startedWith)
    }

    @Test
    fun `choosing a voice restarts the sentence and is remembered for the language`() = runTest(main.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectVoice(vm.uiState.value.voices.last())
        advanceUntilIdle()
        assertEquals(
            "ta-in-x-tac-local" to true,
            readAloud.applied.last().first.voiceId to readAloud.applied.last().second,
        )
        assertEquals("ta-in-x-tac-local", settings.ttsSettings("ta").first().voiceId)
    }

    @Test
    fun `disabled voices can't be chosen`() = runTest(main.dispatcher) {
        val vm = viewModel(online = false)
        advanceUntilIdle()
        vm.selectVoice(vm.uiState.value.voices.first())
        advanceUntilIdle()
        assertTrue(readAloud.applied.isEmpty())
    }

    @Test
    fun `speed and pitch are clamped, and reset restores 1x, 1_0 and the first voice`() = runTest(main.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.setSpeed(5.0)
        vm.setPitch(0.6)
        advanceUntilIdle()
        assertEquals(2.0, vm.uiState.value.settings.speed, 0.0)
        assertEquals(0.6, vm.uiState.value.settings.pitch, 0.0)

        vm.reset()
        advanceUntilIdle()
        assertEquals(TtsSettings(1.0, 1.0, "ta-in-x-tad-network"), vm.uiState.value.settings)
    }

    @Test
    fun `the spoken sentence is found in the chapter text`() = runTest(main.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.start(null)
        advanceUntilIdle()
        readAloud.state.value =
            TtsState(
                "book-1",
                isPlaying = true,
                utterance = " மூன்று. ",
                utteranceLocation = locationJson(position = 2),
            )
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.currentSentence)
        assertEquals(3, vm.uiState.value.sentenceCount)
        assertTrue(vm.uiState.value.isPlaying)
    }

    @Test
    fun `no voices means the missing-voice help is shown`() = runTest(main.dispatcher) {
        val vm = ListenViewModel(session, readAloud, FakeVoices(emptyList(), online = true), settings)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.problem is com.jskaleel.epub.engine.tts.TtsProblem.MissingVoice)
        vm.start(null)
        advanceUntilIdle()
        assertNull(readAloud.startedFrom)
        assertFalse(readAloud.state.value != null)
    }

    @Test
    fun `speeds format without trailing zeros`() {
        assertEquals("1×", formatSpeed(1.0))
        assertEquals("1.25×", formatSpeed(1.25))
        assertEquals("0.5×", formatSpeed(0.5))
    }

    @Test
    fun `sentence matcher prefers the next occurrence after the previous match`() {
        val sentences = listOf("ஆம்.", "இல்லை.", "ஆம்.")
        assertEquals(2, SentenceMatcher.indexOf(sentences, "ஆம்.", previous = 1))
        assertEquals(0, SentenceMatcher.indexOf(sentences, "ஆம்.", previous = null))
        assertNull(SentenceMatcher.indexOf(sentences, "  ", previous = null))
    }
}

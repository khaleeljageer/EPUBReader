package com.jskaleel.epub.feature.listen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.engine.tts.ReadAlongParagraph
import com.jskaleel.epub.engine.tts.Sentence
import com.jskaleel.epub.engine.tts.TtsProblem
import com.jskaleel.epub.engine.tts.TtsVoice
import com.jskaleel.epub.feature.reader.DESIGN_PHONE
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.TtsSettings
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = DESIGN_PHONE)
class ListenScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val location = BookLocation("{}")
    private val online = VoiceOption(TtsVoice("a", isHighQuality = true, requiresNetwork = true), 1, enabled = true)
    private val offline = VoiceOption(TtsVoice("b", isHighQuality = false, requiresNetwork = false), 2, enabled = true)
    private val unavailable =
        VoiceOption(TtsVoice("c", isHighQuality = true, requiresNetwork = true), 3, enabled = false)

    private val baseState = ListenUiState(
        title = "Book title",
        language = "ta-IN",
        isStarting = false,
        isPlaying = true,
        paragraphs = listOf(
            ReadAlongParagraph(listOf(Sentence("First sentence.", location), Sentence("Second sentence.", location))),
            ReadAlongParagraph(listOf(Sentence("Third sentence.", location))),
        ),
        currentSentence = 1,
        page = 15,
        pageCount = 86,
        voices = listOf(online, offline, unavailable),
    )

    private var state by mutableStateOf(baseState)
    private val events = mutableListOf<Any>()

    private fun setContent(start: ListenUiState = baseState) {
        state = start
        compose.setContent {
            EpubTheme {
                ListenScreen(
                    state = state,
                    actions = ListenActions(
                        onBack = { events += "back" },
                        onTogglePlay = { state = state.copy(isPlaying = !state.isPlaying) },
                        onPrevious = { events += "previous" },
                        onNext = { events += "next" },
                        onToggleHighlight = { state = state.copy(highlightSentence = !state.highlightSentence) },
                        onSpeed = { state = state.copy(settings = state.settings.copy(speed = it)) },
                        onPitch = { state = state.copy(settings = state.settings.copy(pitch = it)) },
                        onVoice = { state = state.copy(settings = state.settings.copy(voiceId = it.voice.id)) },
                        onReset = { state = state.copy(settings = TtsSettings.DEFAULT) },
                    ),
                )
            }
        }
    }

    @Test
    fun headerProgressAndText() {
        setContent()
        compose.onNodeWithText("LISTENING", ignoreCase = true).assertIsDisplayed()
        compose.onNodeWithText("Book title").assertIsDisplayed()
        compose.onNodeWithText("Sentence 2 of 3 · Page 15 of 86").assertIsDisplayed()
        compose.onNodeWithText("First sentence. Second sentence.").assertIsDisplayed()
    }

    @Test
    fun transportButtonsAreLabelledAndPlayPauseSwitches() {
        setContent()
        compose.onNodeWithContentDescription("Previous sentence").performClick()
        compose.onNodeWithContentDescription("Next sentence").performClick()
        compose.onNodeWithContentDescription("Pause").performClick()
        compose.onNodeWithContentDescription("Play").assertIsDisplayed()
        assertEquals(listOf<Any>("previous", "next"), events)
    }

    @Test
    fun highlightCheckboxToggles() {
        setContent()
        compose.onNode(hasText("Highlight")).assertIsOn().performClick()
        compose.onNode(hasText("Highlight")).assertIsOff()
    }

    @Test
    fun speedAndPitchStepAndReset() {
        setContent()
        compose.onNodeWithContentDescription("Increase speed").performScrollTo().performClick()
        compose.onNodeWithText("1.25×").assertExists()
        compose.onNodeWithContentDescription("Decrease pitch").performScrollTo().performClick()
        assertEquals(0.9, state.settings.pitch, 1e-9)
        compose.onNodeWithText("Reset").performClick()
        compose.onNodeWithText("1×").assertExists()
    }

    @Test
    fun voicesAreARadioGroupAndOnlineOnesNeedInternetWhenOffline() {
        setContent()
        compose.onNodeWithText("Voice 1").performScrollTo()
        compose.onNode(hasText("Voice 1") and hasText("High quality · Online", substring = true)).assertIsSelected()
        compose.onNode(hasText("Voice 2") and hasText("Offline", substring = true)).performScrollTo().performClick()
        assertEquals("b", state.settings.voiceId)
        compose.onNode(hasText("Voice 2") and hasText("Offline", substring = true)).assertIsSelected()
        compose.onNode(hasText("Voice 1") and hasText("Online", substring = true)).assertIsNotSelected()
        compose.onNode(hasText("Voice 3") and hasText("Needs internet", substring = true))
            .performScrollTo()
            .assertIsNotEnabled()
    }

    @Test
    fun missingVoiceExplainsHowToInstall() {
        setContent(baseState.copy(voices = emptyList(), problem = TtsProblem.MissingVoice("ta-IN")))
        compose.onNodeWithText("Install voice data").assertExists()
        compose.onNodeWithText("Open text-to-speech settings").assertExists()
    }
}

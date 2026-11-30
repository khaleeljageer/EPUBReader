package com.jskaleel.epub.feature.appearance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.feature.reader.DESIGN_PHONE
import com.jskaleel.epub.model.BookFont
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.model.ReaderTextAlign
import com.jskaleel.epub.model.ReadingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = DESIGN_PHONE)
class AppearanceSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private var settings by mutableStateOf(ReaderSettings())
    private var resetCalled = false
    private var doneCalled = false

    private fun setContent(start: ReaderSettings = ReaderSettings(), language: String? = "ta") {
        settings = start
        compose.setContent {
            // The sheet takes its colours from the theme being chosen, as it does over the Reader.
            EpubTheme(settings.theme) {
                AppearanceSheetContent(
                    state = AppearanceUiState(settings, ReaderSettings.Ranges.forLanguage(language)),
                    onChange = { change -> settings = change(settings) },
                    onReset = { resetCalled = true },
                    onDone = { doneCalled = true },
                )
            }
        }
    }

    @Test
    fun choosingAThemeSelectsItAndRecolours() {
        setContent()
        compose.onNodeWithContentDescription("Paper background").assertIsSelected()
        ReadingTheme.entries.forEach { theme ->
            val name = theme.name.lowercase().replaceFirstChar { it.uppercase() }
            compose.onNodeWithContentDescription("$name background").performClick()
            assertEquals(theme, settings.theme)
            compose.onNodeWithContentDescription("$name background").assertIsSelected()
        }
        compose.onNodeWithContentDescription("Paper background").assertIsNotSelected()
    }

    @Test
    fun choosingAFontSelectsIt() {
        setContent()
        compose.onNodeWithContentDescription("Hind Madurai").assertIsSelected()
        compose.onNodeWithContentDescription("Mukta Malar").performScrollTo().performClick()
        assertEquals(BookFont.MUKTA_MALAR, settings.font)
        compose.onNodeWithContentDescription("Mukta Malar").assertIsSelected()
        compose.onNodeWithContentDescription("Hind Madurai").assertIsNotSelected()
    }

    @Test
    fun steppersChangeEachSettingByOneStep() {
        setContent()
        compose.onNodeWithContentDescription("Increase font size").performClick()
        compose.onNodeWithContentDescription("Increase line spacing").performClick()
        compose.onNodeWithContentDescription("Increase letter spacing").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Decrease page margins").performScrollTo().performClick()
        assertEquals(19, settings.fontSizeSp)
        assertEquals(1.9, settings.lineHeight, 0.0)
        assertEquals(0.1, settings.letterSpacingSp, 0.0)
        assertEquals(20, settings.marginDp)
        compose.onNodeWithText("19").assertExists()
        compose.onNodeWithText("1.9").assertExists()
    }

    @Test
    fun tamilBlocksNegativeLetterSpacingAndTightLines() {
        setContent(ReaderSettings(lineHeight = 1.6, letterSpacingSp = 0.0), language = "ta")
        compose.onNodeWithContentDescription("Decrease letter spacing").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Decrease line spacing").assertIsNotEnabled()
    }

    @Test
    fun otherLanguagesAllowNegativeLetterSpacing() {
        setContent(ReaderSettings(letterSpacingSp = 0.0), language = "en")
        compose.onNodeWithContentDescription("Decrease letter spacing").performScrollTo().performClick()
        assertTrue(settings.letterSpacingSp < 0.0)
    }

    @Test
    fun alignmentIsASingleChoice() {
        setContent()
        compose.onNodeWithContentDescription("Justify").assertIsSelected()
        compose.onNodeWithContentDescription("Align left").performScrollTo().performClick()
        assertEquals(ReaderTextAlign.LEFT, settings.align)
        compose.onNodeWithContentDescription("Align left").assertIsSelected()
        compose.onNodeWithContentDescription("Justify").assertIsNotSelected()
    }

    @Test
    fun resetAndDoneCallBack() {
        setContent()
        compose.onNodeWithText("Reset").performClick()
        compose.onNodeWithText("Done").performClick()
        assertTrue(resetCalled)
        assertTrue(doneCalled)
    }
}

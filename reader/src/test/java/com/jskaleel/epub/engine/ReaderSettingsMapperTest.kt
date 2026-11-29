package com.jskaleel.epub.engine

import androidx.compose.ui.graphics.toArgb
import com.jskaleel.epub.designsystem.theme.colors
import com.jskaleel.epub.model.BookFont
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.model.ReaderTextAlign
import com.jskaleel.epub.model.ReadingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.navigator.preferences.Color
import org.readium.r2.navigator.preferences.ColumnCount
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.TextAlign
import org.readium.r2.navigator.preferences.Theme
import org.robolectric.RobolectricTestRunner

/** Robolectric because Readium's preference enums use Android classes when they load. */
@RunWith(RobolectricTestRunner::class)
class ReaderSettingsMapperTest {
    private val delta = 1e-9

    @Test
    fun `font size is a ratio of the 18 sp base`() {
        assertEquals(1.0, ReaderSettingsMapper.fontSizeRatio(18), delta)
        assertEquals(14 / 18.0, ReaderSettingsMapper.fontSizeRatio(14), delta)
        assertEquals(28 / 18.0, ReaderSettingsMapper.fontSizeRatio(28), delta)
    }

    @Test
    fun `letter spacing becomes twice the em value because readium halves it into rem`() {
        assertEquals(0.0, ReaderSettingsMapper.letterSpacingFactor(0.0, 18), delta)
        // 1.8 sp at 18 sp text = 0.1 em = 0.1 rem (root follows font size) → preference 0.2.
        assertEquals(0.2, ReaderSettingsMapper.letterSpacingFactor(1.8, 18), delta)
        assertEquals(-0.05, ReaderSettingsMapper.letterSpacingFactor(-0.5, 20), delta)
    }

    @Test
    fun `page margins are a factor of the 20 px gutter`() {
        assertEquals(1.2, ReaderSettingsMapper.pageMarginsFactor(24), delta)
        assertEquals(0.6, ReaderSettingsMapper.pageMarginsFactor(12), delta)
        assertEquals(2.8, ReaderSettingsMapper.pageMarginsFactor(56), delta)
    }

    @Test
    fun `theme colours, font and alignment are passed through`() {
        val settings = ReaderSettings(
            theme = ReadingTheme.SEPIA,
            font = BookFont.MUKTA_MALAR,
            align = ReaderTextAlign.CENTER,
        )
        val prefs = ReaderSettingsMapper.toEpubPreferences(settings, language = "en")
        assertEquals(Color(ReadingTheme.SEPIA.colors.page.toArgb()), prefs.backgroundColor)
        assertEquals(Color(ReadingTheme.SEPIA.colors.text.toArgb()), prefs.textColor)
        assertEquals(Theme.LIGHT, prefs.theme)
        assertEquals(FontFamily("Mukta Malar"), prefs.fontFamily)
        assertEquals(TextAlign.CENTER, prefs.textAlign)
        assertEquals(ColumnCount.ONE, prefs.columnCount)
        assertEquals(false, prefs.scroll)
    }

    @Test
    fun `dark reading themes use readium's dark theme`() {
        val prefs = ReaderSettingsMapper.toEpubPreferences(ReaderSettings(theme = ReadingTheme.NIGHT), "en")
        assertEquals(Theme.DARK, prefs.theme)
    }

    @Test
    fun `publisher styles stay on for untouched latin books`() {
        val prefs = ReaderSettingsMapper.toEpubPreferences(ReaderSettings.DEFAULT, "en")
        assertTrue(prefs.publisherStyles!!)
        assertNull(prefs.hyphens)
    }

    @Test
    fun `changing line height, letter spacing or alignment turns publisher styles off`() {
        listOf(
            ReaderSettings(lineHeight = 1.5),
            ReaderSettings(letterSpacingSp = 0.3),
            ReaderSettings(align = ReaderTextAlign.LEFT),
        ).forEach { settings ->
            assertFalse(ReaderSettingsMapper.toEpubPreferences(settings, "en").publisherStyles!!)
        }
    }

    @Test
    fun `tamil always uses reader typography, no hyphenation and tamil limits`() {
        val prefs = ReaderSettingsMapper.toEpubPreferences(
            ReaderSettings(lineHeight = 1.3, letterSpacingSp = -0.4),
            language = "ta",
        )
        assertFalse(prefs.publisherStyles!!)
        assertEquals(false, prefs.hyphens)
        assertEquals(1.6, prefs.lineHeight!!, delta)
        assertEquals(0.0, prefs.letterSpacing!!, delta)
    }
}

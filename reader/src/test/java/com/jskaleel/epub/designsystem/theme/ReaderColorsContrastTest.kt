package com.jskaleel.epub.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.jskaleel.epub.model.ReadingTheme
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertTrue
import org.junit.Test

/** CLAUDE.md §8: text contrast must be at least 4.5:1 in every theme. */
class ReaderColorsContrastTest {
    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun assertReadable(theme: ReadingTheme, name: String, fg: Color, bg: Color) {
        val ratio = contrast(fg, bg)
        assertTrue("$theme $name contrast was %.2f".format(ratio), ratio >= 4.5)
    }

    @Test
    fun `text, muted text and accent are readable on every surface`() {
        ReadingTheme.entries.forEach { theme ->
            val c = theme.colors
            listOf("page" to c.page, "sheet" to c.sheet, "chip" to c.chip).forEach { (surface, bg) ->
                assertReadable(theme, "text/$surface", c.text, bg)
                assertReadable(theme, "muted/$surface", c.muted, bg)
            }
            assertReadable(theme, "accent/page", c.accent, c.page)
            assertReadable(theme, "accent/sheet", c.accent, c.sheet)
            assertReadable(theme, "onAccent/accent", c.onAccent, c.accent)
        }
    }

    @Test
    fun `dark flag matches the theme`() {
        ReadingTheme.entries.forEach { assertTrue(it.colors.isDark == it.isDark) }
    }
}

/*
 * Chrome (top bar / bottom toolbar / sheets) colors, derived from the reading theme so the
 * frame around the page visually matches it — a dark theme shouldn't have a stark white
 * toolbar. This is intentionally separate from what Readium renders *inside* the page (that's
 * ReaderPreferenceMapper's job); this is purely for the Compose chrome drawn on top.
 */
package com.jskaleel.reader.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.jskaleel.reader.api.EpubReaderConfig
import com.jskaleel.reader.api.ReaderTheme

@Immutable
data class ChromeColors(
    val background: Color,
    val onBackground: Color,
    val onBackgroundMuted: Color,
    val surface: Color,
    val divider: Color,
    val accent: Color,
)

@Composable
fun rememberChromeColors(theme: ReaderTheme, accentArgb: Long): ChromeColors =
    remember(theme, accentArgb) {
        val accent = Color(accentArgb)
        when (theme) {
            ReaderTheme.LIGHT -> ChromeColors(
                background = Color(0xFFFFFFFF),
                onBackground = Color(0xFF1A1A1A),
                onBackgroundMuted = Color(0xFF6B6B6B),
                surface = Color(0xFFF7F5F2),
                divider = Color(0xFFE6E1DB),
                accent = accent,
            )

            ReaderTheme.SEPIA -> ChromeColors(
                background = Color(0xFFF4ECD8),
                onBackground = Color(0xFF3A2E1F),
                onBackgroundMuted = Color(0xFF7A6A52),
                surface = Color(0xFFEFE4C9),
                divider = Color(0xFFDDCFA9),
                accent = accent,
            )

            ReaderTheme.DARK -> ChromeColors(
                background = Color(0xFF1C1C1E),
                onBackground = Color(0xFFECECEC),
                onBackgroundMuted = Color(0xFF9A9A9A),
                surface = Color(0xFF2A2A2C),
                divider = Color(0xFF3A3A3C),
                accent = accent,
            )

            ReaderTheme.BLACK -> ChromeColors(
                background = Color(0xFF000000),
                onBackground = Color(0xFFE6E6E6),
                onBackgroundMuted = Color(0xFF8A8A8A),
                surface = Color(0xFF121212),
                divider = Color(0xFF272727),
                accent = accent,
            )
        }
    }

/** Convenience overload reading theme + accent straight off the launch config. */
@Composable
fun rememberChromeColors(config: EpubReaderConfig, theme: ReaderTheme): ChromeColors =
    rememberChromeColors(theme, config.accent)

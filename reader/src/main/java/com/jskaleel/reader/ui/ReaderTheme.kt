/*
 * Visual tokens for the chrome, derived from EpubReaderConfig.accent and the active ReaderTheme.
 * The chrome (bars, sheets) is tinted to match the reading surface so it feels like one app, as
 * in the FTE mockup (terracotta accent #C75B39, warm paper background).
 */
package com.jskaleel.reader.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.jskaleel.reader.api.ReaderTheme

@Immutable
data class ReaderColors(
    val accent: Color,
    val surface: Color,
    val onSurface: Color,
    val chrome: Color,
    val onChrome: Color,
    val subtle: Color,
    val divider: Color,
    val scrim: Color,
)

internal fun readerColors(accent: Long, theme: ReaderTheme): ReaderColors {
    val a = Color(accent)
    return when (theme) {
        ReaderTheme.LIGHT -> ReaderColors(
            accent = a,
            surface = Color(0xFFFBF7EF),
            onSurface = Color(0xFF20201E),
            chrome = Color(0xFFFFFFFF),
            onChrome = Color(0xFF2A2A28),
            subtle = Color(0xFF8A8578),
            divider = Color(0x14000000),
            scrim = Color(0x66000000),
        )
        ReaderTheme.SEPIA -> ReaderColors(
            accent = a,
            surface = Color(0xFFF4ECD8),
            onSurface = Color(0xFF3B3528),
            chrome = Color(0xFFF8F1DF),
            onChrome = Color(0xFF3B3528),
            subtle = Color(0xFF93896F),
            divider = Color(0x1A000000),
            scrim = Color(0x66000000),
        )
        ReaderTheme.DARK -> ReaderColors(
            accent = a,
            surface = Color(0xFF1C1B1A),
            onSurface = Color(0xFFE6E2D8),
            chrome = Color(0xFF262523),
            onChrome = Color(0xFFE6E2D8),
            subtle = Color(0xFF8C887E),
            divider = Color(0x1FFFFFFF),
            scrim = Color(0x80000000),
        )
        ReaderTheme.BLACK -> ReaderColors(
            accent = a,
            surface = Color(0xFF000000),
            onSurface = Color(0xFFD8D5CC),
            chrome = Color(0xFF101010),
            onChrome = Color(0xFFD8D5CC),
            subtle = Color(0xFF7C7A74),
            divider = Color(0x1FFFFFFF),
            scrim = Color(0x99000000),
        )
    }
}

/** Highlight palette shown in the selection popover (matches the mockup's four swatches). */
internal val HighlightSwatches = listOf(
    0xFFFFD54F, // amber
    0xFF80CBC4, // teal
    0xFFF48FB1, // pink
    0xFFA5D6A7, // green
)

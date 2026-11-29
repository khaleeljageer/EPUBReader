package com.jskaleel.epub.model

/** Reading theme (feature 13). Colours live in `designsystem.theme.ReaderColors`. */
internal enum class ReadingTheme(val isDark: Boolean) {
    PAPER(isDark = false),
    SEPIA(isDark = false),
    MINT(isDark = false),
    DUSK(isDark = true),
    NIGHT(isDark = true),
}

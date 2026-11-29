package com.jskaleel.epub.designsystem.theme

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignJustify
import androidx.compose.ui.graphics.vector.ImageVector
import com.jskaleel.epub.R
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.ReaderTextAlign
import com.jskaleel.epub.model.ReadingTheme

@get:StringRes
internal val ReadingTheme.labelRes: Int
    get() = when (this) {
        ReadingTheme.PAPER -> R.string.epub_theme_paper
        ReadingTheme.SEPIA -> R.string.epub_theme_sepia
        ReadingTheme.MINT -> R.string.epub_theme_mint
        ReadingTheme.DUSK -> R.string.epub_theme_dusk
        ReadingTheme.NIGHT -> R.string.epub_theme_night
    }

/** Colour names, so highlight colours never rely on colour alone (CLAUDE.md §8). */
@get:StringRes
internal val HighlightColor.labelRes: Int
    get() = when (this) {
        HighlightColor.YELLOW -> R.string.epub_highlight_yellow
        HighlightColor.GREEN -> R.string.epub_highlight_green
        HighlightColor.BLUE -> R.string.epub_highlight_blue
        HighlightColor.PINK -> R.string.epub_highlight_pink
    }

@get:StringRes
internal val ReaderTextAlign.labelRes: Int
    get() = when (this) {
        ReaderTextAlign.LEFT -> R.string.epub_align_left
        ReaderTextAlign.JUSTIFY -> R.string.epub_align_justify
        ReaderTextAlign.CENTER -> R.string.epub_align_center
        ReaderTextAlign.RIGHT -> R.string.epub_align_right
    }

internal val ReaderTextAlign.icon: ImageVector
    get() = when (this) {
        ReaderTextAlign.LEFT -> Icons.AutoMirrored.Rounded.FormatAlignLeft
        ReaderTextAlign.JUSTIFY -> Icons.Rounded.FormatAlignJustify
        ReaderTextAlign.CENTER -> Icons.Rounded.FormatAlignCenter
        ReaderTextAlign.RIGHT -> Icons.AutoMirrored.Rounded.FormatAlignRight
    }

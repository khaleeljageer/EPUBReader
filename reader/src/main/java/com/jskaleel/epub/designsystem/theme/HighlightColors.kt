package com.jskaleel.epub.designsystem.theme

import androidx.compose.ui.graphics.Color
import com.jskaleel.epub.model.HighlightColor

/** Solid colour for UI dots and swatches (CLAUDE.md §5.2). */
internal val HighlightColor.swatch: Color
    get() = when (this) {
        HighlightColor.YELLOW -> Color(0xFFF5C400)
        HighlightColor.GREEN -> Color(0xFF5CB85F)
        HighlightColor.BLUE -> Color(0xFF4A90E8)
        HighlightColor.PINK -> Color(0xFFE8689A)
    }

/** Translucent fill drawn behind highlighted book text, tuned per light/dark theme. */
internal fun HighlightColor.fill(isDarkTheme: Boolean): Color = if (isDarkTheme) {
    when (this) {
        HighlightColor.YELLOW -> Color(255, 208, 0).copy(alpha = 0.28f)
        HighlightColor.GREEN -> Color(90, 190, 100).copy(alpha = 0.30f)
        HighlightColor.BLUE -> Color(74, 144, 232).copy(alpha = 0.30f)
        HighlightColor.PINK -> Color(232, 104, 154).copy(alpha = 0.30f)
    }
} else {
    when (this) {
        HighlightColor.YELLOW -> Color(255, 208, 0).copy(alpha = 0.42f)
        HighlightColor.GREEN -> Color(76, 175, 80).copy(alpha = 0.28f)
        HighlightColor.BLUE -> Color(36, 120, 230).copy(alpha = 0.22f)
        HighlightColor.PINK -> Color(233, 84, 140).copy(alpha = 0.24f)
    }
}

/** Search hits: yellow at 0.55 alpha (text drawn semibold on top). */
internal val SearchHitFill: Color = Color(255, 208, 0).copy(alpha = 0.55f)

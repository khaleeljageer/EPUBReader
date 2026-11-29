package com.jskaleel.epub.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.jskaleel.epub.model.ReadingTheme

internal val LocalReaderColors = staticCompositionLocalOf { ReadingTheme.PAPER.colors }
internal val LocalReaderTypography = staticCompositionLocalOf { ReaderTypography() }

/** Access to the reader tokens: `ReaderTheme.colors.accent`, `ReaderTheme.typography.caption`. */
internal object ReaderTheme {
    val colors: ReaderColors
        @Composable get() = LocalReaderColors.current

    val typography: ReaderTypography
        @Composable get() = LocalReaderTypography.current
}

/**
 * Theme for everything inside the reader. The active [readingTheme] drives the page, bars and sheets, and
 * Material components through [toColorScheme]. Dynamic colour is never used.
 */
@Composable
internal fun EpubTheme(readingTheme: ReadingTheme = ReadingTheme.PAPER, content: @Composable () -> Unit) {
    val colors = readingTheme.colors
    val typography = remember { ReaderTypography() }
    CompositionLocalProvider(
        LocalReaderColors provides colors,
        LocalReaderTypography provides typography,
    ) {
        MaterialTheme(
            colorScheme = remember(colors) { colors.toColorScheme() },
            typography = remember(typography) { typography.toMaterialTypography() },
            shapes = ReaderShapes,
            content = content,
        )
    }
}

private val ReaderShapes = Shapes(
    small = RoundedCornerShape(Radius.chip),
    medium = RoundedCornerShape(Radius.chip),
    large = RoundedCornerShape(Radius.settingGroup),
    extraLarge = RoundedCornerShape(Radius.sheetTop),
)

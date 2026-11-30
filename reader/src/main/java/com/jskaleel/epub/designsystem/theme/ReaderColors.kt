package com.jskaleel.epub.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.jskaleel.epub.model.ReadingTheme

/** Every colour the reader chrome needs, derived from the active [ReadingTheme] (CLAUDE.md §5.1). */
@Immutable
internal data class ReaderColors(
    val page: Color,
    val text: Color,
    val muted: Color,
    val divider: Color,
    val chip: Color,
    val sheet: Color,
    val isDark: Boolean,
) {
    val accent: Color get() = if (isDark) AccentDark else AccentLight

    /** Selected chips, the Listen pill, stepper buttons, the active TTS sentence. */
    val accentTint: Color get() = if (isDark) AccentDark.copy(alpha = 0.16f) else AccentLight.copy(alpha = 0.10f)

    /** [accentTint] flattened over the page, for places that need an opaque colour. */
    val accentTintOpaque: Color get() = accentTint.compositeOver(page)

    /** Colour on top of a solid [accent] fill (the Play button, "Export notes"). */
    val onAccent: Color get() = if (isDark) Color(0xFF0B1A3D) else Color.White

    val selection: Color get() = AccentLight.copy(alpha = 0.22f)

    /** Neutral 1 dp ring around unselected theme swatches. */
    val swatchOutline: Color get() = Color(0x59808080)

    companion object {
        val AccentLight = Color(0xFF2457C5)
        val AccentDark = Color(0xFF9DB8FF)

        /** The dark floating text-selection bar (CLAUDE.md §6.5) is the same in every theme. */
        val SelectionBar = Color(0xFF1F1F1F)
        val SelectionBarDivider = Color(0xFF4A4A4A)
        val OnSelectionBar = Color.White

        /** Scrim behind the note editor sheet (38 % black). */
        val NoteScrim = Color.Black.copy(alpha = 0.38f)
    }
}

internal val ReadingTheme.colors: ReaderColors
    get() = when (this) {
        ReadingTheme.PAPER -> ReaderColors(
            page = Color(0xFFFFFFFF),
            text = Color(0xFF1F1F1F),
            muted = Color(0xFF666666),
            divider = Color(0xFFE3E3E3),
            chip = Color(0xFFF1F1F1),
            sheet = Color(0xFFFFFFFF),
            isDark = false,
        )

        ReadingTheme.SEPIA -> ReaderColors(
            page = Color(0xFFF5EDDC),
            text = Color(0xFF3A2E20),
            muted = Color(0xFF6E5B45),
            divider = Color(0xFFE2D4B8),
            chip = Color(0xFFEADDC3),
            sheet = Color(0xFFFBF6EA),
            isDark = false,
        )

        ReadingTheme.MINT -> ReaderColors(
            page = Color(0xFFE4EEE0),
            text = Color(0xFF22301F),
            muted = Color(0xFF4E5F48),
            divider = Color(0xFFCBDAC4),
            chip = Color(0xFFD4E3CD),
            sheet = Color(0xFFEEF5EB),
            isDark = false,
        )

        ReadingTheme.DUSK -> ReaderColors(
            page = Color(0xFF2A2C31),
            text = Color(0xFFDADBDD),
            muted = Color(0xFFA6A9B0),
            divider = Color(0xFF41444B),
            chip = Color(0xFF373A41),
            sheet = Color(0xFF33363C),
            isDark = true,
        )

        ReadingTheme.NIGHT -> ReaderColors(
            page = Color(0xFF000000),
            text = Color(0xFFC4C4C4),
            muted = Color(0xFF949494),
            divider = Color(0xFF2A2A2A),
            chip = Color(0xFF1E1E1E),
            sheet = Color(0xFF141414),
            isDark = true,
        )
    }

/** Material colour scheme so stock components (sheets, text fields, snackbars…) follow the reading theme. */
internal fun ReaderColors.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentTintOpaque,
        onPrimaryContainer = accent,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = accentTintOpaque,
        onSecondaryContainer = accent,
        tertiary = accent,
        onTertiary = onAccent,
        background = page,
        onBackground = text,
        surface = page,
        onSurface = text,
        surfaceVariant = chip,
        onSurfaceVariant = muted,
        surfaceTint = Color.Transparent,
        surfaceBright = sheet,
        surfaceDim = page,
        surfaceContainerLowest = page,
        surfaceContainerLow = sheet,
        surfaceContainer = sheet,
        surfaceContainerHigh = sheet,
        surfaceContainerHighest = chip,
        inverseSurface = text,
        inverseOnSurface = page,
        inversePrimary = if (isDark) ReaderColors.AccentLight else ReaderColors.AccentDark,
        outline = muted,
        outlineVariant = divider,
        scrim = Color.Black,
    )
}

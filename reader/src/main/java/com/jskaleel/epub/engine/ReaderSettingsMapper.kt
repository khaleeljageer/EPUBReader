package com.jskaleel.epub.engine

import androidx.compose.ui.graphics.toArgb
import com.jskaleel.epub.designsystem.theme.colors
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.model.ReaderTextAlign
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Color
import org.readium.r2.navigator.preferences.ColumnCount
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.TextAlign
import org.readium.r2.navigator.preferences.Theme

/**
 * Maps [ReaderSettings] onto Readium [EpubPreferences]. Every unit conversion lives here (CLAUDE.md §6.2).
 *
 * How Readium 3.4 / ReadiumCSS uses each value (checked against the navigator's bundled code and CSS):
 * - `fontSize` is a ratio applied as `--USER__fontSize: n%` on `:root`. The reader's 18 sp is 1.0.
 * - `lineHeight` is unitless and used as is.
 * - `letterSpacing` becomes `--USER__letterSpacing: (value / 2)rem`. Because the root font size follows
 *   `fontSize`, 1 rem is the current text size, so `value = 2 × letterSpacingSp / fontSizeSp`.
 * - `pageMargins` multiplies `--RS__pageGutter`, which the navigator configuration pins to [PAGE_GUTTER_PX]
 *   (ReadiumCSS would otherwise widen it on large screens), so `value = marginDp / PAGE_GUTTER_PX`.
 * - Line height, letter spacing and alignment only apply with `publisherStyles = false`.
 */
internal object ReaderSettingsMapper {
    const val BASE_FONT_SIZE_SP = 18.0
    const val PAGE_GUTTER_PX = 20.0

    fun toEpubPreferences(settings: ReaderSettings, language: String?): EpubPreferences {
        val isTamil = ReaderSettings.isTamil(language)
        val effective = settings.effectiveFor(language)
        val colors = effective.theme.colors
        return EpubPreferences(
            backgroundColor = Color(colors.page.toArgb()),
            textColor = Color(colors.text.toArgb()),
            theme = if (effective.theme.isDark) Theme.DARK else Theme.LIGHT,
            fontFamily = FontFamily(effective.font.familyName),
            fontSize = fontSizeRatio(effective.fontSizeSp),
            lineHeight = effective.lineHeight,
            letterSpacing = letterSpacingFactor(effective.letterSpacingSp, effective.fontSizeSp),
            pageMargins = pageMarginsFactor(effective.marginDp),
            textAlign = effective.align.toReadium(),
            publisherStyles = !needsUserTypography(effective, isTamil),
            // Tamil isn't hyphenated (CLAUDE.md §11); other languages keep the publisher's choice.
            hyphens = if (isTamil) false else null,
            scroll = false,
            columnCount = ColumnCount.ONE,
        )
    }

    fun fontSizeRatio(fontSizeSp: Int): Double = fontSizeSp / BASE_FONT_SIZE_SP

    fun letterSpacingFactor(letterSpacingSp: Double, fontSizeSp: Int): Double = 2 * letterSpacingSp / fontSizeSp

    fun pageMarginsFactor(marginDp: Int): Double = marginDp / PAGE_GUTTER_PX

    /**
     * Readium ignores line height, letter spacing and alignment while publisher styles are on. They are turned off
     * once the user changes any of them, and always for Tamil, whose 1.8 default line height must apply.
     */
    private fun needsUserTypography(settings: ReaderSettings, isTamil: Boolean): Boolean {
        val defaults = ReaderSettings.DEFAULT
        return isTamil ||
            settings.lineHeight != defaults.lineHeight ||
            settings.letterSpacingSp != defaults.letterSpacingSp ||
            settings.align != defaults.align
    }

    private fun ReaderTextAlign.toReadium(): TextAlign = when (this) {
        ReaderTextAlign.LEFT -> TextAlign.LEFT
        ReaderTextAlign.JUSTIFY -> TextAlign.JUSTIFY
        ReaderTextAlign.CENTER -> TextAlign.CENTER
        ReaderTextAlign.RIGHT -> TextAlign.RIGHT
    }
}

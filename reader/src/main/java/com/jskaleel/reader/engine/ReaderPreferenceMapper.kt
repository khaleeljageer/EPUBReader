/*
 * The translation layer between the minimal UI's காட்சி (display) controls and Readium's
 * EpubPreferences. This is the single place that knows how a "theme" / "font size" / "margin"
 * chosen in the sheet becomes an actual Readium setting. Keeping it isolated means the UI never
 * imports Readium preference types and the mapping can be unit-tested in isolation.
 *
 * Confirmed against readium-kotlin-toolkit 3.1.2 (org.readium.r2.navigator.epub.EpubPreferences
 * and org.readium.r2.navigator.preferences.*).
 */
package com.jskaleel.reader.engine

import com.jskaleel.reader.api.EpubReaderConfig
import com.jskaleel.reader.api.ReaderFontFamily
import com.jskaleel.reader.api.ReaderTextAlign
import com.jskaleel.reader.api.ReaderTheme
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.TextAlign
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.ExperimentalReadiumApi

/** Mutable UI-facing snapshot of the display sheet. The reader holds one of these in state. */
data class DisplaySettings(
    val theme: ReaderTheme,
    val fontFamily: ReaderFontFamily,
    val fontSizePt: Int,
    val lineHeight: Double,
    val textAlign: ReaderTextAlign,
    val margin: Double,
) {
    companion object {
        fun from(config: EpubReaderConfig) = DisplaySettings(
            theme = config.startTheme,
            fontFamily = config.fontFamily,
            fontSizePt = config.fontSizePt.coerceIn(FONT_MIN, FONT_MAX),
            lineHeight = config.lineHeight,
            textAlign = config.textAlign,
            margin = config.margin.coerceIn(0.0, 1.0),
        )

        const val FONT_MIN = 15
        const val FONT_MAX = 30
    }
}

@OptIn(ExperimentalReadiumApi::class)
internal object ReaderPreferenceMapper {

    /** Build EpubPreferences from a UI snapshot. Font size is expressed as a Readium scale. */
    fun toEpub(s: DisplaySettings): EpubPreferences = EpubPreferences(
        theme = when (s.theme) {
            ReaderTheme.LIGHT -> Theme.LIGHT
            ReaderTheme.SEPIA -> Theme.SEPIA
            // Readium ships LIGHT/SEPIA/DARK; BLACK reuses DARK with a darker background tint.
            ReaderTheme.DARK -> Theme.DARK
            ReaderTheme.BLACK -> Theme.DARK
        },
        fontSize = fontScale(s.fontSizePt),
        fontFamily = s.fontFamily.cssName?.let { FontFamily(it) },
        lineHeight = s.lineHeight,
        textAlign = when (s.textAlign) {
            ReaderTextAlign.START -> TextAlign.START
            ReaderTextAlign.JUSTIFY -> TextAlign.JUSTIFY
            ReaderTextAlign.CENTER -> TextAlign.CENTER
            ReaderTextAlign.END -> TextAlign.END
        },
        // Readium expresses horizontal whitespace as pageMargins (a multiplier). Map 0..1 → 0.5..2.
        pageMargins = 0.5 + s.margin * 1.5,
        // For BLACK theme, push the background to true black via a CSS override colour.
        backgroundColor = if (s.theme == ReaderTheme.BLACK) {
            org.readium.r2.navigator.preferences.Color(0xFF000000.toInt())
        } else null,
    )

    /**
     * The mockup slider is 15..30 pt. Readium's fontSize is a multiplier around 1.0
     * (1.0 ≈ publisher default ~16pt). Map linearly so 16pt ≈ 1.0.
     */
    private fun fontScale(pt: Int): Double = pt.coerceIn(DisplaySettings.FONT_MIN, DisplaySettings.FONT_MAX) / 16.0
}

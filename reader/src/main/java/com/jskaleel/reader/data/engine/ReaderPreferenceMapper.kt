/*
 * The only place that knows how a காட்சி (Display sheet) choice becomes an actual Readium
 * setting. Isolating it here means:
 *  - the domain layer never imports a Readium *navigator* type (only EpubPreferences, which
 *    is infrastructure-facing configuration, lives in data/engine alongside this),
 *  - the mapping is unit-testable with plain enum inputs and no Android/Readium runtime.
 *
 * Confirmed against readium-kotlin-toolkit 3.1.2
 * (org.readium.r2.navigator.epub.EpubPreferences, org.readium.r2.navigator.preferences.*).
 */
package com.jskaleel.reader.data.engine

import com.jskaleel.reader.api.ReaderFontFamily
import com.jskaleel.reader.api.ReaderLineHeight
import com.jskaleel.reader.api.ReaderMargin
import com.jskaleel.reader.api.ReaderTextAlign
import com.jskaleel.reader.api.ReaderTheme
import com.jskaleel.reader.domain.model.ReaderPreferences
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Color as ReadiumColor
import org.readium.r2.navigator.preferences.FontFamily as ReadiumFontFamily
import org.readium.r2.navigator.preferences.TextAlign as ReadiumTextAlign
import org.readium.r2.navigator.preferences.Theme as ReadiumTheme
import org.readium.r2.shared.ExperimentalReadiumApi

@OptIn(ExperimentalReadiumApi::class)
object ReaderPreferenceMapper {

    /** The mockup's font-size slider is 15..30pt; Readium's fontSize is a multiplier where ~1.0 ≈ 16pt. */
    private const val BASE_FONT_SIZE_PT = 16.0

    fun toEpub(prefs: ReaderPreferences): EpubPreferences = EpubPreferences(
        theme = when (prefs.theme) {
            ReaderTheme.LIGHT -> ReadiumTheme.LIGHT
            ReaderTheme.SEPIA -> ReadiumTheme.SEPIA
            // Readium ships LIGHT/SEPIA/DARK only; BLACK reuses DARK with a true-black override below.
            ReaderTheme.DARK -> ReadiumTheme.DARK
            ReaderTheme.BLACK -> ReadiumTheme.DARK
        },
        fontSize = fontScale(prefs.fontSizePt),
        fontFamily = prefs.fontFamily.toReadiumFontFamily(),
        lineHeight = prefs.lineHeight.toMultiplier(),
        textAlign = when (prefs.textAlign) {
            ReaderTextAlign.START -> ReadiumTextAlign.START
            ReaderTextAlign.JUSTIFY -> ReadiumTextAlign.JUSTIFY
            ReaderTextAlign.CENTER -> ReadiumTextAlign.CENTER
            ReaderTextAlign.END -> ReadiumTextAlign.END
        },
        // Readium expresses horizontal whitespace as a pageMargins multiplier.
        pageMargins = prefs.margin.toPageMarginsMultiplier(),
        // BLACK is "DARK + true-black background" rather than a distinct Readium theme.
        backgroundColor = if (prefs.theme == ReaderTheme.BLACK) {
            ReadiumColor(0xFF000000.toInt())
        } else {
            null
        },
    )

    private fun fontScale(pt: Int): Double =
        pt.coerceIn(ReaderPreferences.FONT_SIZE_MIN, ReaderPreferences.FONT_SIZE_MAX) / BASE_FONT_SIZE_PT

    private fun ReaderFontFamily.toReadiumFontFamily(): ReadiumFontFamily? = when (this) {
        ReaderFontFamily.ORIGINAL -> null // let the publication's own CSS font stand
        ReaderFontFamily.SANS -> ReadiumFontFamily.SANS_SERIF
        ReaderFontFamily.SERIF -> ReadiumFontFamily.SERIF
        // Bundled via addFontFamilyDeclaration in Phase 7; name matches the @font-face family.
        ReaderFontFamily.DYSLEXIC -> ReadiumFontFamily("OpenDyslexic")
    }

    private fun ReaderLineHeight.toMultiplier(): Double = when (this) {
        ReaderLineHeight.TIGHT -> 1.2
        ReaderLineHeight.NORMAL -> 1.5
        ReaderLineHeight.LOOSE -> 1.8
    }

    private fun ReaderMargin.toPageMarginsMultiplier(): Double = when (this) {
        ReaderMargin.SMALL -> 0.5
        ReaderMargin.MEDIUM -> 1.0
        ReaderMargin.LARGE -> 1.5
    }
}

/*
 * FreeTamilEbooks – minimal EPUB reader library.
 * Public configuration surface. Everything an integrating app can tune lives here.
 */
package com.jskaleel.reader.api

import androidx.compose.runtime.Immutable

/** Reading theme. Maps 1:1 to the mockup's தீம் options and to Readium's [Theme]. */
enum class ReaderTheme { LIGHT, SEPIA, DARK, BLACK }

/** Text block density. Maps to the mockup's காட்சி segmented control. */
enum class DisplayStyle { COMFORTABLE, COMPACT, CARDS }

/** Reflowable font family choices exposed in the காட்சி sheet. */
enum class ReaderFontFamily(val cssName: String?) {
    /** Publisher / book default. */
    ORIGINAL(null),
    SANS("Baloo Thambi 2"),
    SERIF("Catamaran"),
    DYSLEXIC("OpenDyslexic"),
}

enum class ReaderTextAlign { START, JUSTIFY, CENTER, END }

/** Which optional capabilities the chrome should surface. Trim to taste per host app. */
@Immutable
data class ReaderFeatures(
    val search: Boolean = true,
    val tableOfContents: Boolean = true,
    val bookmarks: Boolean = true,
    val highlights: Boolean = true,
    val notes: Boolean = true,
    val tts: Boolean = true,
    val brightnessControl: Boolean = true,
)

/**
 * Brand + default reading state. Immutable; pass once when launching the reader.
 * The accent default (#C75B39) and font come straight from the FTE mockup.
 */
@Immutable
data class EpubReaderConfig(
    val accent: Long = 0xFFC75B39,
    val startTheme: ReaderTheme = ReaderTheme.LIGHT,
    val displayStyle: DisplayStyle = DisplayStyle.COMFORTABLE,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.ORIGINAL,
    /** EPUB body font size in points; clamped to 15..30 to match the mockup slider. */
    val fontSizePt: Int = 19,
    /** 1.0 = compact, 1.4 = normal, 1.8 = relaxed. */
    val lineHeight: Double = 1.4,
    val textAlign: ReaderTextAlign = ReaderTextAlign.JUSTIFY,
    /** Page side margin scale 0..1 mapped to Readium page margins. */
    val margin: Double = 0.5,
    val features: ReaderFeatures = ReaderFeatures(),
    /**
     * Custom font assets served to the WebView, as Readium glob patterns relative to the
     * module assets folder, e.g. listOf("fonts/.*"). Bundle the .ttf/.otf under
     * src/main/assets/fonts and declare them here.
     */
    val servedAssetGlobs: List<String> = listOf("fonts/.*"),
)

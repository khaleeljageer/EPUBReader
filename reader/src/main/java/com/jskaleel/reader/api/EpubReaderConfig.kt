/*
 * Public configuration for the reader. This is the stable entry-point API: the host builds
 * an [EpubReaderConfig], the reader transports it through the launching Intent (Parcelable),
 * and it seeds initial display settings + gates optional features.
 *
 * Open/Closed: new capabilities are added as new fields with safe defaults or as new
 * [ReaderFeatures] flags, never by changing existing call sites.
 */
package com.jskaleel.reader.api

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** Terracotta accent from the mockup. */
const val DEFAULT_ACCENT: Long = 0xFFC75B39

/** Font-size bounds (pt) shown on the display sheet slider. */
const val FONT_SIZE_MIN: Int = 15
const val FONT_SIZE_MAX: Int = 30

@Parcelize
data class EpubReaderConfig(
    /** ARGB accent used across chrome and highlights. */
    val accent: Long = DEFAULT_ACCENT,
    val startTheme: ReaderTheme = ReaderTheme.LIGHT,
    val displayStyle: DisplayStyle = DisplayStyle.COMFORTABLE,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.ORIGINAL,
    val fontSizePt: Int = 18,
    val lineHeight: ReaderLineHeight = ReaderLineHeight.NORMAL,
    val textAlign: ReaderTextAlign = ReaderTextAlign.JUSTIFY,
    val margin: ReaderMargin = ReaderMargin.MEDIUM,
    /** Which optional features are available in this launch. */
    val features: ReaderFeatures = ReaderFeatures(),
    /**
     * Extra in-publication assets the navigator is allowed to serve (e.g. bundled Tamil
     * fonts injected via addFontFamilyDeclaration). Globs relative to module assets.
     */
    val servedAssetGlobs: List<String> = emptyList(),
) : Parcelable

@Parcelize
data class ReaderFeatures(
    val search: Boolean = true,
    val toc: Boolean = true,
    val bookmarks: Boolean = true,
    val highlights: Boolean = true,
    val notes: Boolean = true,
    val tts: Boolean = true,
    val brightness: Boolean = true,
    /** Center-tap immersive full-screen toggle (chrome + system bars). */
    val immersive: Boolean = true,
) : Parcelable

enum class ReaderTheme { LIGHT, SEPIA, DARK, BLACK }

enum class DisplayStyle { COMFORTABLE, COMPACT, CARDS }

enum class ReaderFontFamily { ORIGINAL, SANS, SERIF, DYSLEXIC }

enum class ReaderTextAlign { START, JUSTIFY, CENTER, END }

enum class ReaderLineHeight { TIGHT, NORMAL, LOOSE }

enum class ReaderMargin { SMALL, MEDIUM, LARGE }

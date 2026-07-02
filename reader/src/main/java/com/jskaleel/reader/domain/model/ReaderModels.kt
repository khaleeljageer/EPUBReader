/*
 * Domain models. Locators are carried as their Readium-serialized JSON string rather than
 * the Locator type itself — this keeps the domain/data boundary free of a Readium import
 * inside the persisted shape, while use cases and the presentation layer deserialize at
 * the point they actually need to call the navigator.
 */
package com.jskaleel.reader.domain.model

import com.jskaleel.reader.api.ReaderFontFamily
import com.jskaleel.reader.api.ReaderLineHeight
import com.jskaleel.reader.api.ReaderMargin
import com.jskaleel.reader.api.ReaderTextAlign
import com.jskaleel.reader.api.ReaderTheme

/** A persisted color highlight or underline over a text range. */
data class Highlight(
    val id: String,
    val bookId: String,
    val locatorJson: String,
    /** ARGB color, e.g. 0xFFFFD54FL. */
    val tint: Long,
    val style: HighlightStyle,
    /** Plain text of the selected range, shown in the குறிப்புகள் (Marks) list. */
    val quote: String,
    /** Optional attached note (the "Note" action in the selection popover). */
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

enum class HighlightStyle { HIGHLIGHT, UNDERLINE }

/** A page/position bookmark created from the top-bar bookmark toggle. */
data class Bookmark(
    val id: String,
    val bookId: String,
    val locatorJson: String,
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Per-book display preferences — the domain-level snapshot of the காட்சி (Display) sheet.
 * Deliberately mirrors [com.jskaleel.reader.api.EpubReaderConfig]'s enums so a config default
 * and a persisted preference are the same shape.
 */
data class ReaderPreferences(
    val theme: ReaderTheme,
    val fontFamily: ReaderFontFamily,
    val fontSizePt: Int,
    val lineHeight: ReaderLineHeight,
    val textAlign: ReaderTextAlign,
    val margin: ReaderMargin,
) {
    companion object {
        const val FONT_SIZE_MIN = 15
        const val FONT_SIZE_MAX = 30

        fun default(): ReaderPreferences = ReaderPreferences(
            theme = ReaderTheme.LIGHT,
            fontFamily = ReaderFontFamily.ORIGINAL,
            fontSizePt = 18,
            lineHeight = ReaderLineHeight.NORMAL,
            textAlign = ReaderTextAlign.JUSTIFY,
            margin = ReaderMargin.MEDIUM,
        )
    }
}

/**
 * The launch-time config's display values, reshaped as the same type persisted preferences
 * use. Passed as the `fallback` to [com.jskaleel.reader.domain.usecase.GetPreferencesUseCase] /
 * [com.jskaleel.reader.domain.usecase.ObservePreferencesUseCase] so a book's first-ever open
 * honors what the host configured, not [ReaderPreferences.default].
 */
fun com.jskaleel.reader.api.EpubReaderConfig.toReaderPreferences(): ReaderPreferences = ReaderPreferences(
    theme = startTheme,
    fontFamily = fontFamily,
    fontSizePt = fontSizePt,
    lineHeight = lineHeight,
    textAlign = textAlign,
    margin = margin,
)

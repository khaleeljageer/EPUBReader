/*
 * Parcelable transport for EpubReaderConfig so it can ride the launch Intent. Kept separate from
 * the public data class so the public API stays a plain Kotlin type.
 */
package com.jskaleel.reader.api

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
internal data class EpubReaderConfigParcel(
    val accent: Long,
    val theme: Int,
    val displayStyle: Int,
    val fontFamily: Int,
    val fontSizePt: Int,
    val lineHeight: Double,
    val textAlign: Int,
    val margin: Double,
    val search: Boolean,
    val toc: Boolean,
    val bookmarks: Boolean,
    val highlights: Boolean,
    val notes: Boolean,
    val tts: Boolean,
    val brightness: Boolean,
    val servedAssetGlobs: List<String>,
) : Parcelable {

    fun toConfig() = EpubReaderConfig(
        accent = accent,
        startTheme = ReaderTheme.entries[theme],
        displayStyle = DisplayStyle.entries[displayStyle],
        fontFamily = ReaderFontFamily.entries[fontFamily],
        fontSizePt = fontSizePt,
        lineHeight = lineHeight,
        textAlign = ReaderTextAlign.entries[textAlign],
        margin = margin,
        features = ReaderFeatures(search, toc, bookmarks, highlights, notes, tts, brightness),
        servedAssetGlobs = servedAssetGlobs,
    )

    companion object {
        fun from(c: EpubReaderConfig) = EpubReaderConfigParcel(
            accent = c.accent,
            theme = c.startTheme.ordinal,
            displayStyle = c.displayStyle.ordinal,
            fontFamily = c.fontFamily.ordinal,
            fontSizePt = c.fontSizePt,
            lineHeight = c.lineHeight,
            textAlign = c.textAlign.ordinal,
            margin = c.margin,
            search = c.features.search,
            toc = c.features.tableOfContents,
            bookmarks = c.features.bookmarks,
            highlights = c.features.highlights,
            notes = c.features.notes,
            tts = c.features.tts,
            brightness = c.features.brightnessControl,
            servedAssetGlobs = c.servedAssetGlobs,
        )
    }
}

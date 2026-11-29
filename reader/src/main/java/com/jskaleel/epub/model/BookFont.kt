package com.jskaleel.epub.model

/**
 * The only book fonts the reader offers (CLAUDE.md §5.3). [familyName] is the CSS font-family registered with
 * Readium; [assetPath] is the file under the library's assets.
 */
internal enum class BookFont(val familyName: String, val assetPath: String) {
    ARIMA_MADURAI("Arima Madurai", "epub_reader/fonts/arima_madurai.ttf"),
    HIND_MADURAI("Hind Madurai", "epub_reader/fonts/hind_madurai.ttf"),
    LOHIT_TAMIL("Lohit Tamil", "epub_reader/fonts/lohit_tamil.ttf"),
    MUKTA_MALAR("Mukta Malar", "epub_reader/fonts/mukta_malar.ttf"),
    ;

    companion object {
        val DEFAULT: BookFont = HIND_MADURAI
    }
}

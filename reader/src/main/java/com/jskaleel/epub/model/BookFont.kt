package com.jskaleel.epub.model

/**
 * The only book fonts the reader offers (CLAUDE.md §5.3). [familyName] is the CSS font-family registered with
 * Readium; [assetPath] is the file under the library's assets.
 */
internal enum class BookFont(val familyName: String, val assetPath: String) {
    HIND_MADURAI("Hind Madurai", "epub_reader/fonts/hind_madurai.ttf"),
    KORKAI("Korkai", "epub_reader/fonts/korkai.ttf"),
    MUKTA_MALAR("Mukta Malar", "epub_reader/fonts/mukta_malar.ttf"),
    NOTO_SANS_TAMIL("Noto Sans Tamil", "epub_reader/fonts/noto_sans_tamil.ttf"),
    NOTO_SERIF_TAMIL("Noto Serif Tamil", "epub_reader/fonts/noto_serif_tamil.ttf"),
    TIRO_TAMIL("Tiro Tamil", "epub_reader/fonts/tiro_tamil.ttf"),
    ;

    companion object {
        val DEFAULT: BookFont = HIND_MADURAI
    }
}

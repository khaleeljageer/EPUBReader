package com.jskaleel.epub.feature.search

import java.text.Normalizer
import java.util.Locale

/**
 * Text matching for the "Notes & highlights" scope, which searches Room rather than the book. Same rules as the
 * book search: Unicode NFC, case-insensitive, diacritics ignored except in Tamil (vowel signs are letters there).
 */
internal object TextMatcher {
    private val COMBINING_MARKS = Regex("\\p{Mn}+")

    fun nfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)

    /** Index of [query] in [text], or -1. */
    fun indexOf(text: String, query: String, ignoreDiacritics: Boolean, wholeWord: Boolean): Int {
        if (query.isBlank()) return -1
        val haystack = fold(text, ignoreDiacritics)
        val needle = fold(query.trim(), ignoreDiacritics)
        var from = 0
        while (true) {
            val index = haystack.indexOf(needle, from)
            if (index < 0) return -1
            if (!wholeWord || isWordBoundary(haystack, index, index + needle.length)) {
                return mapBack(text, index, ignoreDiacritics)
            }
            from = index + 1
        }
    }

    private fun fold(text: String, ignoreDiacritics: Boolean): String {
        val lower = nfc(text).lowercase(Locale.ROOT)
        if (!ignoreDiacritics) return lower
        return COMBINING_MARKS.replace(Normalizer.normalize(lower, Normalizer.Form.NFD), "")
    }

    private fun isWordBoundary(text: String, start: Int, end: Int): Boolean {
        val before = text.getOrNull(start - 1)
        val after = text.getOrNull(end)
        return (before == null || !before.isLetterOrDigit()) && (after == null || !after.isLetterOrDigit())
    }

    /** Folding without diacritics can shorten the text; find the matching index in the original. */
    private fun mapBack(original: String, foldedIndex: Int, ignoreDiacritics: Boolean): Int {
        if (!ignoreDiacritics) return foldedIndex
        var folded = 0
        original.forEachIndexed { i, _ ->
            if (folded >= foldedIndex) return i
            folded += fold(original.substring(i, i + 1), true).length
        }
        return original.length
    }
}

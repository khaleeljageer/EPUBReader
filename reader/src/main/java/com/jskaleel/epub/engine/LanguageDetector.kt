package com.jskaleel.epub.engine

/**
 * Picks the language the reader treats a book as. Many Tamil EPUBs declare `en` (a converter default), which
 * would switch off the Tamil typography rules and Tamil voices. When the book's own text — title, authors and
 * table of contents — is mostly in an Indic script, that script's language wins over the declared one.
 */
internal object LanguageDetector {
    private const val MIN_SCRIPT_SHARE = 0.3

    private val scripts = listOf(
        Script("ta", 0x0B80..0x0BFF),
        Script("hi", 0x0900..0x097F),
        Script("te", 0x0C00..0x0C7F),
        Script("kn", 0x0C80..0x0CFF),
        Script("ml", 0x0D00..0x0D7F),
        Script("bn", 0x0980..0x09FF),
    )

    fun detect(declared: String?, samples: List<String>): String? {
        val text = samples.joinToString(" ")
        var letters = 0
        val counts = IntArray(scripts.size)
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            if (Character.isLetter(codePoint) || Character.getType(codePoint) == Character.NON_SPACING_MARK.toInt()) {
                letters++
                scripts.forEachIndexed { i, script -> if (codePoint in script.range) counts[i]++ }
            }
            index += Character.charCount(codePoint)
        }
        if (letters == 0) return declared
        val best = counts.indices.maxBy { counts[it] }
        val share = counts[best].toDouble() / letters
        val detected = scripts[best].language
        return when {
            share < MIN_SCRIPT_SHARE -> declared
            declared?.substringBefore('-')?.lowercase() == detected -> declared
            else -> detected
        }
    }

    private class Script(val language: String, val range: IntRange)
}

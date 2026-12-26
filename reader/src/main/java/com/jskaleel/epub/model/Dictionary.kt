package com.jskaleel.epub.model

import java.text.Normalizer

/** What a dictionary says about [word]. */
internal data class DictionaryResult(
    val word: String,
    /** Meanings grouped by subject, general use first. */
    val groups: List<MeaningGroup>,
    /** Full lexicon articles (pronunciation, grammar, numbered senses with quotations), as plain text. */
    val articles: List<String>,
) {
    val isEmpty: Boolean get() = groups.isEmpty() && articles.isEmpty()
}

/** The meanings of a word in one subject, e.g. "பொது · general". */
internal data class MeaningGroup(val subject: String, val meanings: List<String>)

private const val MAX_TERM_WORDS = 3
private const val MAX_TERM_LENGTH = 60
private val INVISIBLE = Regex("[\\u00AD\\u200B-\\u200D\\u2060\\uFEFF]")
private val NOT_IN_WORDS = Regex("[^\\p{L}\\p{M}\\p{Nd}']+")

/**
 * The dictionary term in selected text: the word without the punctuation around it, or a phrase of up to three words.
 * Null when there is nothing to look up (a longer passage, or no letters).
 */
internal fun dictionaryTerm(selectedText: String): String? {
    val term = Normalizer.normalize(selectedText, Normalizer.Form.NFC)
        .replace(INVISIBLE, "")
        .replace('’', '\'')
        .replace(NOT_IN_WORDS, " ")
        .trim { it == ' ' || it == '\'' }
    return term.takeIf {
        it.length <= MAX_TERM_LENGTH && it.any(Char::isLetter) && it.split(' ').size <= MAX_TERM_WORDS
    }
}

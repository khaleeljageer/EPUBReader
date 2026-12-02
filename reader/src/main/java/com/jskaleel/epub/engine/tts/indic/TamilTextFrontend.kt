package com.jskaleel.epub.engine.tts.indic

import java.text.Normalizer

/**
 * Raw book text -> the exact characters the indic-tiny-tts Tamil model reads, split into synthesis chunks.
 *
 * A Kotlin port of the parts of the model's Python frontend (`textnorm.normalize_for_inference`, MIT) that matter for
 * Tamil books: NFC, cardinal and decimal numbers in Tamil words (lakh/crore, fused thousands), `%` and `₹`, the
 * pause-like punctuation map and the vocabulary fit. English (Latin-script) words are read in Tamil script by
 * [latin] (the reference "translit" reading); without it, short all-caps acronyms are spelled and other Latin words
 * are skipped.
 */
internal class TamilTextFrontend(private val vocab: Set<Char>, private val latin: TamilLatinReader? = null) {

    fun normalize(text: String): String {
        var s = Normalizer.normalize(text, Normalizer.Form.NFC).replace("\u200C", "").replace("\u200D", "")
        s = BY_SIGN.replace(s, " × ")
        if (latin != null) s = latin.read(WHITESPACE.replace(s, " "))
        for ((from, to) in PUNCTUATION) s = s.replace(from, to)
        s = DATE.replace(s) { m -> readDate(m) ?: m.value }
        s = SLASH.replace(s, " அல்லது ")
        for ((symbol, word) in SYMBOLS) s = s.replace(symbol, word)
        s = MARKUP.replace(s, " ")
        s = NUMBER.replace(s) { m -> readNumber(m) }
        s = LATIN_WORD.replace(s) { m -> readLatin(m.value) }
        return fitVocab(s)
    }

    /**
     * Sentence chunks of at most [MAX_CHUNK] characters, split at commas (then spaces) when longer. With
     * [firstMaxChunk] the first chunk is kept shorter, so its audio is ready sooner.
     */
    fun chunks(normalized: String, maxChunk: Int = MAX_CHUNK, firstMaxChunk: Int = maxChunk): List<String> {
        val out = mutableListOf<String>()
        for (part in SENTENCE_END.split(normalized)) {
            var sentence = part
            while (sentence.length > (if (out.isEmpty()) firstMaxChunk else maxChunk)) {
                val limit = if (out.isEmpty()) firstMaxChunk else maxChunk
                var cut = sentence.lastIndexOf(',', limit - 1)
                cut = if (cut > 0) cut + 1 else sentence.lastIndexOf(' ', limit - 1)
                if (cut <= 0) cut = limit
                out += sentence.substring(0, cut).trim()
                sentence = sentence.substring(cut).trim()
            }
            out += sentence.trim()
        }
        return out.filter { chunk -> chunk.any { it.isLetter() } }
    }

    private fun fitVocab(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val pause = PAUSE_LIKE[ch]
            when {
                ch in vocab || ch == ' ' -> sb.append(ch)
                pause != null && pause in vocab -> sb.append(pause)
                else -> sb.append(' ')
            }
        }
        return WHITESPACE.replace(sb, " ").trim()
    }

    private fun readNumber(m: MatchResult): String {
        val rupee = m.groups[1] != null
        val whole = m.groups[2]!!.value.replace(",", "")
        val fraction = m.groups[3]?.value
        val percent = m.groups[4] != null
        val value = whole.toLongOrNull() ?: return m.value
        val words = buildString {
            append(if (value >= MAX_CARDINAL) whole.map { UNITS[it - '0'] }.joinToString(" ") else cardinal(value))
            if (fraction != null) {
                append(' ').append(POINT)
                fraction.forEach { append(' ').append(UNITS[it - '0']) }
            }
            if (percent) append(' ').append(PERCENT)
            if (rupee) append(' ').append(RUPEES)
        }
        return words
    }

    /** dd.mm.yyyy, dd/mm/yyyy, dd-mm-yyyy (or a 2-digit year) -> "<month> <day>ஆம் தேதி <year>". */
    private fun readDate(m: MatchResult): String? {
        val (d, mo, y) = m.destructured
        val day = d.toInt()
        val month = mo.toInt()
        if (day !in 1..31 || month !in 1..12) return null
        return "${MONTHS[month - 1]} ${ordinal(day)} தேதி ${cardinal(y.toLong())}"
    }

    private fun readLatin(word: String): String = if (word.length <= MAX_ACRONYM && word.all { it in 'A'..'Z' }) {
        " " + word.map { LETTER_NAMES[it - 'A'] }.joinToString(" ") + " "
    } else {
        " "
    }

    companion object {
        const val MAX_CHUNK = 250
        private const val MAX_ACRONYM = 5
        private const val MAX_CARDINAL = 1_000_000_000L

        private val SENTENCE_END = Regex("(?<=[।?!.])\\s+")
        private val WHITESPACE = Regex("\\s+")
        private val LATIN_WORD = Regex("[A-Za-z]+")

        /** `₹`? digits (with Indian or Western grouping) `.digits`? `%`? */
        private val NUMBER = Regex("(₹\\s?)?(\\d{1,3}(?:,\\d{2,3})+(?!\\d)|\\d+)(?:\\.(\\d+))?(%)?")

        /** Rewrites the reference frontend applies before fitting the vocabulary. */
        private val PUNCTUATION = listOf("…" to ".", "—" to "-", "«" to "\"", "»" to "\"")
        private val SLASH = Regex("\\s*/\\s*")

        /** 20x1, 8 X 10: "by" (read as ×). */
        private val BY_SIGN = Regex("(?<=\\d)\\s*[xX×]\\s*(?=\\d)")

        /** Symbols the reference cleaner reads as words; `=` and markup are removed. */
        private val SYMBOLS = listOf(
            "&" to " அண்ட் ",
            "+" to " பிளஸ் ",
            "×" to " பை ",
            "@" to " அட் த ரேட் ",
            "=" to " ",
        )
        private val MARKUP = Regex("[<>_*#~^{}\\\\`]")

        private val DATE = Regex("(?<![\\d.])(\\d{1,2})[./-](\\d{1,2})[./-](\\d{4}|\\d{2})(?!\\d)")
        private val MONTHS =
            "ஜனவரி பிப்ரவரி மார்ச் ஏப்ரல் மே ஜூன் ஜூலை ஆகஸ்ட் செப்டம்பர் அக்டோபர் நவம்பர் டிசம்பர்".split(' ')

        private val PAUSE_LIKE = mapOf(':' to ',', ';' to ',', '…' to '.', '–' to ',', '—' to ',')

        private const val POINT = "புள்ளி"
        private const val PERCENT = "சதவீதம்"
        private const val RUPEES = "ரூபாய்"

        private val BASE = (
            "பூஜ்ஜியம் ஒன்று இரண்டு மூன்று நான்கு ஐந்து ஆறு ஏழு எட்டு ஒன்பது " +
                "பத்து பதினொன்று பன்னிரண்டு பதின்மூன்று பதினான்கு பதினைந்து பதினாறு பதினேழு பதினெட்டு பத்தொன்பது"
            ).split(' ')
        private val TENS = "இருபது முப்பது நாற்பது ஐம்பது அறுபது எழுபது எண்பது தொண்ணூறு".split(' ')
        private val TENS_OBLIQUE = "இருபத்து முப்பத்து நாற்பத்து ஐம்பத்து அறுபத்து எழுபத்து எண்பத்து தொண்ணூற்று".split(
            ' ',
        )

        /** 0–99 in words. */
        val UNITS: List<String> = buildList {
            addAll(BASE)
            TENS.forEachIndexed { i, ten ->
                add(ten)
                for (u in 1..9) add("${TENS_OBLIQUE[i]} ${BASE[u]}")
            }
        }

        private val HUNDREDS = "நூறு இருநூறு முந்நூறு நானூறு ஐநூறு அறுநூறு எழுநூறு எண்ணூறு தொள்ளாயிரம்".split(' ')
        private val HUNDREDS_OBLIQUE =
            "நூற்று இருநூற்று முந்நூற்று நானூற்று ஐநூற்று அறுநூற்று எழுநூற்று எண்ணூற்று தொள்ளாயிரத்து".split(' ')

        /** English letter names in Tamil script, for acronyms. */
        private val LETTER_NAMES = (
            "ஏ பி சி டி இ எஃப் ஜி எச் ஐ ஜே கே எல் எம் என் ஓ பி க்யூ ஆர் எஸ் டி யூ வி டபிள்யூ எக்ஸ் ஒய் இசட்"
            ).split(' ')

        /** ஆறு -> ஆறாம், முப்பத்து ஒன்று -> முப்பத்து ஒன்றாம். */
        fun ordinal(n: Int): String = cardinal(n.toLong()).removeSuffix("ு") + "ாம்"

        /** Tamil cardinal for 0 ≤ [n] < 10⁹, as the reference frontend reads it. */
        fun cardinal(n: Long): String {
            if (n < 100) return UNITS[n.toInt()]
            val crore = (n / 10_000_000).toInt()
            val lakh = (n / 100_000 % 100).toInt()
            val thousand = (n / 1000 % 100).toInt()
            val hundred = (n / 100 % 10).toInt()
            val rest = (n % 100).toInt()
            val parts = listOf(crore, lakh, thousand, hundred, rest)
            val words = mutableListOf<String>()
            parts.forEachIndexed { i, value ->
                if (value == 0) return@forEachIndexed
                val final = parts.drop(i + 1).all { it == 0 }
                words += when (i) {
                    0 -> scale(value, "கோடி", "கோடியே", final)
                    1 -> scale(value, "லட்சம்", "லட்சத்து", final)
                    2 -> thousands(value, final)
                    3 -> if (final) HUNDREDS[value - 1] else HUNDREDS_OBLIQUE[value - 1]
                    else -> UNITS[value]
                }
            }
            return words.joinToString(" ")
        }

        private fun scale(value: Int, finalWord: String, oblique: String, final: Boolean): String {
            val multiplier = if (value == 1) "ஒரு" else cardinal(value.toLong())
            return "$multiplier ${if (final) finalWord else oblique}"
        }

        /** Fused thousands: நான்கு -> நான்காயிரம், with ஆயிரம் (1) and ஐயாயிரம் (5) as special cases. */
        private fun thousands(value: Int, final: Boolean): String = when (value) {
            1 -> if (final) "ஆயிரம்" else "ஆயிரத்து"
            5 -> if (final) "ஐயாயிரம்" else "ஐயாயிரத்து"
            else -> UNITS[value].removeSuffix("ு") + if (final) "ாயிரம்" else "ாயிரத்து"
        }
    }
}

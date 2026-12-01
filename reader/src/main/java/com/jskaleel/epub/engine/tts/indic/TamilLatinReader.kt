package com.jskaleel.epub.engine.tts.indic

import java.io.InputStream
import java.text.Normalizer

/**
 * Reads the English (Latin-script) words of Tamil text in Tamil script, so the natural voice says them instead of
 * skipping them ("IT துறை", "(Chartered Accountants)", "gmail.com").
 *
 * A Kotlin port of the reference frontend's `textnorm.latin` / `_translit` (translit-1.2, MIT) for Tamil, the
 * "translit" reading the model was trained with: each Latin word is looked up (lower-cased) in the frozen lexicon
 * (`assets/epub_reader/tts/latin_ta.tsv`, 13 k words from IndicXlit and CMUdict, see
 * `licenses/indic-tts-translit-NOTICE.txt`); a miss with no vowel letter is spelled with English letter names
 * (HDFC), anything else goes through the rule-based fallback. Words read as letters are spaced (எம் எஸ்).
 *
 * Runs before the number and punctuation passes of [TamilTextFrontend]: digits stay digits here.
 */
internal class TamilLatinReader(private val lexicon: Map<String, String>) {

    /** [text] (NFC) with every Latin word replaced by its Tamil reading. */
    fun read(text: String): String {
        if (!ANY_LATIN.containsMatchIn(text)) return text
        val out = StringBuilder(text.length + 16)
        var pos = 0
        for (special in urlEmailSpans(text)) {
            out.append(readPlain(text.substring(pos, special.first)))
            out.append(pad(readUrl(text.substring(special.first, special.last + 1)), text, special))
            pos = special.last + 1
        }
        out.append(readPlain(text.substring(pos)))
        return out.toString()
    }

    /** Per whitespace token, as the reference does. */
    private fun readPlain(segment: String): String = TOKEN.replace(segment) { m ->
        val tok = m.value
        when {
            !ANY_LATIN.containsMatchIn(tok) -> tok
            tok.any { it in '0'..'9' } -> mixedPiece(tok)
            else -> wordPiece(tok)
        }
    }

    /** A digit-free token holding Latin. */
    private fun wordPiece(tok: String): String {
        lexicon[tok]?.let { return ttsOf(it, tok) } // the whole token is a lexicon key
        val f = foldLatin(tok)
        if (!HAS_LATIN.containsMatchIn(f)) return f
        GLOSS.matchEntire(f)?.let { m ->
            // Latin glued to Tamil text ("phoneல்", "fileஃபைல்"): the Tamil gloss of the word is kept once.
            val latinFirst = m.groups[1] != null
            val latin = if (latinFirst) m.groupValues[1] else m.groupValues[4]
            val native = if (latinFirst) m.groupValues[2] else m.groupValues[3]
            val (label, tts) = run(latin)
            return when {
                label == native -> native
                latinFirst -> tts + native
                else -> native + tts
            }
        }
        val dotted = DOTTED.findAll(f).map { it.groups[1]!!.range }.toList()
        val sb = StringBuilder()
        var pos = 0
        for (r in LATIN_RUN.findAll(f)) {
            var between = f.substring(pos, r.range.first)
            if (between == "." && dotted.any { pos in it }) between = " " // U.P.I -> letter names, spaced
            sb.append(between).append(run(r.value).second)
            pos = r.range.last + 1
        }
        return sb.append(f.substring(pos)).toString()
    }

    /** A token that glues digits to Latin (4G, COVID-19, MP3, 21st, 10am). Digits are left for the number pass. */
    private fun mixedPiece(tok: String): String {
        val f = foldLatin(tok)
        // (type, tts): 'd' digits, 'l' Latin, 'o' other
        val parts = mutableListOf<Pair<Char, String>>()
        var pos = 0
        for (m in MIXED_PART.findAll(f)) {
            if (m.range.first > pos) parts += 'o' to f.substring(pos, m.range.first)
            val raw = m.value
            parts += if (raw[0].isDigit()) {
                'd' to raw
            } else {
                val afterDigit = m.range.first > 0 && f[m.range.first - 1].isDigit()
                val tts = when {
                    afterDigit && ORDINAL_SUFFIX.matches(raw) -> ""

                    // 21st -> the cardinal, as the reference
                    afterDigit && AM_PM.matches(raw) -> spacedLetters(raw.lowercase())

                    else -> run(raw).second
                }
                'l' to tts
            }
            pos = m.range.last + 1
        }
        if (pos < f.length) parts += 'o' to f.substring(pos)
        val sb = StringBuilder()
        parts.forEachIndexed { i, (type, tts) ->
            val prev = parts.getOrNull(i - 1)
            when {
                prev != null && setOf(prev.first, type) == setOf('d', 'l') -> {
                    val latin = if (type == 'l') tts else prev.second
                    if (latin.isNotEmpty()) sb.append(' ')
                }

                // COVID-19 -> COVID 19
                type == 'd' && prev?.first == 'o' && prev.second == "-" && parts.getOrNull(i - 2)?.first == 'l' ->
                    sb.setCharAt(sb.length - 1, ' ')
            }
            sb.append(tts)
        }
        return sb.toString()
    }

    /** A URL or e-mail: scheme dropped, www spelled, separators said ("dot", "at"), digit runs as numbers. */
    private fun readUrl(u: String): String {
        val body = SCHEME.replaceFirst(u, "")
        val words = URL_PART.findAll(body).mapNotNull { m ->
            val p = m.value
            when {
                p[0] in 'A'..'Z' || p[0] in 'a'..'z' ->
                    if (p.lowercase() == "www") spacedLetters("www") else run(p).second

                p[0].isDigit() -> p

                else -> URL_SEPARATORS[p]?.let { run(it).second }
            }
        }
        return words.joinToString(" ")
    }

    /** A space between a reading and a neighbour that is a letter, mark or digit but not Tamil. */
    private fun pad(piece: String, text: String, range: IntRange): String {
        fun foreign(ch: Char?) = ch != null && (ch.isLetterOrDigit() || Character.getType(ch) in MARKS) &&
            Character.UnicodeScript.of(ch.code) != Character.UnicodeScript.TAMIL
        val before = if (foreign(text.getOrNull(range.first - 1))) " " else ""
        val after = if (foreign(text.getOrNull(range.last + 1))) " " else ""
        return before + piece + after
    }

    /** (label, tts) of one Latin run (letters and internal apostrophes). */
    private fun run(run: String): Pair<String, String> {
        val w = run.lowercase()
        lexicon[w]?.let { return it to ttsOf(it, w) }
        val bare = w.replace("'", "")
        val hit = when {
            bare != w && bare in lexicon -> lexicon.getValue(bare)
            bare.isEmpty() -> ""
            bare.length == 1 || bare.none { it in VOWEL_LETTERS } -> spellLetters(bare)
            else -> TamilLatinRules.translit(bare)
        }
        return hit to ttsOf(hit, bare)
    }

    /** A reading that is the word spelled letter by letter is said with the letter names apart (A3). */
    private fun ttsOf(native: String, key: String): String {
        val letters = key.replace("'", "")
        return if (letters.length > 1 && letters.all { it in 'a'..'z' } && native == spellLetters(letters)) {
            spacedLetters(letters)
        } else {
            native
        }
    }

    private fun urlEmailSpans(text: String): List<IntRange> {
        if ('@' !in text && "www" !in text.lowercase() && "://" !in text) return emptyList()
        val urls = URL.findAll(text).map { m ->
            var end = m.range.last
            while (end > m.range.first && text[end] in URL_TRAIL) end--
            m.range.first..end
        }.toList()
        var masked = text
        for (r in urls) masked = masked.replaceRange(r, " ".repeat(r.last - r.first + 1))
        val emails = if ('@' in text) {
            EMAIL.findAll(masked).filter { isHandle(it.value) }.map { it.range }.toList()
        } else {
            emptyList()
        }
        return (urls + emails).sortedBy { it.first }
    }

    /** An e-mail or a handle: some ASCII local part and a dotted domain, or a long digit local part (UPI). */
    private fun isHandle(s: String): Boolean {
        val (local, domain) = s.substringBefore('@') to s.substringAfter('@')
        if (local.isEmpty()) return false
        return '.' in domain || local.count { it.isDigit() } >= HANDLE_MIN_DIGITS || local.any { it.isLetter() }
    }

    companion object {
        /** The lexicon file, in the reader's assets. */
        const val ASSET = "epub_reader/tts/latin_ta.tsv"
        private const val VERSION = "translit-1.2"
        private const val HANDLE_MIN_DIGITS = 7
        private val MARKS = setOf(
            Character.NON_SPACING_MARK.toInt(),
            Character.COMBINING_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt(),
        )

        /** Reads the `latin<TAB>native<TAB>source` lexicon (the reference `lexicon/ta.tsv.gz`, unzipped). */
        fun load(input: InputStream): TamilLatinReader {
            val lexicon = HashMap<String, String>(16_384)
            input.bufferedReader(Charsets.UTF_8).useLines { lines ->
                val it = lines.iterator()
                val header = if (it.hasNext()) it.next() else ""
                require(header.startsWith("#") && VERSION in header) { "unexpected lexicon header: $header" }
                for (line in it) {
                    val tab = line.indexOf('\t')
                    if (tab <= 0 || line.startsWith("#")) continue
                    val end = line.indexOf('\t', tab + 1).let { e -> if (e < 0) line.length else e }
                    lexicon[line.substring(0, tab)] = line.substring(tab + 1, end)
                }
            }
            return TamilLatinReader(lexicon)
        }

        /** English letter names in Tamil script, A–Z (the reference `LETTERS["ta"]`). */
        private val LETTERS = listOf(
            "ஏ", "பி", "சி", "டி", "ஈ", "எஃப்", "ஜி", "எச்", "ஐ", "ஜே", "கே", "எல்", "எம்",
            "என்", "ஓ", "பி", "கியூ", "ஆர்", "எஸ்", "டி", "யூ", "வி", "டபிள்யூ", "எக்ஸ்", "வை", "இசட்",
        ).map { Normalizer.normalize(it, Normalizer.Form.NFC) }

        fun spellLetters(word: String): String = word.filter {
            it in 'a'..'z'
        }.map { LETTERS[it - 'a'] }.joinToString("")
        fun spacedLetters(word: String): String =
            word.filter { it in 'a'..'z' }.map { LETTERS[it - 'a'] }.joinToString(" ")

        private val VOWEL_LETTERS = "aeiouy".toSet()
        private val TOKEN = Regex("\\S+")
        private val HAS_LATIN = Regex("[A-Za-z]")
        private val ANY_LATIN = Regex("[A-Za-zÀ-ɏḀ-ỿ]")
        private val LATIN_RUN = Regex("[A-Za-z]+(?:'[A-Za-z]+)*")
        private val MIXED_PART = Regex("[0-9]+|[A-Za-z]+(?:'[A-Za-z]+)*")
        private val GLOSS =
            Regex("^(?:([A-Za-z]+(?:'[A-Za-z]+)*)([^\\x00-\\x7f]+)|([^\\x00-\\x7f]+)([A-Za-z]+(?:'[A-Za-z]+)*))$")
        private val DOTTED = Regex("(?<![A-Za-z.])((?:[A-Z]\\.)+[A-Z])(?![A-Za-z])")
        private val ORDINAL_SUFFIX = Regex("(?i)st|nd|rd|th")
        private val AM_PM = Regex("(?i)am|pm")
        private val SCHEME = Regex("^(?i)https?://")
        private val URL = Regex("(?i)(?<![A-Za-z0-9])(?:https?://|www\\.)[!-~]+")
        private val URL_TRAIL = ".,;:!?'\")]}".toSet()
        private val EMAIL = Regex("[A-Za-z0-9._%+-]*@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*")
        private val URL_PART = Regex("[A-Za-z]+|[0-9]+|[^A-Za-z0-9]")
        private val URL_SEPARATORS =
            mapOf("." to "dot", "@" to "at", "/" to "slash", "-" to "dash", "_" to "underscore", ":" to "colon")

        /** Latin letters NFKD does not reduce to ASCII. */
        private val LATIN_EXTRA = mapOf(
            'ß' to "ss", 'æ' to "ae", 'Æ' to "ae", 'œ' to "oe", 'Œ' to "oe", 'ø' to "o", 'Ø' to "o",
            'đ' to "d", 'Đ' to "d", 'ł' to "l", 'Ł' to "l", 'ı' to "i", 'ð' to "d", 'Þ' to "th", 'þ' to "th",
        )

        /** Accented Latin folded to ASCII (café -> cafe); other characters unchanged. */
        private fun foldLatin(token: String): String {
            if (token.all { it.code < 0x80 }) return token
            val sb = StringBuilder(token.length)
            for (ch in token) {
                val latin = ch.isLetter() && Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.LATIN
                when {
                    ch.code < 0x80 || !latin -> sb.append(ch)

                    else -> sb.append(
                        LATIN_EXTRA[ch]
                            ?: Normalizer.normalize(ch.toString(), Normalizer.Form.NFKD).filter { it.code < 0x80 }
                                .ifEmpty { ch.toString() },
                    )
                }
            }
            return sb.toString()
        }
    }
}

/**
 * The reference rule-based fallback (`_translit/rules.py`) for Tamil: a Latin word parsed greedily into consonant
 * and vowel units (romanised-Hindi conventions plus c=s before e/i/y, x=ks, q=k, final y=ii, doubled consonants
 * collapsed), rendered in Tamil script. Approximate; only for words the lexicon lacks.
 */
internal object TamilLatinRules {
    private const val VIRAMA = '்'

    private val CONS = mapOf(
        "k" to "க", "kh" to "க", "g" to "க", "gh" to "க", "ch" to "ச", "chh" to "ச", "j" to "ஜ", "jh" to "ஜ",
        "z" to "ஜ", "t" to "ட", "d" to "ட", "th" to "த", "dh" to "த", "dd" to "த", "n" to "ன", "p" to "ப",
        "ph" to "ப", "b" to "ப", "bh" to "ப", "f" to "ஃப", "m" to "ம", "y" to "ய", "r" to "ர", "l" to "ல",
        "v" to "வ", "w" to "வ", "sh" to "ஷ", "s" to "ஸ", "h" to "ஹ",
    )

    /** vowel id -> (independent vowel, vowel sign); "a" has the inherent vowel (no sign). */
    private val VOWELS = mapOf(
        "a" to ("அ" to ""), "aa" to ("ஆ" to "ா"), "i" to ("இ" to "ி"), "ii" to ("ஈ" to "ீ"), "u" to ("உ" to "ு"),
        "uu" to ("ஊ" to "ூ"), "e" to ("ஏ" to "ே"), "ai" to ("ஐ" to "ை"), "o" to ("ஓ" to "ோ"), "au" to ("ஔ" to "ௌ"),
    )

    private val VOWEL_LETTERS = "aeiou".toSet()
    private val CONS_GRAPHS = listOf("chh", "ch", "sh", "kh", "gh", "jh", "th", "dh", "ph", "bh", "ck")
    private val VOWEL_GRAPHS = listOf(
        "aa" to "aa", "ai" to "ai", "au" to "au", "ee" to "ii", "ea" to "ii", "ie" to "ii",
        "oo" to "uu", "ou" to "au", "oa" to "o", "ei" to "e", "ii" to "ii", "uu" to "uu",
    )
    private val SINGLE_CONS = "kgjtdnpbmrlvwshfz".associate { it to it.toString() } + ('q' to "k")
    private val SOFT_AFTER_NASAL = setOf("y", "r", "l", "v", "w", "h", "n", "m")
    private val VELAR = setOf("k", "g", "kh", "gh")

    private data class Unit(val vowel: Boolean, val id: String)

    fun translit(word: String): String = render(parse(word))

    private fun parse(word: String): List<Unit> {
        val collapsed = buildString {
            for (ch in word) if (!(isNotEmpty() && ch == last() && ch !in VOWEL_LETTERS)) append(ch)
        }
        val w = collapsed.replace("tion", "shan")
        val units = mutableListOf<Unit>()
        var i = 0
        val n = w.length
        while (i < n) {
            val ch = w[i]
            if (ch in VOWEL_LETTERS) {
                val graph = VOWEL_GRAPHS.firstOrNull { w.startsWith(it.first, i) }
                when {
                    graph != null -> {
                        units += Unit(true, graph.second)
                        i += 2
                    }

                    ch == 'a' && w.startsWith("ay", i) && (i + 2 == n || w[i + 2] !in VOWEL_LETTERS) -> {
                        units += Unit(true, "e")
                        i += 2
                    }

                    else -> {
                        units += Unit(true, ch.toString())
                        i++
                    }
                }
                continue
            }
            if (ch == 'y') {
                val prevC = units.isNotEmpty() && !units.last().vowel
                val nextV = i + 1 < n && w[i + 1] in VOWEL_LETTERS
                units += if (!nextV && (prevC || units.isEmpty())) {
                    Unit(true, if (i + 1 == n) "ii" else "i")
                } else {
                    Unit(false, "y")
                }
                i++
                continue
            }
            val graph = CONS_GRAPHS.firstOrNull { w.startsWith(it, i) }
            if (graph != null) {
                units += Unit(false, if (graph == "ck") "k" else graph)
                i += graph.length
                continue
            }
            when (ch) {
                'x' -> units += listOf(Unit(false, "k"), Unit(false, "s"))
                'c' -> units += Unit(false, if (w.getOrNull(i + 1) in setOf('e', 'i', 'y')) "s" else "k")
                else -> SINGLE_CONS[ch]?.let { units += Unit(false, it) }
            }
            i++
        }
        return units
    }

    private fun render(units: List<Unit>): String {
        val out = StringBuilder()
        units.forEachIndexed { idx, u ->
            val next = units.getOrNull(idx + 1)
            if (u.vowel) {
                val (independent, sign) = VOWELS.getValue(u.id)
                val prevC = idx > 0 && !units[idx - 1].vowel
                out.append(
                    when {
                        !prevC -> independent

                        u.id == "a" && next == null -> "ா"

                        // word-final a is long (data)
                        else -> sign
                    },
                )
                return@forEachIndexed
            }
            val nasalBeforeCons = (u.id == "n" || u.id == "m") && next != null && !next.vowel &&
                next.id !in SOFT_AFTER_NASAL && idx > 0
            if (nasalBeforeCons) {
                out.append(
                    if (next.id in VELAR) {
                        "ங"
                    } else if (u.id == "m") {
                        "ம"
                    } else {
                        "ன"
                    },
                ).append(VIRAMA)
                return@forEachIndexed
            }
            out.append(if (u.id == "n" && idx == 0) "ந" else CONS.getValue(u.id))
            if (next == null || !next.vowel) out.append(VIRAMA)
        }
        return Normalizer.normalize(out, Normalizer.Form.NFC)
    }
}

package com.jskaleel.epub.engine.tts.indic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks the Kotlin frontend against output of the model's own Python frontend (indic-tiny-tts 6.1), dumped from
 * the bundled Tamil EPUBs into `test/resources/indic_tts/`.
 */
class TamilTextFrontendTest {
    private val frontend = TamilTextFrontend(VOCAB, LATIN)

    @Test
    fun cardinalsMatchTheReference() {
        val rows = tsv("numbers.tsv")
        val wrong = rows.filter { (n, words) -> TamilTextFrontend.cardinal(n.toLong()) != words }
        assertEquals("first mismatches: ${wrong.take(5)}", emptyList<Pair<String, String>>(), wrong)
    }

    @Test
    fun decimalsPercentAndRupees() {
        assertEquals("மூன்று புள்ளி ஐந்து", frontend.normalize("3.5"))
        assertEquals("பதினைந்து சதவீதம்", frontend.normalize("15%"))
        assertEquals("ஐநூறு ரூபாய்", frontend.normalize("₹500"))
        assertEquals("ஆயிரத்து இருநூற்று முப்பத்து நான்கு", frontend.normalize("1,234"))
    }

    @Test
    fun onlyModelCharactersSurvive() {
        val out = frontend.normalize("அவர் சொன்னார்: “வா!” — சரி… [1]")
        assertTrue(out, out.all { it in VOCAB || it == ' ' })
    }

    @Test
    fun longSentencesAreChunkedAtCommas() {
        val long = List(40) { "சொல்$it," }.joinToString(" ")
        val chunks = frontend.chunks(frontend.normalize(long), maxChunk = 60)
        assertTrue(chunks.all { it.length <= 60 })
        assertTrue(chunks.all { it.endsWith(",") || it == chunks.last() })
    }

    /** Book sentences: reports agreement and pins the floor so regressions show up. */
    @Test
    fun bookSentencesMostlyMatchTheReference() {
        val rows = tsv("corpus.tsv")
        val misses = rows.filter { (raw, want) -> frontend.normalize(raw) != want }
        val latin = misses.count { (raw, _) -> raw.any { it in 'A'..'Z' || it in 'a'..'z' } }
        val rate = 1.0 - misses.size.toDouble() / rows.size
        val percent = "%.1f".format(rate * 100)
        println("Tamil frontend: ${rows.size - misses.size}/${rows.size} sentences identical ($percent %)")
        println("  mismatches with Latin text: $latin, without: ${misses.size - latin}")
        misses.take(15).forEach { (raw, want) ->
            println("  IN  $raw\n  PY  $want\n  KT  ${frontend.normalize(raw)}")
        }
        assertTrue("agreement fell to $rate", rate >= 0.99)
    }

    /** Sentences with English words: the reference reads them in Tamil script, and so must the port. */
    @Test
    fun englishWordsAreReadLikeTheReference() {
        val rows = tsv("corpus.tsv").filter { (raw, _) -> raw.any { it in 'A'..'Z' || it in 'a'..'z' } }
        val same = rows.count { (raw, want) -> frontend.normalize(raw) == want }
        println("Latin sentences: $same/${rows.size} identical")
        assertEquals("Latin sentences that differ from the reference", rows.size, same)
        rows.forEach { (raw, _) ->
            val out = frontend.normalize(raw)
            assertTrue("Latin left in: $out", out.none { it in 'A'..'Z' || it in 'a'..'z' })
        }
    }

    @Test
    fun mixedTamilEnglishParagraph() {
        assertEquals(
            "ஆனால் இட் துறையில் மட்டும்",
            frontend.normalize("ஆனால் IT துறையில் மட்டும்"),
        )
        assertEquals(
            "உரிமை கணக்காயர்களால் (சார்ட்டர்ட் அகௌன்டன்ட்ஸ்) தணிக்கை",
            frontend.normalize("உரிமை கணக்காயர்களால் (Chartered Accountants) தணிக்கை"),
        )
        assertEquals(
            "ஆர் டாட் பலனிஸ்வமீ ஒன்று அட் ஜிமெயில் டாட் காம்",
            frontend.normalize("r.palaniswamy1@gmail.com"),
        )
    }

    /** The rule fallback and letter names against the Python reference (`latin_rules.tsv`). */
    @Test
    fun latinRulesMatchTheReference() {
        val rows = javaClass.classLoader!!.getResource("indic_tts/latin_rules.tsv")!!.readText().lineSequence()
            .filter { it.isNotEmpty() }.map { it.split('\t') }.toList()
        val wrongRules = rows.filter { TamilLatinRules.translit(it[0]) != it[1] }
        assertEquals("rule mismatches: ${wrongRules.take(5)}", emptyList<List<String>>(), wrongRules)
        val wrongLetters = rows.filter { TamilLatinReader.spellLetters(it[0]) != it[2] }
        assertEquals("letter mismatches: ${wrongLetters.take(5)}", emptyList<List<String>>(), wrongLetters)
    }

    private fun tsv(name: String): List<Pair<String, String>> =
        javaClass.classLoader!!.getResource("indic_tts/$name")!!.readText().lineSequence()
            .filter { it.isNotEmpty() }
            .map { line -> line.substringBefore('\t') to line.substringAfter('\t') }
            .toList()

    private companion object {
        /** Unit tests run in the module directory. */
        val LATIN: TamilLatinReader =
            java.io.File("../reader-tamil-voice-onnx/src/main/assets/${TamilLatinReader.ASSET}")
                .inputStream().use(TamilLatinReader::load)

        /** The model's character vocabulary (config.json `vocab.symbols`, without the "c:" prefix). */
        val VOCAB: Set<Char> = (
            " !\"'(),-.:;?ஃஅஆஇஈஉஊஎஏஐஒஓஔகஙசஜஞடணதநனபமயரறலளழவஶஷஸஹாிீுூெேைொோௌ்–‘’“”…"
            ).toSet()
    }
}

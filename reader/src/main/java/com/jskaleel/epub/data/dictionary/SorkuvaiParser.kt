package com.jskaleel.epub.data.dictionary

import androidx.core.text.HtmlCompat
import com.jskaleel.epub.model.DictionaryResult
import com.jskaleel.epub.model.MeaningGroup
import java.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Reads the answer of Sorkuvai's `/api?q=`:
 *
 * `{"lang": "ta", "list1": [{"category": "general-பொது", "list": [{"EnWo": …, "TaWo": …, "POS": …}]}], "list2": …}`
 *
 * Each `listN` is one source dictionary, or `""` when that one has no match. Their items are word pairs, or HTML
 * strings for lexicon articles. The same meanings repeat across the lists, so they are merged by subject.
 */
internal object SorkuvaiParser {
    private const val GENERAL = "general"
    private const val TAMIL = "ta"
    private val LIST_KEY = Regex("list\\d+")
    private val SEPARATORS = Regex("[,;]")
    private val SPACES = Regex("[\\s\\u00A0]+")
    private val BLANK_LINES = Regex("\\n{3,}")

    fun parse(word: String, body: String): DictionaryResult {
        val root = try {
            Json.parseToJsonElement(body) as? JsonObject
        } catch (e: SerializationException) {
            throw IOException("Sorkuvai didn't answer with JSON", e)
        } ?: throw IOException("Sorkuvai answered with something other than an object")

        // The meaning is the side of the pair in the other language.
        val meaningKey = if (root["lang"].text() == TAMIL) "EnWo" else "TaWo"
        // Meanings by subject, each keyed by its lower-case form to drop repeats.
        val meanings = LinkedHashMap<String, LinkedHashMap<String, String>>()
        val articles = LinkedHashSet<String>()

        root.keys.filter(LIST_KEY::matches).sorted()
            .flatMap { (root[it] as? JsonArray).orEmpty() }
            .filterIsInstance<JsonObject>()
            .forEach { group ->
                val category = group["category"].text().orEmpty().trim()
                (group["list"] as? JsonArray).orEmpty().forEach { item ->
                    if (item is JsonObject) {
                        val known = meanings.getOrPut(category) { LinkedHashMap() }
                        item[meaningKey].text().orEmpty().split(SEPARATORS)
                            .map { it.replace(SPACES, " ").trim().trimEnd('.') }
                            .filter { it.isNotEmpty() }
                            .forEach { known.putIfAbsent(it.lowercase(), it) }
                    } else {
                        item.text()?.let(::plainText)?.takeIf { it.isNotEmpty() }?.let(articles::add)
                    }
                }
            }

        val groups = meanings.entries
            .filter { it.value.isNotEmpty() }
            .sortedBy { if (it.key.startsWith(GENERAL)) 0 else 1 }
            .map { (category, words) -> MeaningGroup(subjectName(category), words.values.toList()) }
        return DictionaryResult(word, groups, articles.toList())
    }

    /** "general-பொது" → "பொது · general". */
    private fun subjectName(category: String): String {
        val english = category.substringBefore('-').trim()
        val tamil = category.substringAfter('-', "").trim()
        return listOf(tamil, english).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    private fun plainText(html: String): String = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
        .toString()
        .lines()
        .joinToString("\n") { it.replace(SPACES, " ").trim() }
        .replace(BLANK_LINES, "\n\n")
        .trim()

    private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.contentOrNull
}

package com.jskaleel.epub.data.dictionary

import com.jskaleel.epub.model.DictionaryResult
import java.io.IOException

/** Looks words up in a dictionary. */
internal interface DictionaryRepository {
    /** The meanings of [term]; an empty result when the dictionary doesn't have it. */
    @Throws(IOException::class)
    suspend fun lookUp(term: String): DictionaryResult
}

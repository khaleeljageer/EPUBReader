package com.jskaleel.epub.data.dictionary

import com.jskaleel.epub.model.DictionaryResult
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sorkuvai (சொற்குவை), the Tamil Nadu government's Tamil–English word bank. The reader's only network call, made
 * when the user taps Dictionary. It sends the word and nothing about the user, the device or the book.
 */
internal class SorkuvaiDictionaryRepository @Inject constructor() : DictionaryRepository {
    override suspend fun lookUp(term: String): DictionaryResult = withContext(Dispatchers.IO) {
        SorkuvaiParser.parse(term, fetch(URL(ENDPOINT + URLEncoder.encode(term, "UTF-8"))))
    }

    private fun fetch(url: URL): String {
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            // Android's default User-Agent names the phone model.
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "application/json")
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) throw IOException("Sorkuvai answered HTTP $status")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val ENDPOINT = "https://sorkuvai.tn.gov.in/api?q="
        const val USER_AGENT = "EpubReader (Android)"
        const val TIMEOUT_MILLIS = 15_000
    }
}

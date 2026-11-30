package com.jskaleel.epub.engine.tts

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.jskaleel.epub.engine.tts.indic.IndicTtsModelStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** Lists the voices installed for a language and tells whether the device is online. */
internal interface VoiceCatalog {
    suspend fun voicesFor(language: String?): List<TtsVoice>

    fun isOnline(): Boolean
}

/**
 * Queries Android's [TextToSpeech] directly because the spec filters on [TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED],
 * which Readium's voice model doesn't expose. Voices are sorted Online first, then Offline (CLAUDE.md §6.7).
 */
@Singleton
internal class AndroidVoiceCatalog @Inject constructor(
    @ApplicationContext private val context: Context,
    private val naturalVoices: IndicTtsModelStore,
) : VoiceCatalog {
    override suspend fun voicesFor(language: String?): List<TtsVoice> {
        val wanted = language?.substringBefore('-')?.lowercase() ?: return emptyList()
        val voices = withEngine { tts -> tts.voices.orEmpty().toList() }
        val system = sortVoices(
            voices
                .filter { it.locale.language.lowercase() == wanted }
                .filterNot { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in it.features.orEmpty() }
                .map { TtsVoice(it.name, it.quality >= Voice.QUALITY_HIGH, it.isNetworkConnectionRequired) },
        )
        // The natural voices come after the system ones, so the default voice doesn't change.
        val natural = if (naturalVoices.supports(language)) {
            NATURAL_VOICES.map {
                TtsVoice(
                    TtsController.NATURAL_PREFIX + it,
                    isHighQuality = true,
                    requiresNetwork = false,
                    isNatural = true,
                )
            }
        } else {
            emptyList()
        }
        return system + natural
    }

    override fun isOnline(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private suspend fun <T> withEngine(block: (TextToSpeech) -> T): T = suspendCancellableCoroutine { continuation ->
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            val tts = engine ?: return@TextToSpeech
            val result = if (status == TextToSpeech.SUCCESS) runCatching { block(tts) }.getOrNull() else null
            tts.shutdown()
            @Suppress("UNCHECKED_CAST")
            continuation.resume(result ?: (emptyList<Voice>() as T))
        }
        continuation.invokeOnCancellation { engine.shutdown() }
    }

    companion object {
        /** The model's voice names, in card order. */
        val NATURAL_VOICES = listOf("female", "male")

        /** Online first, then Offline; stable by name inside each group. */
        fun sortVoices(voices: List<TtsVoice>): List<TtsVoice> =
            voices.sortedWith(compareBy<TtsVoice> { !it.requiresNetwork }.thenBy { it.id })
    }
}

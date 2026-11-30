package com.jskaleel.epub.engine.tts.indic

import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.readium.navigator.media.tts.TtsEngine
import org.readium.r2.navigator.preferences.PreferencesEditor
import org.readium.r2.shared.util.Language
import timber.log.Timber

/** Preferences of the natural (indic-tiny-tts) voice. */
internal data class IndicTtsPreferences(
    override val language: Language? = null,
    val speed: Double? = null,
    val pitch: Double? = null,
    /** "female" or "male" (the model's friendly voice names). */
    val voice: String? = null,
) : TtsEngine.Preferences<IndicTtsPreferences> {
    override fun plus(other: IndicTtsPreferences) = IndicTtsPreferences(
        language = other.language ?: language,
        speed = other.speed ?: speed,
        pitch = other.pitch ?: pitch,
        voice = other.voice ?: voice,
    )
}

internal data class IndicTtsSettings(
    override val language: Language,
    val speed: Double,
    val pitch: Double,
    val voice: String,
) : TtsEngine.Settings {
    override val overrideContentLanguage: Boolean = false
}

internal data class IndicTtsVoice(val name: String, override val language: Language) : TtsEngine.Voice

internal class IndicTtsError(override val message: String, val throwable: Throwable? = null) : TtsEngine.Error {
    override val cause: org.readium.r2.shared.util.Error? = null
}

internal class IndicTtsPreferencesEditor(initial: IndicTtsPreferences) : PreferencesEditor<IndicTtsPreferences> {
    override var preferences: IndicTtsPreferences = initial
        private set

    override fun clear() {
        preferences = IndicTtsPreferences()
    }
}

/**
 * Readium [TtsEngine] that speaks with the on-device indic-tiny-tts model, so the Readium [TtsNavigator]
 * (sentence splitting, the "tts" decoration, the media session) works unchanged.
 *
 * Gapless reading: Readium asks for one sentence at a time and only after [TtsEngine.Listener.onDone]. The engine
 * asks [upcoming] for the sentences after the one being spoken and synthesises them while it plays (one synthesis
 * thread, in order), so when Readium asks for the next one its audio is usually ready. Sentences are appended to
 * the same audio stream; done is reported when less than [leadMs] of a sentence is left to play.
 */
internal class IndicTtsEngine(
    private val model: IndicTtsModel,
    private val language: Language,
    initialPreferences: IndicTtsPreferences,
    private val upcoming: suspend (String) -> List<String> = { emptyList() },
    private val leadMs: Long = DEFAULT_LEAD_MS,
) : TtsEngine<IndicTtsSettings, IndicTtsPreferences, IndicTtsError, IndicTtsVoice> {

    private val synthesisThread = Executors.newSingleThreadExecutor { Thread(it, "epub-indic-tts") }
        .asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val player = PcmPlayer(model.sampleRate)
    private var listener: TtsEngine.Listener<IndicTtsError>? = null
    private var current: Pair<TtsEngine.RequestId, Job>? = null

    /** Recent and prefetched syntheses by [key]; touched from the main thread and the playback coroutine. */
    private val cache = object : LinkedHashMap<String, Synthesis>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Synthesis>): Boolean =
            (size > CACHE_SIZE).also { if (it) eldest.value.job.cancel() }
    }

    private val _settings = MutableStateFlow(resolve(initialPreferences))
    override val settings: StateFlow<IndicTtsSettings> = _settings.asStateFlow()

    override val voices: Set<IndicTtsVoice> = model.voices.keys.map { IndicTtsVoice(it, language) }.toSet()

    override fun submitPreferences(preferences: IndicTtsPreferences) {
        _settings.value = resolve(preferences)
        player.pitch = _settings.value.pitch.toFloat()
    }

    override fun setListener(listener: TtsEngine.Listener<IndicTtsError>?) {
        this.listener = listener
    }

    override fun speak(requestId: TtsEngine.RequestId, text: String, language: Language?) {
        current?.second?.cancel()
        val gen = player.generation()
        val settings = _settings.value
        val requested = System.nanoTime()
        val (synthesis, hit) = synchronized(cache) {
            val cached = cache[key(text, settings)]
            if (cached == null) {
                // A jump (or the first sentence): prefetches queued for elsewhere would only delay this one.
                cache.entries.removeAll { (_, other) ->
                    !other.state.value.finished.also { done -> if (!done) other.job.cancel() }
                }
            }
            (cached ?: synthesis(text, settings, eager = true)) to (cached != null)
        }
        val job = scope.launch(Dispatchers.IO) {
            launch { prefetchAfter(text, settings) }
            try {
                var index = 0
                var firstAudioMs = -1L
                var audioMs = 0L
                while (true) {
                    val state = synthesis.state.first { it.chunks.size > index || it.finished }
                    state.error?.let { throw it }
                    if (index >= state.chunks.size) break
                    val wav = state.chunks[index]
                    if (firstAudioMs < 0) firstAudioMs = (System.nanoTime() - requested) / 1_000_000
                    // The model's own pause between chunks.
                    if (index > 0) player.write(gen, FloatArray(model.pauseSamples))
                    if (!player.write(gen, wav)) return@launch
                    audioMs += wav.size * 1000L / model.sampleRate
                    index++
                }
                // The pause after the sentence; at least a track buffer long so the end of the speech is played.
                if (!player.write(gen, FloatArray(maxOf(model.pauseSamples, player.bufferFrames)))) return@launch
                Timber.d(
                    "indic-tts utterance: %d chars, %d chunks, audio %d ms, compute %d ms (RTF %.2f), " +
                        "first audio after %d ms (%s), underruns %d",
                    text.length, index, audioMs, synthesis.computeMs,
                    synthesis.computeMs / audioMs.coerceAtLeast(1).toDouble(),
                    firstAudioMs, if (hit) "prefetched" else "cold", player.underruns(),
                )
                // Wait for the end of the sentence, but never hang on a track that stopped moving.
                var last = player.pendingMs()
                var stalledMs = 0L
                while (last > leadMs && stalledMs < STALL_MS) {
                    delay(POLL_MS)
                    val now = player.pendingMs()
                    stalledMs = if (now < last) 0 else stalledMs + POLL_MS
                    last = now
                }
                if (stalledMs >= STALL_MS) Timber.w("indic-tts: audio track stalled with %d ms pending", last)
                ensureActive()
                withContext(Dispatchers.Main) { listener?.onDone(requestId) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Timber.e(e, "indic-tts synthesis failed")
                synchronized(cache) { cache.remove(key(text, settings)) }
                withContext(Dispatchers.Main) {
                    listener?.onError(requestId, IndicTtsError(e.message ?: "synthesis failed", e))
                }
            }
        }
        current = requestId to job
    }

    /** Readium pauses by stopping; prefetched audio is kept so resuming starts at once. */
    override fun stop() {
        val (id, job) = current ?: return
        current = null
        job.cancel()
        player.flush()
        listener?.onInterrupted(id)
    }

    override fun close() {
        current?.second?.cancel()
        current = null
        scope.cancel()
        synchronized(cache) { cache.clear() }
        player.release()
        synthesisThread.close()
    }

    private suspend fun prefetchAfter(text: String, settings: IndicTtsSettings) {
        val next = runCatching { upcoming(text) }.onFailure { Timber.w(it, "indic-tts: no upcoming sentences") }
            .getOrDefault(emptyList())
        next.take(PREFETCH).forEach { synthesis(it, settings) }
    }

    /** The synthesis of [text], started now (queued on the synthesis thread) unless cached. */
    private fun synthesis(text: String, settings: IndicTtsSettings, eager: Boolean = false): Synthesis =
        synchronized(cache) { cache.getOrPut(key(text, settings)) { Synthesis(text, settings, eager) } }

    private fun key(text: String, settings: IndicTtsSettings) =
        "${settings.voice}|${settings.speed}|${normalizeKey(text)}"

    private class SynthesisState(
        val chunks: List<FloatArray> = emptyList(),
        val finished: Boolean = false,
        val error: Throwable? = null,
    )

    /**
     * Audio for one sentence, produced chunk by chunk; can be played (again) while it grows. An [eager] one is
     * waited for (not prefetched): its first chunk is kept short so playback starts sooner.
     */
    private inner class Synthesis(text: String, settings: IndicTtsSettings, eager: Boolean) {
        val state = MutableStateFlow(SynthesisState())

        @Volatile
        var computeMs = 0L

        val job: Job = scope.launch(synthesisThread) {
            try {
                val frontend = model.frontend
                val normalized = frontend.normalize(text)
                val chunks = if (eager) {
                    frontend.chunks(
                        normalized,
                        firstMaxChunk = FIRST_CHUNK,
                    )
                } else {
                    frontend.chunks(normalized)
                }
                for (chunk in chunks) {
                    val t0 = System.nanoTime()
                    val wav = model.synthesize(chunk, settings.voice, settings.speed)
                    computeMs += (System.nanoTime() - t0) / 1_000_000
                    model.lastTimings?.let { Timber.d("indic-tts chunk: %d chars, %s", chunk.length, it) }
                    if (wav.isNotEmpty()) state.value = SynthesisState(state.value.chunks + wav)
                }
                state.value = SynthesisState(state.value.chunks, finished = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                state.value = SynthesisState(state.value.chunks, finished = true, error = e)
            }
        }
    }

    private fun resolve(preferences: IndicTtsPreferences) = IndicTtsSettings(
        language = preferences.language ?: language,
        speed = preferences.speed ?: 1.0,
        pitch = preferences.pitch ?: 1.0,
        voice = preferences.voice?.takeIf { it in model.voices } ?: IndicTtsModel.DEFAULT_VOICE,
    )

    companion object {
        /** How much of a sentence may still be playing when the next one is requested. */
        const val DEFAULT_LEAD_MS = 150L
        private const val POLL_MS = 15L
        private const val STALL_MS = 1500L
        private const val PREFETCH = 2
        private const val CACHE_SIZE = 6

        /** Characters in the first chunk of a sentence nobody prefetched (~1 s of compute on a low-end phone). */
        private const val FIRST_CHUNK = 100

        private val WHITESPACE = Regex("\\s+")

        /** Readium's utterances and the read-along sentences differ only in surrounding whitespace. */
        fun normalizeKey(text: String) = WHITESPACE.replace(text, " ").trim()
    }
}

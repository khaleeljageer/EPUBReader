package com.jskaleel.epub.engine.tts.indic

import android.content.Context
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.readium.navigator.media.tts.TtsEngine
import org.readium.navigator.media.tts.TtsEngineProvider
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Error
import org.readium.r2.shared.util.Language
import org.readium.r2.shared.util.ThrowableError
import org.readium.r2.shared.util.Try
import timber.log.Timber

/**
 * Where the natural-voice model lives and its loaded instance (loading the three graphs takes a moment and ~200 MB,
 * so it is kept for the app's lifetime once used).
 *
 * Feasibility build: the model is not bundled or downloaded yet. Push the Hugging Face folder
 * `sulabhkatiyar/indic-tiny-tts-tamil` (config.json + onnx/) to `/data/local/tmp` and copy it into [dir] with
 * `adb shell run-as <app id> cp -r …` (see the feasibility notes).
 */
@Singleton
internal class IndicTtsModelStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val mutex = Mutex()
    private var model: IndicTtsModel? = null

    /** Internal, excluded from Auto Backup (91 MB that can be downloaded again). */
    val dir: File get() = File(context.noBackupFilesDir, "epub_reader/tts/indic-tiny-tts-tamil")

    /** Whether a natural voice exists for [language] (only Tamil for now). */
    fun supports(language: String?): Boolean = language?.substringBefore('-')?.lowercase() == "ta" && isInstalled()

    fun isInstalled(): Boolean = File(dir, "config.json").isFile && GRAPHS.all { File(dir, "onnx/$it.onnx").isFile }

    suspend fun load(): IndicTtsModel = mutex.withLock {
        model ?: withContext(Dispatchers.Default) {
            val started = System.nanoTime()
            IndicTtsModel(dir).also {
                Timber.i("indic-tts model loaded in %d ms", (System.nanoTime() - started) / 1_000_000)
            }
        }.also { model = it }
    }

    private companion object {
        val GRAPHS = listOf("text_encoder", "flow_decoder", "vocoder")
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class IndicTtsEngineProvider(
    private val store: IndicTtsModelStore,
    private val language: Language,
    /** The sentences that follow a given one, for prefetching. */
    private val upcoming: suspend (String) -> List<String>,
) : TtsEngineProvider<IndicTtsSettings, IndicTtsPreferences, IndicTtsPreferencesEditor, IndicTtsError, IndicTtsVoice> {

    override suspend fun createEngine(
        publication: Publication,
        initialPreferences: IndicTtsPreferences,
    ): Try<TtsEngine<IndicTtsSettings, IndicTtsPreferences, IndicTtsError, IndicTtsVoice>, Error> = try {
        Try.success(IndicTtsEngine(store.load(), language, initialPreferences, upcoming))
    } catch (e: Exception) {
        Timber.e(e, "indic-tts model failed to load")
        Try.failure(ThrowableError(e))
    }

    override fun createPreferencesEditor(publication: Publication, initialPreferences: IndicTtsPreferences) =
        IndicTtsPreferencesEditor(initialPreferences)

    override fun createEmptyPreferences() = IndicTtsPreferences()

    override fun getPlaybackParameters(settings: IndicTtsSettings) =
        PlaybackParameters(settings.speed.toFloat(), settings.pitch.toFloat())

    override fun updatePlaybackParameters(
        previousPreferences: IndicTtsPreferences,
        playbackParameters: PlaybackParameters,
    ) = previousPreferences.copy(
        speed = playbackParameters.speed.toDouble(),
        pitch = playbackParameters.pitch.toDouble(),
    )

    override fun mapEngineError(error: IndicTtsError) =
        PlaybackException(error.message, error.throwable, PlaybackException.ERROR_CODE_UNSPECIFIED)
}

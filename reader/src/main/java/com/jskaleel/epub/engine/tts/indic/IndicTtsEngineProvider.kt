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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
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
 * The `:reader-tamil-voice-onnx` module bundles the model at [ASSET_DIR], with ONNX Runtime (only the voices in
 * `epubReader.naturalVoices` are listed in its config.json); a host app can also put the folder there itself, which takes
 * precedence. Host apps should store `.onnx` assets uncompressed (`noCompress += "onnx"`) so the first copy is fast.
 * ONNX Runtime needs a file path, so the first use copies the model into [dir]. Without bundled assets the model can
 * still be side-loaded into [dir] on debug builds (see tools/indic-tts/README.md).
 */
@Singleton
internal class IndicTtsModelStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val mutex = Mutex()
    private var model: IndicTtsModel? = null

    /** Internal, excluded from Auto Backup (91 MB that can be copied or downloaded again). */
    val dir: File get() = File(context.noBackupFilesDir, "epub_reader/tts/indic-tiny-tts-tamil")

    /** Whether the host app bundles the model in its assets. */
    private val bundled: Boolean by lazy {
        runCatching {
            val graphs = context.assets.list("$ASSET_DIR/onnx").orEmpty().toSet()
            "config.json" in context.assets.list(ASSET_DIR).orEmpty() && GRAPHS.all { "$it.onnx" in graphs }
        }.getOrDefault(false)
    }

    /** ONNX Runtime comes with `:reader-tamil-voice-onnx`; an app without that module has no natural voices. */
    private val runtimeAvailable: Boolean by lazy {
        runCatching { Class.forName("ai.onnxruntime.OrtEnvironment") }.isSuccess
    }

    /** Whether a natural voice exists for [language] (only Tamil for now). */
    fun supports(language: String?): Boolean =
        language?.substringBefore('-')?.lowercase() == "ta" && isInstalled() && voices().isNotEmpty()

    fun isInstalled(): Boolean = runtimeAvailable && (bundled || isCopied())

    /** The model's voice names ("female", "male") that were shipped, in card order; read from config.json. */
    fun voices(): List<String> = shippedVoices ?: readVoices().also { if (it.isNotEmpty()) shippedVoices = it }

    @Volatile private var shippedVoices: List<String>? = null

    private fun readVoices(): List<String> = runCatching {
        val text = if (bundled) {
            context.assets.open("$ASSET_DIR/config.json").bufferedReader().use { it.readText() }
        } else {
            File(dir, "config.json").readText()
        }
        Json.parseToJsonElement(text).jsonObject.getValue("voices").jsonObject.keys.toList()
    }.getOrDefault(emptyList())

    private fun isCopied(): Boolean = MODEL_FILES.all { File(dir, it).isFile }

    suspend fun load(): IndicTtsModel = mutex.withLock {
        model ?: withContext(Dispatchers.IO) {
            if (bundled) installFromAssets()
            val started = System.nanoTime()
            val latin = runCatching { context.assets.open(TamilLatinReader.ASSET).use(TamilLatinReader::load) }
                .onFailure { Timber.w(it, "indic-tts: no Latin lexicon, English words will be skipped") }
                .getOrNull()
            IndicTtsModel(dir, latin = latin).also {
                Timber.i("indic-tts model loaded in %d ms", (System.nanoTime() - started) / 1_000_000)
            }
        }.also { model = it }
    }

    /**
     * Copies each bundled file whose size differs from the installed copy (first use, or an app update that ships
     * a new model). Writes to a temporary file first so an interrupted copy never looks installed. A compressed asset
     * has no size without inflating it; those are copied again only after the app is updated.
     */
    private fun installFromAssets() {
        val started = System.nanoTime()
        var copied = 0
        val appVersion = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
        val stamp = File(dir, STAMP)
        val sameApp = stamp.isFile && stamp.readText() == appVersion
        for (name in MODEL_FILES) {
            val target = File(dir, name)
            val size = runCatching { context.assets.openFd("$ASSET_DIR/$name").use { it.length } }.getOrDefault(-1L)
            if (target.isFile && (if (size >= 0) target.length() == size else sameApp)) continue
            target.parentFile?.mkdirs()
            val partial = File(target.path + ".part")
            context.assets.open("$ASSET_DIR/$name").use { input ->
                partial.outputStream().use { input.copyTo(it, COPY_BUFFER) }
            }
            check(partial.renameTo(target)) { "could not install $name" }
            copied++
        }
        stamp.parentFile?.mkdirs()
        stamp.writeText(appVersion)
        if (copied > 0) {
            Timber.i("indic-tts copied %d model files in %d ms", copied, (System.nanoTime() - started) / 1_000_000)
        }
    }

    private companion object {
        const val ASSET_DIR = "epub_reader/tts/indic-tiny-tts-tamil"
        const val COPY_BUFFER = 1 shl 20
        const val STAMP = ".installed"
        val GRAPHS = listOf("text_encoder", "flow_decoder", "vocoder")
        val MODEL_FILES = listOf("config.json") + GRAPHS.map { "onnx/$it.onnx" }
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

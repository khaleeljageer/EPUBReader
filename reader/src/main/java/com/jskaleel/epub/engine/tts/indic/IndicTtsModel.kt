package com.jskaleel.epub.engine.tts.indic

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.Closeable
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.Random
import kotlin.math.ceil
import kotlin.math.exp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Runs a released indic-tiny-tts model (Matcha-style acoustic model + Vocos vocoder, three ONNX graphs) on the
 * device: text -> 24 kHz mono float samples. A Kotlin port of `indic_tiny_tts/export/onnx_infer.py` (MIT): the same
 * durations, length regulation, Euler solver and ISTFT.
 *
 * [dir] holds `config.json` and `onnx/{text_encoder,flow_decoder,vocoder}.onnx`. Not thread-safe: one synthesis
 * at a time.
 */
internal class IndicTtsModel(
    dir: File,
    threads: Int = DEFAULT_THREADS,
    /** Euler steps of the flow decoder; null = the model's own (4). Fewer is faster and rougher. */
    timesteps: Int? = null,
    /** Reads English words in Tamil script; null skips them. */
    latin: TamilLatinReader? = null,
) : Closeable {
    private val config: JsonObject = Json.parseToJsonElement(File(dir, "config.json").readText()).jsonObject

    val sampleRate: Int = config.getValue("sample_rate").jsonPrimitive.int

    /** Friendly voice name ("female", "male") -> internal speaker id ("ta_F"). */
    val voices: Map<String, String> =
        config.getValue("voices").jsonObject.mapValues { it.value.jsonPrimitive.content }

    private val symbols: Map<Char, Long>
    val frontend: TamilTextFrontend
    private val languageId: Long
    private val speakerRows: Map<String, Long>
    private val styleId: Long
    private val nTimesteps: Int
    private val temperature: Float
    private val lengthScale: Map<String, Float>
    val pauseSamples: Int
    private val melMean: Float
    private val melStd: Float
    private val istft: Istft

    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val encoder: OrtSession
    private val decoder: OrtSession
    private val vocoder: OrtSession

    init {
        val vocab = config.getValue("vocab").jsonObject
        require(vocab.getValue("mode").jsonPrimitive.content == "chr") { "only character models are supported" }
        val list = vocab.getValue("symbols").jsonArray.map { it.jsonPrimitive.content }
        symbols = buildMap {
            list.forEachIndexed { i, s -> if (s.startsWith("c:") && s.length == 3) put(s[2], i.toLong()) }
        }
        frontend = TamilTextFrontend(symbols.keys, latin)
        val ids = config.getValue("ids").jsonObject
        languageId = ids.getValue("language").jsonPrimitive.int.toLong()
        speakerRows = ids.getValue("speakers").jsonObject.mapValues { it.value.jsonPrimitive.int.toLong() }
        val synthesis = config.getValue("synthesis").jsonObject
        val style = synthesis.getValue("style").jsonPrimitive.content
        styleId = ids.getValue("styles").jsonObject.getValue(style).jsonPrimitive.int.toLong()
        nTimesteps = timesteps ?: synthesis.getValue("n_timesteps").jsonPrimitive.int
        temperature = synthesis.getValue("temperature").jsonPrimitive.double.toFloat()
        lengthScale =
            synthesis.getValue("length_scale").jsonObject.mapValues { it.value.jsonPrimitive.double.toFloat() }
        pauseSamples = (synthesis.getValue("sentence_pause_s").jsonPrimitive.double * sampleRate).toInt()
        val stats = config.getValue("mel_stats").jsonArray
        melMean = stats[0].jsonPrimitive.double.toFloat()
        melStd = stats[1].jsonPrimitive.double.toFloat()
        val head = config.getValue("vocoder").jsonObject.getValue("head").jsonObject
        require(head["padding"]?.jsonPrimitive?.content == "center") { "only center-padded Vocos heads" }
        istft = Istft(head.getValue("n_fft").jsonPrimitive.int, head.getValue("hop_length").jsonPrimitive.int)

        val options = OrtSession.SessionOptions().apply {
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            setIntraOpNumThreads(threads)
            setInterOpNumThreads(1)
        }
        val onnx = File(dir, "onnx")
        encoder = env.createSession(File(onnx, "text_encoder.onnx").path, options)
        decoder = env.createSession(File(onnx, "flow_decoder.onnx").path, options)
        vocoder = env.createSession(File(onnx, "vocoder.onnx").path, options)
    }

    /** Timings of the last [synthesize] call, in milliseconds. */
    data class Timings(
        val encoderMs: Long,
        val decoderMs: Long,
        val vocoderMs: Long,
        val istftMs: Long,
        val frames: Int,
    )

    var lastTimings: Timings? = null
        private set

    /**
     * One already-normalised chunk ([TamilTextFrontend.chunks]) -> samples in [-1, 1], or an empty array when it is
     * too short to render. [speed] > 1 talks faster. [noise] fills a buffer with N(0, 1) values.
     */
    fun synthesize(
        chunk: String,
        voice: String = DEFAULT_VOICE,
        speed: Double = 1.0,
        noise: (FloatArray) -> Unit = gaussian(Random()),
    ): FloatArray {
        val speaker = voices[voice] ?: voices.values.first()
        val scale = (lengthScale[speaker] ?: 1f) / speed.toFloat()
        val ids = tokenIds(chunk)
        val t0 = System.nanoTime()

        // 1. Text encoder: per-token mel means, log durations and the language/speaker/style condition.
        val encoded = encoder.run(
            mapOf(
                "tokens" to longTensor(ids, longArrayOf(1, ids.size.toLong())),
                "token_lengths" to longTensor(longArrayOf(ids.size.toLong()), longArrayOf(1)),
                "language" to longTensor(longArrayOf(languageId), longArrayOf(1)),
                "speaker" to longTensor(longArrayOf(speakerRows.getValue(speaker)), longArrayOf(1)),
                "style" to longTensor(longArrayOf(styleId), longArrayOf(1)),
            ),
        )
        val muX = encoded.floats("mu_x")
        val logw = encoded.floats("logw")
        val cond = encoded.floats("cond")
        encoded.close()
        val tokens = ids.size
        val channels = muX.size / tokens

        // 2. Durations and length regulation (frame j copies token i while cum[i-1] <= j < cum[i]).
        val wCeil = FloatArray(tokens) { (ceil(exp(logw[it].toDouble())).toFloat() * scale) }
        var sum = 0.0
        val cum = FloatArray(tokens)
        for (i in 0 until tokens) {
            sum += wCeil[i]
            cum[i] = sum.toFloat()
        }
        val yLen = maxOf(sum.toFloat(), 1f).toInt()
        val yPad = (yLen + FRAME_MULTIPLE - 1) / FRAME_MULTIPLE * FRAME_MULTIPLE
        val muY = FloatArray(channels * yPad)
        val mask = FloatArray(yPad)
        var tok = 0
        for (j in 0 until yPad) {
            while (tok < tokens && cum[tok] <= j) tok++
            if (tok < tokens && j < yLen) {
                mask[j] = 1f
                for (c in 0 until channels) muY[c * yPad + j] = muX[c * tokens + tok]
            }
        }
        val t1 = System.nanoTime()

        // 3. Flow matching: Euler steps from temperature-scaled noise.
        val x = FloatArray(channels * yPad).also(noise)
        for (i in x.indices) x[i] *= temperature
        val tSpan = torchLinspace(nTimesteps + 1)
        var t = tSpan[0]
        var dt = tSpan[1] - tSpan[0]
        val shape = longArrayOf(1, channels.toLong(), yPad.toLong())
        val muTensor = floatTensor(muY, shape)
        val maskTensor = floatTensor(mask, longArrayOf(1, 1, yPad.toLong()))
        val condTensor = floatTensor(cond, longArrayOf(1, cond.size.toLong()))
        for (step in 1..nTimesteps) {
            val out = decoder.run(
                mapOf(
                    "x" to floatTensor(x, shape),
                    "mask" to maskTensor,
                    "mu" to muTensor,
                    "t" to floatTensor(floatArrayOf(t), longArrayOf(1)),
                    "cond" to condTensor,
                ),
            )
            val v = out.floats("v")
            out.close()
            for (i in x.indices) x[i] += dt * v[i]
            t += dt
            if (step < nTimesteps) dt = tSpan[step + 1] - t
        }
        muTensor.close()
        maskTensor.close()
        condTensor.close()
        val t2 = System.nanoTime()
        if (yLen < MIN_FRAMES) return FloatArray(0)

        // 4. Vocoder on the de-normalised mel, then ISTFT.
        val mel = FloatArray(channels * yLen)
        for (c in 0 until channels) {
            for (j in 0 until yLen) mel[c * yLen + j] = x[c * yPad + j] * melStd + melMean
        }
        val spectrum = vocoder.run(mapOf("mel" to floatTensor(mel, longArrayOf(1, channels.toLong(), yLen.toLong()))))
        val real = spectrum.floats("real")
        val imag = spectrum.floats("imag")
        spectrum.close()
        val t3 = System.nanoTime()
        val wav = istft.invert(real, imag, yLen)
        for (i in wav.indices) wav[i] = wav[i].coerceIn(-1f, 1f)
        val t4 = System.nanoTime()
        lastTimings = Timings(ms(t1 - t0), ms(t2 - t1), ms(t3 - t2), ms(t4 - t3), yLen)
        return wav
    }

    /** Blank-interspersed symbol ids (Matcha convention: id 0 between and around every character). */
    fun tokenIds(chunk: String): LongArray {
        val out = LongArray(2 * chunk.length + 1)
        chunk.forEachIndexed { i, ch -> out[2 * i + 1] = symbols[ch] ?: UNK }
        return out
    }

    override fun close() {
        encoder.close()
        decoder.close()
        vocoder.close()
    }

    private fun longTensor(values: LongArray, shape: LongArray) =
        OnnxTensor.createTensor(env, LongBuffer.wrap(values), shape)

    private fun floatTensor(values: FloatArray, shape: LongArray) =
        OnnxTensor.createTensor(env, FloatBuffer.wrap(values), shape)

    private fun OrtSession.Result.floats(name: String): FloatArray {
        val buffer = (get(name).get() as OnnxTensor).floatBuffer
        return FloatArray(buffer.remaining()).also { buffer.get(it) }
    }

    companion object {
        const val DEFAULT_VOICE = "female"

        /**
         * Measured on a Galaxy A13 (8 × Cortex-A55, 32-bit): 6 threads RTF 0.50, 4 → 0.62, 8 → 0.78 (contention with
         * the UI and audio), so leave two cores free.
         */
        val DEFAULT_THREADS = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 6)
        private const val UNK = 1L
        private const val FRAME_MULTIPLE = 2
        private const val MIN_FRAMES = 2

        private fun ms(nanos: Long) = nanos / 1_000_000

        /** float32 torch.linspace(0, 1, steps), bit for bit (two-sided formula). */
        fun torchLinspace(steps: Int): FloatArray {
            val step = 1f / (steps - 1)
            val half = steps / 2
            return FloatArray(steps) { i -> if (i < half) step * i else 1f - step * (steps - 1 - i) }
        }

        fun gaussian(random: Random): (FloatArray) -> Unit = { buffer ->
            for (i in buffer.indices) buffer[i] = random.nextGaussian().toFloat()
        }
    }
}

package com.jskaleel.epub.engine.tts.indic

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.Random
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Feasibility benchmark of the natural voice on a real device: compute time / audio time (RTF) for a few thread
 * counts and flow-decoder step counts. Needs the model in the test app's `no_backup/epub_reader/tts/…` folder (see
 * the feasibility notes); skipped otherwise. Results go to logcat, tag `IndicTtsBench`.
 */
@RunWith(AndroidJUnit4::class)
class IndicTtsDeviceBenchmark {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()

    /** `-e model <folder>` picks another model folder (e.g. an int8 variant) under `epub_reader/tts/`. */
    private val dir = File(
        context.noBackupFilesDir,
        "epub_reader/tts/" + (args.getString("model") ?: "indic-tiny-tts-tamil"),
    )
    private val threadCounts = args.getString("threads")?.split(',')?.map(String::toInt) ?: listOf(2, 4, 6, 8)
    private val stepCounts = args.getString("steps")?.split(',')?.map(String::toInt) ?: listOf(4, 2)

    @Test
    fun realTimeFactor() {
        assumeTrue("model not installed at $dir", File(dir, "onnx/vocoder.onnx").isFile)
        for (threads in threadCounts) {
            for (steps in stepCounts) {
                val loadStart = System.nanoTime()
                IndicTtsModel(dir, threads, steps).use { model ->
                    val loadMs = (System.nanoTime() - loadStart) / 1_000_000
                    val chunks = SENTENCES.flatMap { model.frontend.chunks(model.frontend.normalize(it)) }
                    model.synthesize(chunks.first(), noise = IndicTtsModel.gaussian(Random(0))) // warm-up
                    var computeNs = 0L
                    var samples = 0L
                    val stages = LongArray(4)
                    for (chunk in chunks) {
                        val t0 = System.nanoTime()
                        samples += model.synthesize(chunk, noise = IndicTtsModel.gaussian(Random(0))).size
                        computeNs += System.nanoTime() - t0
                        model.lastTimings?.let {
                            stages[0] += it.encoderMs
                            stages[1] += it.decoderMs
                            stages[2] += it.vocoderMs
                            stages[3] +=
                                it.istftMs
                        }
                    }
                    val audioMs = samples * 1000 / model.sampleRate
                    val rtf = "%.3f".format(computeNs / 1e6 / audioMs)
                    val computeMs = computeNs / 1_000_000
                    Log.i(
                        TAG,
                        "${dir.name} threads=$threads steps=$steps load=${loadMs}ms audio=${audioMs}ms " +
                            "compute=${computeMs}ms RTF=$rtf encoder=${stages[0]} decoder=${stages[1]} " +
                            "vocoder=${stages[2]} istft=${stages[3]}",
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "IndicTtsBench"
        val SENTENCES = listOf(
            "தமிழ் மொழி என்பது உலகின் தொன்மையும் செம்மையும் கொண்ட பண்பாட்டு செல்வமாகும்.",
            "அதன் ஆழமும் அகலமும் மனித வாழ்வின் எல்லா பரிமாணங்களையும் தன்னகத்தே தாங்கி நிற்கின்றன.",
            "இந்நூலில் இடம் பெற்றுள்ள கட்டுரைகள் வெறும் இலக்கிய வெளிப்பாடுகள் அல்ல; அவை சமூக உணர்வு, சமத்துவ நோக்கு, மனிதநேயம், மற்றும் அரசியல் விழிப்புணர்வு ஆகியவற்றை ஒருங்கிணைக்கும் ஆழமான சிந்தனை களஞ்சியமாக அமைந்துள்ளன.",
            "நாம் வாழும் காலத்தில் 1964 ஆம் ஆண்டு டிசம்பர் 23 இல் மன்னார் வளைகுடாவில் புயல் ஏற்பட்டது.",
        )
    }
}

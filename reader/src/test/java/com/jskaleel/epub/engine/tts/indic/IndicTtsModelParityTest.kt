package com.jskaleel.epub.engine.tts.indic

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * The Kotlin runtime against the model's Python ONNX runtime, with the same noise. Needs the downloaded model
 * (91 MB) and the reference dump from `tools/indic-tts/parity.py`, so it only runs when both are given:
 * `-Pindic.model.dir=… -Pindic.parity.dir=…` (passed on as system properties), and is skipped otherwise.
 */
class IndicTtsModelParityTest {
    private val modelDir = System.getProperty("indic.model.dir")?.let(::File)
    private val parityDir = System.getProperty("indic.parity.dir")?.let(::File)

    @Test
    fun matchesThePythonRuntime() {
        assumeTrue(modelDir?.isDirectory == true && parityDir?.isDirectory == true)
        val manifest = Json.parseToJsonElement(File(parityDir, "manifest.json").readText()).jsonObject
        IndicTtsModel(modelDir!!, threads = 2).use { model ->
            for ((name, case) in manifest) {
                val obj = case.jsonObject
                val chunk = obj.getValue("chunk").jsonPrimitive.content
                val ids = obj.getValue("ids").jsonArray.map { it.jsonPrimitive.long }.toLongArray()
                assertArrayEquals("$name token ids", ids, model.tokenIds(chunk))

                val noise = floats(File(parityDir, "$name.noise.f32"))
                val want = floats(File(parityDir, "$name.wav.f32"))
                val got = model.synthesize(chunk, noise = { buffer -> noise.copyInto(buffer, endIndex = buffer.size) })
                assertEquals("$name samples", obj.getValue("samples").jsonPrimitive.int, got.size)

                var maxDiff = 0f
                var err = 0.0
                var ref = 0.0
                for (i in want.indices) {
                    val d = got[i] - want[i]
                    maxDiff = maxOf(maxDiff, abs(d))
                    err += d * d
                    ref += want[i] * want[i]
                }
                val snrDb = 10 * kotlin.math.log10(ref / maxOf(err, 1e-20))
                val snr = "%.1f".format(snrDb)
                val rms = sqrt(ref / want.size)
                println("parity $name: ${got.size} samples, max |diff| $maxDiff, SNR $snr dB, rms $rms")
                println("  timings ${model.lastTimings}")
                assertTrue("$name SNR $snrDb dB", snrDb > 40)
            }
        }
    }

    private fun floats(file: File): FloatArray {
        val buffer = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(buffer.remaining()).also { buffer.get(it) }
    }
}

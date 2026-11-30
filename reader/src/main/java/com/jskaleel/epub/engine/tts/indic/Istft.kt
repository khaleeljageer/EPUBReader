package com.jskaleel.epub.engine.tts.indic

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Inverse STFT for the Vocos head (torch.istft with a periodic Hann window, `center=True`): the vocoder graph
 * returns the spectrum and the caller turns it into samples. [nFft] must be a power of two.
 */
internal class Istft(private val nFft: Int, private val hop: Int) {
    private val bins = nFft / 2 + 1
    private val window = DoubleArray(nFft) { 0.5 - 0.5 * cos(2.0 * PI * it / nFft) }
    private val cosTable = DoubleArray(nFft / 2) { cos(2.0 * PI * it / nFft) }
    private val sinTable = DoubleArray(nFft / 2) { sin(2.0 * PI * it / nFft) }
    private val bitReverse = IntArray(nFft).also { rev ->
        val bits = Integer.numberOfTrailingZeros(nFft)
        for (i in 0 until nFft) rev[i] = Integer.reverse(i) ushr (32 - bits)
    }

    init {
        require(nFft > 0 && nFft and (nFft - 1) == 0) { "nFft must be a power of two" }
    }

    /** [real] and [imag] are `[bins, frames]` row-major (the vocoder's `[1, 513, T]` outputs). */
    fun invert(real: FloatArray, imag: FloatArray, frames: Int): FloatArray {
        val total = nFft + hop * (frames - 1)
        val y = DoubleArray(total)
        val env = DoubleArray(total)
        val re = DoubleArray(nFft)
        val im = DoubleArray(nFft)
        for (t in 0 until frames) {
            // Hermitian spectrum -> full spectrum, conjugated so a forward FFT computes the inverse.
            for (k in 0 until bins) {
                re[k] = real[k * frames + t].toDouble()
                im[k] = -imag[k * frames + t].toDouble()
            }
            im[0] = 0.0
            im[bins - 1] = 0.0
            for (k in bins until nFft) {
                re[k] = re[nFft - k]
                im[k] = -im[nFft - k]
            }
            fft(re, im)
            val offset = t * hop
            for (n in 0 until nFft) {
                val w = window[n]
                y[offset + n] += re[n] / nFft * w
                env[offset + n] += w * w
            }
        }
        val pad = nFft / 2
        val out = FloatArray(total - 2 * pad)
        for (i in out.indices) {
            val e = env[i + pad]
            out[i] = if (e > 1e-11) (y[i + pad] / e).toFloat() else 0f
        }
        return out
    }

    /** In-place iterative radix-2 FFT. */
    private fun fft(re: DoubleArray, im: DoubleArray) {
        for (i in 0 until nFft) {
            val j = bitReverse[i]
            if (j > i) {
                var tmp = re[i]
                re[i] = re[j]
                re[j] = tmp
                tmp = im[i]
                im[i] = im[j]
                im[j] = tmp
            }
        }
        var size = 2
        while (size <= nFft) {
            val half = size / 2
            val step = nFft / size
            var start = 0
            while (start < nFft) {
                for (k in 0 until half) {
                    val c = cosTable[k * step]
                    val s = -sinTable[k * step]
                    val a = start + k
                    val b = a + half
                    val tr = re[b] * c - im[b] * s
                    val ti = re[b] * s + im[b] * c
                    re[b] = re[a] - tr
                    im[b] = im[a] - ti
                    re[a] += tr
                    im[a] += ti
                }
                start += size
            }
            size *= 2
        }
    }
}

package com.jskaleel.epub.engine.tts.indic

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import timber.log.Timber

/**
 * A streaming float-PCM [AudioTrack] that sentences are appended to back to back, so consecutive utterances play
 * without a gap. Every write carries a generation: [flush] bumps it, so audio from a cancelled synthesis that is
 * still in flight is dropped instead of played.
 */
internal class PcmPlayer(private val sampleRate: Int) {
    private val lock = Object()
    private var track: AudioTrack? = null
    private var writtenFrames = 0L
    private var generation = 0L

    /** The current generation; pass it back to [write]. */
    fun generation(): Long = synchronized(lock) { generation }

    /** Blocks while the track's buffer is full. Returns false when [gen] was flushed (the audio is dropped). */
    fun write(gen: Long, samples: FloatArray): Boolean {
        val audio = synchronized(lock) {
            if (gen != generation) return false
            ensureTrack()
        }
        var offset = 0
        while (offset < samples.size) {
            val size = minOf(WRITE_SLICE, samples.size - offset)
            // Written outside the lock (it blocks); re-check the generation between slices.
            val n = audio.write(samples, offset, size, AudioTrack.WRITE_BLOCKING)
            if (n < 0) {
                Timber.w("AudioTrack.write failed: %d", n)
                return false
            }
            synchronized(lock) {
                if (gen != generation) return false
                writtenFrames += n
            }
            offset += n
        }
        return true
    }

    /** Frames written but not played yet. */
    fun pendingFrames(): Long = synchronized(lock) {
        val audio = track ?: return 0
        (writtenFrames - (audio.playbackHeadPosition.toLong() and 0xFFFFFFFFL)).coerceAtLeast(0)
    }

    fun pendingMs(): Long = pendingFrames() * 1000 / sampleRate

    /**
     * Frames the track buffers. A streaming track only starts once its buffer has filled, so whatever is written
     * last must be followed by at least this much (silence) to be heard; kept small (≥ 100 ms) for that reason.
     */
    val bufferFrames: Int = maxOf(
        AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT) /
            Float.SIZE_BYTES,
        sampleRate / 10,
    )

    /** Underruns since the track was created (audible gaps), API 24+. */
    fun underruns(): Int = synchronized(lock) { track?.underrunCount ?: 0 }

    private fun applyPitch(pitch: Float) {
        synchronized(lock) {
            val audio = track ?: return
            runCatching { audio.playbackParams = PlaybackParams().setSpeed(1f).setPitch(pitch) }
                .onFailure { Timber.w(it, "pitch %.2f not supported", pitch) }
        }
    }

    var pitch: Float = 1f
        set(value) {
            field = value
            applyPitch(value)
        }

    /**
     * Drops everything queued and invalidates in-flight writes. The track is released rather than flushed: after a
     * flush some devices reset the playback head later, which would break [pendingFrames].
     */
    fun flush() = synchronized(lock) {
        generation++
        track?.let { audio ->
            runCatching {
                audio.pause()
                audio.flush()
            }
            audio.release()
        }
        track = null
        writtenFrames = 0
    }

    fun release() = synchronized(lock) {
        generation++
        track?.release()
        track = null
        writtenFrames = 0
    }

    private fun ensureTrack(): AudioTrack {
        val audio = track ?: AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferFrames * Float.SIZE_BYTES)
            .build()
            .also {
                track = it
                writtenFrames = 0
                applyPitch(pitch)
            }
        if (audio.playState != AudioTrack.PLAYSTATE_PLAYING) audio.play()
        return audio
    }

    private companion object {
        const val WRITE_SLICE = 4096
    }
}

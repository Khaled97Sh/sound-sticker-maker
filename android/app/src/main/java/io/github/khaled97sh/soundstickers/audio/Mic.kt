package io.github.khaled97sh.soundstickers.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** Records from the microphone straight to memory, up to 10 seconds. */
object Mic {
    private const val RATE = 44_100

    /**
     * Records until [keepGoing] turns false or 10 s pass. [onLevel] gets elapsed ms and the loudness 0..1.
     * The caller must hold RECORD_AUDIO.
     */
    @SuppressLint("MissingPermission")
    suspend fun record(keepGoing: () -> Boolean, onLevel: (Long, Float) -> Unit): Clip = withContext(Dispatchers.IO) {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, RATE / 5))
        val max = (RATE * OggOpus.MAX_MS / 1000).toInt()
        val all = ShortArray(max)
        var n = 0
        val chunk = ShortArray(RATE / 20)
        rec.startRecording()
        try {
            while (currentCoroutineContext().isActive && keepGoing() && n < max) {
                val r = rec.read(chunk, 0, minOf(chunk.size, max - n))
                if (r <= 0) continue
                chunk.copyInto(all, n, 0, r)
                n += r
                var p = 0
                for (i in 0 until r) p = maxOf(p, kotlin.math.abs(chunk[i].toInt()))
                onLevel(n * 1000L / RATE, p / 32768f)
            }
        } finally {
            rec.stop(); rec.release()
        }
        Clip(all.copyOf(n), RATE)
    }
}

/** Plays a clip from memory (used to preview the chosen part before saving). */
object Speaker {
    @Volatile private var track: AudioTrack? = null

    suspend fun play(c: Clip) = withContext(Dispatchers.IO) {
        stop()
        if (c.samples.isEmpty()) return@withContext
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(c.rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(c.samples.size * 2)
            .build()
        track = t
        t.write(c.samples, 0, c.samples.size)
        t.play()
        delay(c.durationMs + 100)
        if (track === t) stop()
    }

    fun stop() {
        track?.let { runCatching { it.stop() }; it.release() }
        track = null
    }
}

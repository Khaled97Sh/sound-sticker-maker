package io.github.khaled97sh.soundstickers.audio

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A mono 16-bit sound in memory. */
class Clip(val samples: ShortArray, val rate: Int) {
    val durationMs: Long get() = samples.size * 1000L / rate
}

/** Pure sound processing: trim, resample, even out the loudness, fade. No Android here. */
object Pcm {

    fun trim(c: Clip, startMs: Long, endMs: Long): Clip {
        val a = (startMs * c.rate / 1000).toInt().coerceIn(0, c.samples.size)
        val b = (endMs * c.rate / 1000).toInt().coerceIn(a, c.samples.size)
        return Clip(c.samples.copyOfRange(a, b), c.rate)
    }

    /** Linear resampling; good enough for short voice and meme sounds. */
    fun resample(c: Clip, to: Int): Clip {
        if (c.rate == to || c.samples.isEmpty()) return Clip(c.samples.copyOf(), to)
        val n = (c.samples.size.toLong() * to / c.rate).toInt()
        val out = ShortArray(n)
        val step = c.rate.toDouble() / to
        for (i in 0 until n) {
            val pos = i * step
            val j = pos.toInt()
            val f = pos - j
            val s0 = c.samples[min(j, c.samples.size - 1)]
            val s1 = c.samples[min(j + 1, c.samples.size - 1)]
            out[i] = (s0 + (s1 - s0) * f).toInt().toShort()
        }
        return Clip(out, to)
    }

    /**
     * Brings the sound to a steady loudness (about -16 dBFS RMS) without letting any peak pass -1 dBFS,
     * so quiet recordings get louder and loud ones get calmer. Silence is left alone.
     */
    fun normalize(c: Clip, targetRms: Double = 0.158, peakCeiling: Double = 0.89): Clip {
        if (c.samples.isEmpty()) return c
        var sum = 0.0
        var peak = 0
        for (s in c.samples) { sum += s.toDouble() * s; peak = max(peak, abs(s.toInt())) }
        val rms = sqrt(sum / c.samples.size) / 32768.0
        if (peak < 33 || rms < 1e-4) return c
        val gain = min(targetRms / rms, peakCeiling * 32767.0 / peak)
        val out = ShortArray(c.samples.size) { (c.samples[it] * gain).toInt().coerceIn(-32768, 32767).toShort() }
        return Clip(out, c.rate)
    }

    /** Short fade in and out so the sticker does not click when it starts or stops. */
    fun fade(c: Clip, ms: Int = 8): Clip {
        val n = min(c.rate * ms / 1000, c.samples.size / 2)
        if (n <= 0) return c
        val out = c.samples.copyOf()
        for (i in 0 until n) {
            val g = i.toDouble() / n
            out[i] = (out[i] * g).toInt().toShort()
            out[out.size - 1 - i] = (out[out.size - 1 - i] * g).toInt().toShort()
        }
        return Clip(out, c.rate)
    }

    /** Loudest point in each of [buckets] slices, 0..1, for drawing the waveform. */
    fun peaks(c: Clip, buckets: Int): FloatArray {
        val out = FloatArray(buckets)
        if (c.samples.isEmpty()) return out
        val per = max(1, c.samples.size / buckets)
        for (b in 0 until buckets) {
            val from = b * per
            if (from >= c.samples.size) break
            val to = min(c.samples.size, from + per)
            var p = 0
            for (i in from until to) p = max(p, abs(c.samples[i].toInt()))
            out[b] = p / 32768f
        }
        return out
    }

    /** Everything a sticker sound needs before encoding: cut, mono 48 kHz, even loudness, soft edges. */
    fun prepare(c: Clip, startMs: Long, endMs: Long): Clip =
        fade(normalize(resample(trim(c, startMs, endMs), OggOpus.RATE)))
}

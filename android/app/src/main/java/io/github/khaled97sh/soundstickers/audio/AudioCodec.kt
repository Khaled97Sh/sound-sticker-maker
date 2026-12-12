package io.github.khaled97sh.soundstickers.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Decodes and encodes sound with the phone's own codecs (no ffmpeg, no server). */
object AudioCodec {

    /** Longest part of a picked file we load, so a full song does not fill the memory. */
    const val MAX_INPUT_MS = 180_000L

    /** Reads the first audio track of any audio or video file into a mono clip. */
    fun decode(ctx: Context, uri: Uri): Clip {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(ctx, uri, null)
            val track = (0 until ex.trackCount).firstOrNull {
                ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("no audio track")
            ex.selectTrack(track)
            val inFmt = ex.getTrackFormat(track)
            // Decoders keep the encoder's priming samples at the start. The player drops them, so we must too,
            // or the sound arrives late against the picture.
            val delay = if (inFmt.containsKey(MediaFormat.KEY_ENCODER_DELAY)) inFmt.getInteger(MediaFormat.KEY_ENCODER_DELAY) else 0
            Log.i("SoundStickers", "audio track: $inFmt")
            val codec = MediaCodec.createDecoderByType(inFmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(inFmt, null, null, 0)
            codec.start()
            var rate = inFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = inFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var float = false
            val out = ShortBuilder()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            try {
                while (true) {
                    if (!inputDone) {
                        val i = codec.dequeueInputBuffer(10_000)
                        if (i >= 0) {
                            val n = ex.readSampleData(codec.getInputBuffer(i)!!, 0)
                            if (n < 0 || ex.sampleTime > MAX_INPUT_MS * 1000) {
                                codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0)
                                ex.advance()
                            }
                        }
                    }
                    val o = codec.dequeueOutputBuffer(info, 10_000)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val f = codec.outputFormat
                        rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        float = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    } else if (o >= 0) {
                        val buf = codec.getOutputBuffer(o)!!.order(ByteOrder.LITTLE_ENDIAN)
                        buf.position(info.offset); buf.limit(info.offset + info.size)
                        if (float) mixFloat(buf.asFloatBuffer().let { fb -> FloatArray(fb.remaining()).also { fb.get(it) } }, channels, out)
                        else mixShort(buf.asShortBuffer().let { sb -> ShortArray(sb.remaining()).also { sb.get(it) } }, channels, out)
                        codec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                        if (out.size.toLong() * 1000 / rate > MAX_INPUT_MS) break
                    }
                }
            } finally {
                codec.stop(); codec.release()
            }
            val all = out.toArray()
            Log.i("SoundStickers", "decoded ${all.size} samples at $rate Hz, dropping $delay priming samples")
            return Clip(if (delay in 1 until all.size) all.copyOfRange(delay, all.size) else all, rate)
        } finally {
            ex.release()
        }
    }

    private fun mixShort(s: ShortArray, ch: Int, out: ShortBuilder) {
        if (ch <= 1) { s.forEach { out.add(it) }; return }
        var i = 0
        while (i + ch <= s.size) {
            var sum = 0
            for (c in 0 until ch) sum += s[i + c]
            out.add((sum / ch).toShort()); i += ch
        }
    }

    private fun mixFloat(s: FloatArray, ch: Int, out: ShortBuilder) {
        val n = maxOf(ch, 1)
        var i = 0
        while (i + n <= s.size) {
            var sum = 0f
            for (c in 0 until n) sum += s[i + c]
            out.add(((sum / n).coerceIn(-1f, 1f) * 32767).toInt().toShort()); i += n
        }
    }

    fun hasOpusEncoder(): Boolean = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
        info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_AUDIO_OPUS, ignoreCase = true) }
    }

    /** Encodes a mono 48 kHz clip into an Ogg Opus file (bytes) with the phone's Opus encoder. */
    fun encodeOpus(c: Clip, bitrate: Int = 32_000): ByteArray {
        require(c.rate == OggOpus.RATE) { "Opus needs 48 kHz" }
        val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, OggOpus.RATE, 1).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS)
        codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
        val packets = mutableListOf<ByteArray>()
        var preSkip = -1
        val pcm = ByteBuffer.allocate(c.samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        c.samples.forEach { pcm.putShort(it) }
        pcm.flip()
        var fed = 0L
        var inputDone = false
        val info = MediaCodec.BufferInfo()
        try {
            while (true) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val dst = codec.getInputBuffer(i)!!
                        dst.clear()
                        val n = minOf(dst.remaining() and 1.inv(), pcm.remaining(), 960 * 2 * 4)
                        val pts = fed * 1_000_000 / OggOpus.RATE
                        if (n <= 0) {
                            codec.queueInputBuffer(i, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val slice = pcm.slice(); slice.limit(n)
                            dst.put(slice); pcm.position(pcm.position() + n)
                            codec.queueInputBuffer(i, 0, n, pts, 0)
                            fed += n / 2
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (preSkip < 0) preSkip = preSkipFrom(codec.outputFormat)
                } else if (o >= 0) {
                    val buf = codec.getOutputBuffer(o)!!
                    buf.position(info.offset); buf.limit(info.offset + info.size)
                    val bytes = ByteArray(info.size).also { buf.get(it) }
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                        if (preSkip < 0) preSkip = preSkipFromHead(bytes)
                    } else if (bytes.isNotEmpty()) {
                        packets += bytes
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
        } finally {
            codec.stop(); codec.release()
        }
        // 312 samples (6.5 ms) is libopus' usual look-ahead when the encoder does not say.
        return OggOpus.write(packets, if (preSkip < 0) 312 else preSkip, c.samples.size.toLong())
    }

    /** csd-1 holds the encoder delay in nanoseconds; csd-0 may hold a full OpusHead. */
    private fun preSkipFrom(f: MediaFormat): Int {
        f.getByteBuffer("csd-1")?.let { b ->
            if (b.remaining() >= 8) {
                val ns = b.duplicate().order(ByteOrder.LITTLE_ENDIAN).long
                if (ns in 1..1_000_000_000L) return (ns * OggOpus.RATE / 1_000_000_000L).toInt()
            }
        }
        f.getByteBuffer("csd-0")?.let { b ->
            val bytes = ByteArray(b.remaining()).also { b.duplicate().get(it) }
            return preSkipFromHead(bytes)
        }
        return -1
    }

    /** Finds "OpusHead" in a codec-config buffer and reads its pre-skip field. */
    private fun preSkipFromHead(bytes: ByteArray): Int {
        val tag = "OpusHead".toByteArray()
        for (i in 0..bytes.size - 19) {
            if ((0 until 8).all { bytes[i + it] == tag[it] }) {
                return (bytes[i + 10].toInt() and 0xFF) or ((bytes[i + 11].toInt() and 0xFF) shl 8)
            }
        }
        return -1
    }

    private class ShortBuilder {
        private var a = ShortArray(1 shl 16)
        var size = 0; private set
        fun add(s: Short) {
            if (size == a.size) a = a.copyOf(a.size * 2)
            a[size++] = s
        }
        fun toArray() = a.copyOf(size)
    }
}

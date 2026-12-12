package io.github.khaled97sh.soundstickers.video

import java.io.ByteArrayOutputStream

/**
 * Builds an animated WebP from still WebP frames. A WebP animation is a RIFF file with a VP8X header,
 * an ANIM chunk and one ANMF chunk per frame; each ANMF just wraps the bitstream chunks of a still image,
 * so Android's own still encoder is all we need (no native library).
 */
object AnimatedWebp {
    const val MAX_BYTES = 500 * 1024
    const val MAX_MS = 10_000L
    const val MIN_FRAME_MS = 8

    class Info(val frames: Int, val durationMs: Long, val minFrameMs: Int, val width: Int, val height: Int, val animated: Boolean)

    fun mux(stills: List<ByteArray>, frameMs: List<Int>, width: Int, height: Int): ByteArray {
        require(stills.size == frameMs.size && stills.isNotEmpty())
        val frames = stills.map { bitstream(it) }
        val anyAlpha = frames.any { it.alpha }

        val body = ByteArrayOutputStream()
        body.write("WEBP".toByteArray())
        body.write(chunk("VP8X", ByteArray(10).also {
            it[0] = (0x02 or (if (anyAlpha) 0x10 else 0)).toByte()
            le24(it, 4, width - 1); le24(it, 7, height - 1)
        }))
        body.write(chunk("ANIM", ByteArray(6)))  // background 0, loop forever
        frames.forEachIndexed { i, f ->
            val head = ByteArray(16)
            le24(head, 6, width - 1); le24(head, 9, height - 1)
            le24(head, 12, frameMs[i])
            head[15] = 0  // alpha-blend, no disposal
            body.write(chunk("ANMF", head + f.bytes))
        }
        val out = ByteArrayOutputStream()
        out.write("RIFF".toByteArray())
        out.write(le32(body.size()))
        out.write(body.toByteArray())
        return out.toByteArray()
    }

    private class Frame(val bytes: ByteArray, val alpha: Boolean)

    /** The image chunks (ALPH, VP8, VP8L) of a still WebP, ready to go inside an ANMF. */
    private fun bitstream(still: ByteArray): Frame {
        require(still.size > 20 && String(still, 0, 4) == "RIFF" && String(still, 8, 4) == "WEBP") { "not a WebP" }
        val out = ByteArrayOutputStream()
        var alpha = false
        var at = 12
        while (at + 8 <= still.size) {
            val id = String(still, at, 4)
            val size = u32(still, at + 4)
            val end = at + 8 + size
            if (end > still.size) break
            if (id == "ALPH" || id == "VP8 " || id == "VP8L") {
                out.write(chunk(id, still.copyOfRange(at + 8, end)))
                if (id == "ALPH") alpha = true
            }
            at = end + (size and 1)
        }
        require(out.size() > 0) { "no image data in frame" }
        return Frame(out.toByteArray(), alpha)
    }

    /** Reads frame count and timing back, the way WhatsApp's checker will. Null if not a WebP. */
    fun inspect(b: ByteArray): Info? {
        if (b.size < 20 || String(b, 0, 4) != "RIFF" || String(b, 8, 4) != "WEBP") return null
        var frames = 0; var total = 0L; var min = Int.MAX_VALUE
        var w = 0; var h = 0; var animated = false
        var at = 12
        while (at + 8 <= b.size) {
            val id = String(b, at, 4)
            val size = u32(b, at + 4)
            val d = at + 8
            if (d + size > b.size) return null
            when (id) {
                "VP8X" -> { animated = b[d].toInt() and 0x02 != 0; w = r24(b, d + 4) + 1; h = r24(b, d + 7) + 1 }
                "ANMF" -> { val ms = r24(b, d + 12); frames++; total += ms; min = minOf(min, ms) }
            }
            at = d + size + (size and 1)
        }
        return Info(frames, total, if (frames == 0) 0 else min, w, h, animated)
    }

    /** True when the file meets the animated-sticker rules of WhatsApp's validator. */
    fun problem(b: ByteArray): String? {
        val i = inspect(b) ?: return "not a WebP"
        return when {
            b.size > MAX_BYTES -> "larger than 500 KB"
            !i.animated || i.frames < 2 -> "not animated"
            i.width != 512 || i.height != 512 -> "not 512x512"
            i.minFrameMs < MIN_FRAME_MS -> "a frame is shorter than 8 ms"
            i.durationMs > MAX_MS -> "longer than 10 seconds"
            else -> null
        }
    }

    private fun chunk(id: String, data: ByteArray): ByteArray {
        val o = ByteArrayOutputStream()
        o.write(id.toByteArray()); o.write(le32(data.size)); o.write(data)
        if (data.size and 1 == 1) o.write(0)
        return o.toByteArray()
    }

    private fun le32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
    private fun le24(b: ByteArray, at: Int, v: Int) { b[at] = v.toByte(); b[at + 1] = (v shr 8).toByte(); b[at + 2] = (v shr 16).toByte() }
    private fun r24(b: ByteArray, at: Int) = (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or ((b[at + 2].toInt() and 0xFF) shl 16)
    private fun u32(b: ByteArray, at: Int) = r24(b, at) or ((b[at + 3].toInt() and 0x7F) shl 24)
}

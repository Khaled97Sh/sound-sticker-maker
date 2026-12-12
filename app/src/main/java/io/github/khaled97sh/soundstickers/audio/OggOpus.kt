package io.github.khaled97sh.soundstickers.audio

import java.io.ByteArrayOutputStream

/**
 * Our own Ogg Opus file writer (RFC 7845) and checker. Android's encoder gives raw Opus packets;
 * this puts them in an Ogg file laid out exactly as WhatsApp checks it:
 * "OggS" at 0, "OpusHead" at 28, duration = (last granule - pre-skip) / 48000.
 */
object OggOpus {
    const val RATE = 48_000
    private const val VENDOR = "SoundStickers"

    /**
     * @param packets raw Opus packets in order
     * @param preSkip encoder delay in 48 kHz samples
     * @param pcmSamples real length of the sound in 48 kHz samples (trims the padding of the last packet)
     */
    fun write(packets: List<ByteArray>, preSkip: Int, pcmSamples: Long, serial: Int = 0x53535431): ByteArray {
        val out = ByteArrayOutputStream()
        var seq = 0
        out.write(page(listOf(opusHead(preSkip)), granule = 0, serial = serial, seq = seq++, flags = 0x02))
        out.write(page(listOf(opusTags()), granule = 0, serial = serial, seq = seq++, flags = 0))

        val endGranule = preSkip + pcmSamples
        var granule = 0L
        var pending = mutableListOf<ByteArray>()
        var segs = 0
        fun flush(last: Boolean) {
            val g = if (last) minOf(granule, endGranule).coerceAtLeast(0) else granule
            out.write(page(pending, granule = g, serial = serial, seq = seq++, flags = if (last) 0x04 else 0))
            pending = mutableListOf(); segs = 0
        }
        packets.forEachIndexed { i, p ->
            val need = p.size / 255 + 1
            if (segs + need > 255 || (pending.isNotEmpty() && pending.sumOf { it.size } > 4000)) flush(last = false)
            pending += p; segs += need
            granule += packetSamples(p)
            if (i == packets.lastIndex) flush(last = true)
        }
        if (packets.isEmpty()) flush(last = true)
        return out.toByteArray()
    }

    private fun opusHead(preSkip: Int): ByteArray {
        val b = ByteArray(19)
        "OpusHead".toByteArray().copyInto(b, 0)
        b[8] = 1                     // version
        b[9] = 1                     // channels: mono
        le16(b, 10, preSkip)
        le32(b, 12, RATE.toLong())   // original input rate
        le16(b, 16, 0)               // output gain
        b[18] = 0                    // channel mapping family 0
        return b
    }

    private fun opusTags(): ByteArray {
        val v = VENDOR.toByteArray()
        val b = ByteArray(8 + 4 + v.size + 4)
        "OpusTags".toByteArray().copyInto(b, 0)
        le32(b, 8, v.size.toLong())
        v.copyInto(b, 12)
        le32(b, 12 + v.size, 0)      // no user comments
        return b
    }

    private fun page(packets: List<ByteArray>, granule: Long, serial: Int, seq: Int, flags: Int): ByteArray {
        val lacing = ByteArrayOutputStream()
        packets.forEach { p ->
            var n = p.size
            while (n >= 255) { lacing.write(255); n -= 255 }
            lacing.write(n)
        }
        val table = lacing.toByteArray()
        val body = packets.fold(ByteArray(0)) { acc, p -> acc + p }
        val h = ByteArray(27 + table.size)
        "OggS".toByteArray().copyInto(h, 0)
        h[4] = 0
        h[5] = flags.toByte()
        for (i in 0 until 8) h[6 + i] = (granule ushr (8 * i)).toByte()
        le32(h, 14, serial.toLong())
        le32(h, 18, seq.toLong())
        // 22..25: CRC, filled below
        h[26] = table.size.toByte()
        table.copyInto(h, 27)
        val pageBytes = h + body
        le32(pageBytes, 22, crc(pageBytes))
        return pageBytes
    }

    /** Samples (at 48 kHz) in one Opus packet, from its TOC byte (RFC 6716, 3.1). */
    fun packetSamples(p: ByteArray): Int {
        if (p.isEmpty()) return 0
        val toc = p[0].toInt() and 0xFF
        val config = toc shr 3
        val frame = when {
            config < 12 -> intArrayOf(480, 960, 1920, 2880)[config and 3]   // SILK 10/20/40/60 ms
            config < 16 -> intArrayOf(480, 960)[config and 1]               // Hybrid 10/20 ms
            else -> intArrayOf(120, 240, 480, 960)[config and 3]            // CELT 2.5/5/10/20 ms
        }
        val frames = when (toc and 3) {
            0 -> 1
            1, 2 -> 2
            else -> if (p.size > 1) p[1].toInt() and 0x3F else 0
        }
        return frame * frames
    }

    private val CRC_TABLE = IntArray(256) { i ->
        var r = i shl 24
        repeat(8) { r = if (r and 0x80000000.toInt() != 0) (r shl 1) xor 0x04C11DB7 else r shl 1 }
        r
    }

    /** Ogg page checksum: CRC-32, polynomial 0x04C11DB7, not reflected, start 0. */
    fun crc(data: ByteArray): Long {
        var c = 0
        for (b in data) c = (c shl 8) xor CRC_TABLE[((c ushr 24) xor (b.toInt() and 0xFF)) and 0xFF]
        return c.toLong() and 0xFFFFFFFFL
    }

    private fun le16(b: ByteArray, at: Int, v: Int) { b[at] = v.toByte(); b[at + 1] = (v shr 8).toByte() }
    private fun le32(b: ByteArray, at: Int, v: Long) { for (i in 0 until 4) b[at + i] = (v ushr (8 * i)).toByte() }

    /** Result of checking a sound file the way WhatsApp does before it accepts a pack. */
    data class Check(val ok: Boolean, val durationMs: Long, val problem: String?)

    const val MAX_BYTES = 1_000_000
    const val MAX_MS = 10_000L

    /** Same rules as WhatsApp's validator: size, "OggS", "OpusHead" at 28, 0 < duration <= 10 s. */
    fun check(bytes: ByteArray): Check {
        if (bytes.isEmpty()) return Check(false, 0, "empty")
        if (bytes.size > MAX_BYTES) return Check(false, 0, "larger than 1 MB")
        if (bytes.size < 47 || String(bytes, 0, 4) != "OggS" || String(bytes, 28, 8) != "OpusHead") return Check(false, 0, "not Ogg Opus")
        val preSkip = (bytes[38].toInt() and 0xFF) or ((bytes[39].toInt() and 0xFF) shl 8)
        // Walk the pages from the start (page sizes come from each segment table) to find the last one.
        var at = 0
        var last = -1
        while (at + 27 <= bytes.size && String(bytes, at, 4) == "OggS") {
            val nSeg = bytes[at + 26].toInt() and 0xFF
            if (at + 27 + nSeg > bytes.size) return Check(false, 0, "cut page")
            var body = 0
            for (k in 0 until nSeg) body += bytes[at + 27 + k].toInt() and 0xFF
            val next = at + 27 + nSeg + body
            if (next > bytes.size) return Check(false, 0, "cut page")
            last = at
            at = next
        }
        if (last < 0 || at != bytes.size) return Check(false, 0, "broken Ogg pages")
        var granule = 0L
        for (k in 0 until 8) granule = granule or ((bytes[last + 6 + k].toLong() and 0xFF) shl (8 * k))
        val ms = (granule - preSkip) * 1000 / RATE
        return when {
            ms <= 0 -> Check(false, ms, "no sound")
            ms > MAX_MS -> Check(false, ms, "longer than 10 seconds")
            else -> Check(true, ms, null)
        }
    }
}

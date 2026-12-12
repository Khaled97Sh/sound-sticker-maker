package io.github.khaled97sh.soundstickers

import io.github.khaled97sh.soundstickers.audio.Clip
import io.github.khaled97sh.soundstickers.audio.OggOpus
import io.github.khaled97sh.soundstickers.audio.Pcm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OggOpusTest {
    /** A packet with a CELT 20 ms, one-frame header (TOC 0xFC) and some payload. */
    private fun packet(size: Int = 40) = ByteArray(size) { if (it == 0) 0xFC.toByte() else (it * 7).toByte() }

    private fun file(seconds: Double, preSkip: Int = 312): ByteArray {
        val samples = (seconds * 48000).toLong()
        val packets = List((samples / 960 + 1).toInt()) { packet() }
        return OggOpus.write(packets, preSkip, samples)
    }

    @Test fun layoutMatchesWhatsAppChecks() {
        val b = file(2.0)
        assertEquals("OggS", String(b, 0, 4))
        assertEquals("OpusHead", String(b, 28, 8))
        assertEquals(312, (b[38].toInt() and 0xFF) or ((b[39].toInt() and 0xFF) shl 8))
    }

    @Test fun durationIsExact() {
        val c = OggOpus.check(file(2.5))
        assertTrue(c.problem, c.ok)
        assertEquals(2500L, c.durationMs)
    }

    @Test fun tooLongIsRefused() {
        val c = OggOpus.check(file(10.5))
        assertFalse(c.ok)
    }

    @Test fun exactlyTenSecondsPasses() = assertTrue(OggOpus.check(file(10.0)).ok)

    @Test fun garbageIsRefused() {
        assertFalse(OggOpus.check(ByteArray(0)).ok)
        assertFalse(OggOpus.check(ByteArray(100)).ok)
        val b = file(1.0)
        assertFalse(OggOpus.check(b.copyOf(b.size - 5)).ok)
    }

    @Test fun packetSampleCounts() {
        assertEquals(960, OggOpus.packetSamples(byteArrayOf(0xFC.toByte())))      // CELT 20 ms
        assertEquals(480, OggOpus.packetSamples(byteArrayOf(0xF0.toByte())))      // CELT 10 ms
        assertEquals(1920, OggOpus.packetSamples(byteArrayOf(0xFD.toByte(), 0)))  // two frames
    }

    @Test fun pageCrcIsValid() {
        // Recompute each page's checksum with the CRC field zeroed and compare.
        val b = file(1.0)
        var at = 0
        while (at < b.size) {
            val nSeg = b[at + 26].toInt() and 0xFF
            var body = 0
            for (k in 0 until nSeg) body += b[at + 27 + k].toInt() and 0xFF
            val len = 27 + nSeg + body
            val page = b.copyOfRange(at, at + len)
            val stored = (0 until 4).sumOf { (page[22 + it].toLong() and 0xFF) shl (8 * it) }
            for (k in 22..25) page[k] = 0
            assertEquals(stored, OggOpus.crc(page))
            at += len
        }
    }

    @Test fun writesSampleForFfprobe() {
        System.getenv("OGG_OUT")?.let { File(it).writeBytes(file(3.0)) }
    }

    // --- Pcm ---
    private fun sine(amp: Double, ms: Int, rate: Int = 44100) =
        Clip(ShortArray(rate * ms / 1000) { (amp * 32767 * Math.sin(it * 0.05)).toInt().toShort() }, rate)

    @Test fun trimAndResample() {
        val c = Pcm.trim(sine(0.5, 2000), 500, 1500)
        assertEquals(1000L, c.durationMs)
        val r = Pcm.resample(c, 48000)
        assertEquals(48000, r.samples.size)
        assertEquals(48000, r.rate)
    }

    @Test fun normalizeRaisesQuietAndKeepsPeaksSafe() {
        val quiet = Pcm.normalize(sine(0.02, 500))
        assertTrue(quiet.samples.maxOf { Math.abs(it.toInt()) } > 3000)
        val loud = Pcm.normalize(sine(1.0, 500))
        assertTrue(loud.samples.maxOf { Math.abs(it.toInt()) } <= (0.9 * 32767).toInt() + 1)
    }

    @Test fun silenceStaysSilent() {
        val s = Pcm.normalize(Clip(ShortArray(4800), 48000))
        assertTrue(s.samples.all { it.toInt() == 0 })
    }
}

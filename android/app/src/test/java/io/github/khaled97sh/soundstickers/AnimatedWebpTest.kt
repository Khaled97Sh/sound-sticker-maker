package io.github.khaled97sh.soundstickers

import io.github.khaled97sh.soundstickers.video.AnimatedWebp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AnimatedWebpTest {
    private val still = javaClass.getResourceAsStream("/still.webp")!!.readBytes()

    @Test fun muxAndInspect() {
        val b = AnimatedWebp.mux(List(5) { still }, List(5) { 100 }, 64, 64)
        val i = AnimatedWebp.inspect(b)!!
        assertTrue(i.animated)
        assertEquals(5, i.frames)
        assertEquals(500L, i.durationMs)
        assertEquals(100, i.minFrameMs)
        assertEquals(64, i.width)
    }

    @Test fun validatorRules() {
        // 64x64 sample, so the size rule is the first to complain.
        assertEquals("not 512x512", AnimatedWebp.problem(AnimatedWebp.mux(List(3) { still }, List(3) { 100 }, 64, 64)))
        assertEquals("not animated", AnimatedWebp.problem(still))
        assertNotNull(AnimatedWebp.problem(AnimatedWebp.mux(List(2) { still }, listOf(100, 4), 512, 512)))
        assertEquals("a frame is shorter than 8 ms", AnimatedWebp.problem(AnimatedWebp.mux(List(2) { still }, listOf(100, 4), 512, 512)))
        assertEquals("longer than 10 seconds", AnimatedWebp.problem(AnimatedWebp.mux(List(3) { still }, List(3) { 3400 }, 512, 512)))
        assertNull(AnimatedWebp.problem(AnimatedWebp.mux(List(10) { still }, List(10) { 100 }, 512, 512)))
    }

    @Test fun writesSampleForWebpmux() {
        System.getenv("WEBP_OUT")?.let { File(it).writeBytes(AnimatedWebp.mux(List(6) { still }, List(6) { 80 }, 64, 64)) }
    }
}

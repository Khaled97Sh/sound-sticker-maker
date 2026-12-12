package io.github.khaled97sh.soundstickers

import io.github.khaled97sh.soundstickers.data.PackStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class PackStoreTest {
    private val root = Files.createTempDirectory("packs").toFile()
    private val store = PackStore(root)
    private val tray = { b: ByteArray -> b.copyOf(2) }

    @Test fun addRemoveAndVersion() {
        val p = store.create(" Funny ", " Me ")
        assertEquals("Funny", p.name)
        var s = store.addSticker(p.id, byteArrayOf(1, 2, 3), byteArrayOf(9), listOf("😂"), tray)
        assertEquals(2, s.version)
        assertTrue(store.file(p.id, "tray.png").exists())
        s = store.addSticker(p.id, byteArrayOf(4), null, listOf("🔥"), tray)
        assertEquals(listOf("s_1.webp", "s_2.webp"), s.stickers.map { it.image })
        assertEquals(null, s.stickers[1].sound)
        s = store.removeSticker(p.id, "s_1.webp", tray)!!
        assertFalse(store.file(p.id, "s_1.opus").exists())
        // A new sticker never reuses a deleted sticker's file name.
        s = store.addSticker(p.id, byteArrayOf(5), null, listOf("👍"), tray)
        assertEquals(listOf("s_2.webp", "s_3.webp"), s.stickers.map { it.image })
        assertEquals(s, store.get(p.id))
    }

    @Test fun unsafeIdsAreRejected() {
        assertNull(store.get("../x"))
        assertFalse(PackStore.isSafeName("a/b"))
        assertFalse(PackStore.isSafeName(".."))
        assertTrue(PackStore.isSafeName("pack_123"))
    }
}

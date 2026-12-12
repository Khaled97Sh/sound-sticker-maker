package io.github.khaled97sh.soundstickers

import io.github.khaled97sh.soundstickers.provider.WhatsApp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppVersionTest {
    @Test fun comparesDottedVersions() {
        assertTrue(WhatsApp.atLeast("2.26.48.10", "2.26.48.10"))
        assertTrue(WhatsApp.atLeast("2.26.48.11", "2.26.48.10"))
        assertTrue(WhatsApp.atLeast("2.26.49.1", "2.26.48.10"))
        assertTrue(WhatsApp.atLeast("2.27.1.1", "2.26.48.10"))
        assertFalse(WhatsApp.atLeast("2.26.48.9", "2.26.48.10"))
        assertFalse(WhatsApp.atLeast("2.25.99.99", "2.26.48.10"))
        assertTrue(WhatsApp.atLeast("2.26.48.10.beta", "2.26.48.10"))
    }
}

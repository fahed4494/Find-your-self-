package com.findyourself.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Normalization/matching tests. They deliberately use neutral sample
 * words and personal-list hashes, never printing any seed contents.
 */
class BlocklistTest {

    @Test
    fun normalizeFoldsCaseDiacriticsAndSeparators() {
        assertEquals("cafe", Blocklist.normalize("Café"))
        assertEquals("hello", Blocklist.normalize("h.e.l.l.o"))
        assertEquals("hello", Blocklist.normalize("HELLO"))
        assertEquals("salam", Blocklist.normalize("s4l4m"))
    }

    @Test
    fun normalizeFoldsArabicLetters() {
        assertEquals(
            Blocklist.normalize("ايمان"),
            Blocklist.normalize("إيمان")
        )
        assertEquals(
            Blocklist.normalize("مدرسة"),
            Blocklist.normalize("مدرسه")
        )
    }

    @Test
    fun personalItemMatchesVariantsAndSites() {
        val personal = setOf(Blocklist.hashOf("blocked-example"))
        assertTrue(Blocklist.isBlocked("blocked-example", personal))
        assertTrue(Blocklist.isBlocked("www.blocked-example.com/path", personal))
        assertTrue(Blocklist.isBlocked("B L O C K E D-E X A M P L E", personal) ||
            Blocklist.textContainsBlocked("b l o c k e d example", setOf(Blocklist.hashOf("blockedexample"))))
        assertFalse(Blocklist.isBlocked("perfectly-fine-site", personal))
        assertFalse(Blocklist.isBlocked("", personal))
    }

    @Test
    fun textScanFindsSpacedSpellings() {
        val personal = setOf(Blocklist.hashOf("secretword"))
        assertTrue(Blocklist.textContainsBlocked("this has s e c r e t w o r d inside", personal))
        assertTrue(Blocklist.textContainsBlocked("a SECRETWORD here", personal))
        assertFalse(Blocklist.textContainsBlocked("a perfectly normal sentence", personal))
        assertFalse(Blocklist.textContainsBlocked("", personal))
    }

    @Test
    fun hashIsStableAndNotPlaintext() {
        val h = Blocklist.hashOf("Sample")
        assertEquals(h, Blocklist.hashOf("sample"))
        assertEquals(64, h.length)
        assertFalse(h.contains("sample"))
    }
}

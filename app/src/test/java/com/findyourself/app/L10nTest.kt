package com.findyourself.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class L10nTest {
    @Test fun resolvePrefAndSystem() {
        assertEquals("en", L10n.resolve("en", "ar"))
        assertEquals("es", L10n.resolve("es", "en"))
        assertEquals("ar", L10n.resolve("ar", "es"))
        assertEquals("en", L10n.resolve("", "en"))
        assertEquals("es", L10n.resolve("", "es"))
        assertEquals("ar", L10n.resolve("", "fr"))
        assertEquals("ar", L10n.resolve("bogus", "ar"))
    }

    @Test fun translatesUiEnEs() {
        assertEquals("Protection", L10n.translate("الحماية", "en"))
        assertEquals("Protección", L10n.translate("الحماية", "es"))
        assertTrue(L10n.translate("🛡️ تفعيل الحماية تلقائيًا", "en").contains("automatically"))
        assertTrue(L10n.translate("مهام اليوم", "es").contains("Tareas"))
        assertEquals("الحماية", L10n.translate("الحماية", "ar"))
    }

    @Test fun interpolatedAndDigits() {
        val en = L10n.translate("✅ مهام اليوم: 2 من 4", "en")
        assertTrue(en.contains("Today's tasks")); assertTrue(en.contains("of 4"))
        assertTrue(L10n.translate("تقدمك نحو ٩٠ يومًا: ٥٠٪", "en").contains("90"))
    }

    @Test fun religiousContentStaysArabic() {
        val verse = Content.VERSES[0].text
        assertEquals(verse, L10n.translate(verse, "en"))
        val hadith = Content.HADITHS[0].text
        assertEquals(hadith, L10n.translate(hadith, "es"))
    }
}

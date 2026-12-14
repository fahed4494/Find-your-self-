package com.findyourself.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilesTest {
    @Test fun scheduleWrapsMidnight() {
        assertTrue(Profiles.scheduleActive(23, 6, 23))
        assertTrue(Profiles.scheduleActive(23, 6, 3))
        assertFalse(Profiles.scheduleActive(23, 6, 12))
        assertFalse(Profiles.scheduleActive(23, 6, 6))
    }
    @Test fun scheduleSameDay() {
        assertTrue(Profiles.scheduleActive(9, 17, 9))
        assertTrue(Profiles.scheduleActive(9, 17, 16))
        assertFalse(Profiles.scheduleActive(9, 17, 17))
    }
    @Test fun longPhraseDeterministic() {
        assertEquals(StrictUnlock.longPhrase("abc"), StrictUnlock.longPhrase("abc"))
        assertTrue(StrictUnlock.longPhrase("abc").split(" ").size >= 14)
    }
    @Test fun friendCodeHashStable() {
        assertEquals(StrictUnlock.hash("fys-1234-5678"), StrictUnlock.hash("FYS-1234-5678"))
    }
}

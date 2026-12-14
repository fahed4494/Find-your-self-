package com.findyourself.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CounterTest {
    private val day = Counter.DAY_MS
    private val start = 1_700_000_000_000L

    @Test
    fun streakCountsWholeDays() {
        assertEquals(0L, Counter.streakDays(start, start))
        assertEquals(0L, Counter.streakDays(start, start + day - 1))
        assertEquals(1L, Counter.streakDays(start, start + day))
        assertEquals(90L, Counter.streakDays(start, start + 90 * day + 1234))
        assertEquals(0L, Counter.streakDays(0L, start))
    }

    @Test
    fun milestonesEarnedAndNext() {
        assertEquals(emptyList<Int>(), Counter.earnedMilestones(0))
        assertEquals(listOf(1, 3, 7), Counter.earnedMilestones(10))
        assertEquals(14, Counter.nextMilestone(10))
        assertEquals(90, Counter.nextMilestone(89))
        assertNull(Counter.nextMilestone(365))
    }

    @Test
    fun relapsePreservesTotalsAndBest() {
        val now = start + 20 * day
        val r = Counter.applyRelapse(start, now, totalCleanDays = 50, bestStreakDays = 30)
        assertEquals(now, r.newStartMs)
        assertEquals(70L, r.newTotalCleanDays)
        assertEquals(30L, r.newBestStreakDays)

        val r2 = Counter.applyRelapse(start, start + 100 * day, 50, 30)
        assertEquals(150L, r2.newTotalCleanDays)
        assertEquals(100L, r2.newBestStreakDays)
    }
}

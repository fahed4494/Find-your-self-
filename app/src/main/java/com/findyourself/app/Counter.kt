package com.findyourself.app

/**
 * Pure recovery-counter logic (unit-tested, no Android dependencies).
 *
 * Days are counted in whole 24-hour periods since the streak start.
 * A relapse resets the current streak but preserves [totalCleanDays]
 * and every milestone already earned.
 */
object Counter {
    const val DAY_MS: Long = 24L * 60 * 60 * 1000

    val MILESTONES: List<Int> = listOf(1, 3, 7, 14, 21, 30, 45, 60, 90, 180, 365)

    fun streakDays(startMs: Long, nowMs: Long): Long {
        if (startMs <= 0L || nowMs <= startMs) return 0L
        return (nowMs - startMs) / DAY_MS
    }

    /** Milestones earned by the best streak ever reached. */
    fun earnedMilestones(bestStreakDays: Long): List<Int> =
        MILESTONES.filter { it <= bestStreakDays }

    fun nextMilestone(currentStreakDays: Long): Int? =
        MILESTONES.firstOrNull { it > currentStreakDays }

    data class RelapseResult(
        val newStartMs: Long,
        val newTotalCleanDays: Long,
        val newBestStreakDays: Long
    )

    fun applyRelapse(
        startMs: Long,
        nowMs: Long,
        totalCleanDays: Long,
        bestStreakDays: Long
    ): RelapseResult {
        val finished = streakDays(startMs, nowMs)
        return RelapseResult(
            newStartMs = nowMs,
            newTotalCleanDays = totalCleanDays + finished,
            newBestStreakDays = maxOf(bestStreakDays, finished)
        )
    }
}

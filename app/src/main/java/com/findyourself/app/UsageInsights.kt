package com.findyourself.app

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import java.util.Calendar

/**
 * On-device usage insights from UsageStats (user-granted Usage Access):
 * today's screen time, app-open counts and the most-used risky apps.
 * Nothing leaves the device; without the grant everything reads zero
 * and the UI explains how to grant it.
 */
object UsageInsights {

    data class AppUsage(
        val packageName: String,
        val label: String,
        val foregroundMs: Long,
        val opens: Int
    )

    data class Today(
        val totalForegroundMs: Long,
        val totalOpens: Int,
        val riskyForegroundMs: Long,
        val topRisky: List<AppUsage>,
        val hasData: Boolean
    )

    private fun startOfTodayMs(nowMs: Long): Long =
        Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun today(context: Context, nowMs: Long = System.currentTimeMillis()): Today {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE)
            as? UsageStatsManager ?: return Today(0, 0, 0, emptyList(), false)
        val begin = startOfTodayMs(nowMs)
        val stats = try {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, begin, nowMs)
        } catch (_: Exception) {
            null
        } ?: return Today(0, 0, 0, emptyList(), false)
        if (stats.isEmpty()) return Today(0, 0, 0, emptyList(), false)

        val foregroundByPkg = mutableMapOf<String, Long>()
        for (s in stats) {
            if (s.totalTimeInForeground > 0) {
                foregroundByPkg[s.packageName] =
                    (foregroundByPkg[s.packageName] ?: 0L) + s.totalTimeInForeground
            }
        }

        // App opens: count foreground transitions, ignoring repeats of
        // the same package back-to-back (activity switches inside an app).
        val opensByPkg = mutableMapOf<String, Int>()
        try {
            val events = usm.queryEvents(begin, nowMs)
            val event = UsageEvents.Event()
            var lastPkg: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForeground =
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                        (Build.VERSION.SDK_INT >= 29 &&
                            event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
                if (isForeground && event.packageName != lastPkg) {
                    lastPkg = event.packageName
                    opensByPkg[event.packageName] =
                        (opensByPkg[event.packageName] ?: 0) + 1
                }
            }
        } catch (_: Exception) {
            // Opens are best-effort; foreground time above still stands.
        }

        val riskyLabels = Content.RISKY_APPS.toMap()
        val topRisky = riskyLabels.keys
            .map { pkg ->
                AppUsage(
                    pkg, riskyLabels[pkg] ?: pkg,
                    foregroundByPkg[pkg] ?: 0L, opensByPkg[pkg] ?: 0
                )
            }
            .filter { it.foregroundMs > 0 || it.opens > 0 }
            .sortedByDescending { it.foregroundMs }
            .take(5)

        return Today(
            totalForegroundMs = foregroundByPkg.values.sum(),
            totalOpens = opensByPkg.values.sum(),
            riskyForegroundMs = riskyLabels.keys.sumOf { foregroundByPkg[it] ?: 0L },
            topRisky = topRisky,
            hasData = foregroundByPkg.isNotEmpty()
        )
    }

    /** True when today's risky-app time reached the profile daily limit. */
    fun dailyLimitReached(context: Context, limitMinutes: Int): Boolean {
        if (limitMinutes <= 0) return false
        return today(context).riskyForegroundMs >= limitMinutes * 60_000L
    }

    fun formatDuration(ms: Long): String {
        val minutes = ms / 60_000L
        return when {
            minutes < 1 -> "أقل من دقيقة"
            minutes < 60 -> "$minutes دقيقة"
            else -> "${minutes / 60} ساعة و${minutes % 60} دقيقة"
        }
    }
}

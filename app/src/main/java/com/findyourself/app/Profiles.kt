package com.findyourself.app

import java.util.Calendar

/**
 * Protection profiles (original design, inspired by the general idea of
 * focus-app profiles): Always / Night / Study-Focus / Custom.
 *
 * Each profile has its own toggles (apps, websites, keywords,
 * Reels/Shorts, notification silencing), an optional daily schedule and
 * an optional daily limit for risky apps. The effective protection at
 * any moment is the union of the profiles active right now, so a
 * scheduled profile can only tighten protection, never loosen the
 * always-on baseline. A short "take a break" pause relaxes only the
 * focus-session layer, never the baseline.
 */
object Profiles {

    const val ALWAYS = "always"
    const val NIGHT = "night"
    const val FOCUS = "focus"
    const val CUSTOM = "custom"

    val ALL = listOf(ALWAYS, NIGHT, FOCUS, CUSTOM)

    fun label(profile: String): String = when (profile) {
        ALWAYS -> "🛡️ دائمًا"
        NIGHT -> "🌙 الليل"
        FOCUS -> "🎯 دراسة / تركيز"
        else -> "⚙️ مخصص"
    }

    fun description(profile: String): String = when (profile) {
        ALWAYS -> "الحماية الأساسية التي لا تنام."
        NIGHT -> "تشديد تلقائي في ساعات الليل الخطرة."
        FOCUS -> "حظر أقوى أثناء المذاكرة والعمل وجلسات التركيز."
        else -> "ملفك الخاص بجدولك وحدودك."
    }

    // ---- Defaults (first run) ----
    fun defaultEnabled(profile: String): Boolean = profile == ALWAYS || profile == NIGHT
    fun defaultScheduleEnabled(profile: String): Boolean = profile == NIGHT
    fun defaultStartHour(profile: String): Int = when (profile) {
        NIGHT -> 23; FOCUS -> 9; CUSTOM -> 18; else -> 0
    }
    fun defaultEndHour(profile: String): Int = when (profile) {
        NIGHT -> 6; FOCUS -> 17; CUSTOM -> 22; else -> 0
    }

    /** Pure schedule check, unit-tested. Window may wrap past midnight. */
    fun scheduleActive(startHour: Int, endHour: Int, hour: Int): Boolean {
        if (startHour == endHour) return true
        return if (startHour < endHour) hour in startHour until endHour
        else hour >= startHour || hour < endHour
    }

    data class Effective(
        val activeProfiles: List<String>,
        val blockApps: Boolean,
        val blockWebsites: Boolean,
        val blockKeywords: Boolean,
        val blockReels: Boolean,
        val silenceNotifications: Boolean,
        /** Smallest positive daily limit among active profiles, 0 = none. */
        val dailyLimitMinutes: Int,
        val focusSessionActive: Boolean,
        val onBreak: Boolean
    )

    fun isProfileActive(store: Store, profile: String, nowMs: Long): Boolean {
        if (!store.profileEnabled(profile)) return false
        if (profile == ALWAYS) return true
        if (profile == FOCUS && isFocusSessionActive(store, nowMs)) return true
        if (!store.profileScheduleEnabled(profile)) return false
        val hour = Calendar.getInstance().apply { timeInMillis = nowMs }
            .get(Calendar.HOUR_OF_DAY)
        return scheduleActive(
            store.profileStartHour(profile), store.profileEndHour(profile), hour
        )
    }

    fun isFocusSessionActive(store: Store, nowMs: Long): Boolean =
        store.focusUntilMs > nowMs && store.breakUntilMs <= nowMs

    fun isOnBreak(store: Store, nowMs: Long): Boolean =
        store.focusUntilMs > nowMs && store.breakUntilMs > nowMs

    fun effective(store: Store, nowMs: Long = System.currentTimeMillis()): Effective {
        val active = ALL.filter { isProfileActive(store, it, nowMs) }
        // Legacy global toggles still gate the baseline shield.
        val reels = active.any { store.profileToggle(it, Store.PROFILE_REELS) } &&
            store.blockReels
        val keywords = active.any { store.profileToggle(it, Store.PROFILE_KEYWORDS) } &&
            store.blockKeywords
        val limits = active.map { store.profileDailyLimit(it) }.filter { it > 0 }
        return Effective(
            activeProfiles = active,
            blockApps = active.any { store.profileToggle(it, Store.PROFILE_APPS) },
            blockWebsites = active.any { store.profileToggle(it, Store.PROFILE_WEBSITES) },
            blockKeywords = keywords,
            blockReels = reels,
            silenceNotifications = active.any { store.profileToggle(it, Store.PROFILE_SILENCE) },
            dailyLimitMinutes = limits.minOrNull() ?: 0,
            focusSessionActive = isFocusSessionActive(store, nowMs),
            onBreak = isOnBreak(store, nowMs)
        )
    }
}

package com.findyourself.app

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * All app state lives in private SharedPreferences on the device.
 * Personal blocklist items and the PIN are stored only as hashes.
 */
class Store(private val context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("find_your_self", Context.MODE_PRIVATE)

    // ---- Recovery counter ----
    var streakStartMs: Long
        get() = prefs.getLong(KEY_STREAK_START, 0L)
        set(v) = prefs.edit().putLong(KEY_STREAK_START, v).apply()

    var totalCleanDays: Long
        get() = prefs.getLong(KEY_TOTAL_CLEAN, 0L)
        set(v) = prefs.edit().putLong(KEY_TOTAL_CLEAN, v).apply()

    var bestStreakDays: Long
        get() = prefs.getLong(KEY_BEST_STREAK, 0L)
        set(v) = prefs.edit().putLong(KEY_BEST_STREAK, v).apply()

    var whyIStarted: String
        get() = prefs.getString(KEY_WHY, "") ?: ""
        set(v) = prefs.edit().putString(KEY_WHY, v).apply()

    fun ensureStreakStarted(nowMs: Long) {
        if (streakStartMs <= 0L) streakStartMs = nowMs
    }

    fun recordRelapse(nowMs: Long) {
        val r = Counter.applyRelapse(streakStartMs, nowMs, totalCleanDays, bestStreakDays)
        prefs.edit()
            .putLong(KEY_STREAK_START, r.newStartMs)
            .putLong(KEY_TOTAL_CLEAN, r.newTotalCleanDays)
            .putLong(KEY_BEST_STREAK, r.newBestStreakDays)
            .apply()
    }

    /** Keeps best-streak up to date as time passes (certificates never shrink). */
    fun refreshBestStreak(nowMs: Long) {
        val current = Counter.streakDays(streakStartMs, nowMs)
        if (current > bestStreakDays) bestStreakDays = current
    }

    // ---- Daily tasks ----
    fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun isTaskDone(taskId: String, dateKey: String = todayKey()): Boolean =
        prefs.getBoolean("task_${dateKey}_$taskId", false)

    fun setTaskDone(taskId: String, done: Boolean, dateKey: String = todayKey()) {
        prefs.edit().putBoolean("task_${dateKey}_$taskId", done).apply()
    }

    var quranMinutes: Int
        get() = prefs.getInt(KEY_QURAN_MIN, 15)
        set(v) = prefs.edit().putInt(KEY_QURAN_MIN, v).apply()

    // ---- Blind personal blocklist (hashes only) ----
    val personalHashes: Set<String>
        get() = prefs.getStringSet(KEY_PERSONAL_HASHES, emptySet()) ?: emptySet()

    val personalCount: Int get() = personalHashes.size

    /** Returns true if the item was newly added. */
    fun addPersonalItem(raw: String): Boolean {
        val h = Blocklist.hashOf(raw)
        if (h.isEmpty() || h in personalHashes) return false
        prefs.edit().putStringSet(KEY_PERSONAL_HASHES, personalHashes + h).apply()
        return true
    }

    /** Removal requires re-entering the exact item; the list is never shown. */
    fun removePersonalItem(raw: String): Boolean {
        val h = Blocklist.hashOf(raw)
        if (h.isEmpty() || h !in personalHashes) return false
        prefs.edit().putStringSet(KEY_PERSONAL_HASHES, personalHashes - h).apply()
        return true
    }

    // ---- Protection toggles ----
    var blockReels: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_REELS, true)
        set(v) = prefs.edit().putBoolean(KEY_BLOCK_REELS, v).apply()

    var blockKeywords: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_KEYWORDS, true)
        set(v) = prefs.edit().putBoolean(KEY_BLOCK_KEYWORDS, v).apply()

    var blockCount: Int
        get() = prefs.getInt(KEY_BLOCK_COUNT, 0)
        set(v) = prefs.edit().putInt(KEY_BLOCK_COUNT, v).apply()

    // ---- Strict mode (best-effort until Device Owner phase) ----
    var strictUntilMs: Long
        get() = prefs.getLong(KEY_STRICT_UNTIL, 0L)
        set(v) = prefs.edit().putLong(KEY_STRICT_UNTIL, v).apply()

    fun isStrictActive(nowMs: Long): Boolean = strictUntilMs > nowMs

    // ---- Language ("" = follow system; ar/en/es) ----
    var language: String
        get() = prefs.getString(KEY_LANGUAGE, "") ?: ""
        set(v) = prefs.edit().putString(KEY_LANGUAGE, v).apply()

    // ---- Appearance ----
    var accentColor: Int
        get() = prefs.getInt(KEY_ACCENT, DEFAULT_ACCENT)
        set(v) = prefs.edit().putInt(KEY_ACCENT, v).apply()

    var disguise: String
        get() = prefs.getString(KEY_DISGUISE, DisguiseManager.FIND_YOUR_SELF) ?: DisguiseManager.FIND_YOUR_SELF
        set(v) = prefs.edit().putString(KEY_DISGUISE, v).apply()

    var appearanceStyle: String
        get() = prefs.getString(KEY_APPEARANCE_STYLE, AppearanceStyle.NEAR_BLACK)
            ?: AppearanceStyle.NEAR_BLACK
        set(v) = prefs.edit().putString(KEY_APPEARANCE_STYLE, v).apply()

    // ---- Theme + block-screen image ----
    var themeMode: String
        get() = prefs.getString(KEY_THEME_MODE, Ui.THEME_DARK) ?: Ui.THEME_DARK
        set(v) = prefs.edit().putString(KEY_THEME_MODE, v).apply()

    /** emerald (default) | dawn | night | white_gold | custom */
    var blockImage: String
        get() = prefs.getString(KEY_BLOCK_IMAGE, "emerald") ?: "emerald"
        set(v) = prefs.edit().putString(KEY_BLOCK_IMAGE, v).apply()

    // ---- Protection mode + night window ----
    /** guard | timer | strict (segmented control on Home) */
    var protectionMode: String
        get() = prefs.getString(KEY_PROTECTION_MODE, "block") ?: "block"
        set(v) = prefs.edit().putString(KEY_PROTECTION_MODE, v).apply()

    var nightGuardEnabled: Boolean
        get() = prefs.getBoolean(KEY_NIGHT_ENABLED, false)
        set(v) = prefs.edit().putBoolean(KEY_NIGHT_ENABLED, v).apply()

    var nightStartHour: Int
        get() = prefs.getInt(KEY_NIGHT_START, 23)
        set(v) = prefs.edit().putInt(KEY_NIGHT_START, v).apply()

    var nightEndHour: Int
        get() = prefs.getInt(KEY_NIGHT_END, 6)
        set(v) = prefs.edit().putInt(KEY_NIGHT_END, v).apply()

    fun isNightWindowActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!nightGuardEnabled) return false
        val hour = java.util.Calendar.getInstance()
            .apply { timeInMillis = nowMs }.get(java.util.Calendar.HOUR_OF_DAY)
        return if (nightStartHour <= nightEndHour) hour in nightStartHour until nightEndHour
        else hour >= nightStartHour || hour < nightEndHour
    }

    // ---- Onboarding ----
    var onboarded: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDED, false)
        set(v) = prefs.edit().putBoolean(KEY_ONBOARDED, v).apply()

    // ---- App Guard (Usage Access + overlay) ----
    var appGuardEnabled: Boolean
        get() = prefs.getBoolean(KEY_GUARD_ENABLED, false)
        set(v) = prefs.edit().putBoolean(KEY_GUARD_ENABLED, v).apply()

    var guardedPackages: Set<String>
        get() = prefs.getStringSet(KEY_GUARDED_PACKAGES, emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet(KEY_GUARDED_PACKAGES, v).apply()

    // ---- Relapse history (dates only, for stats) ----
    val relapseHistoryMs: List<Long>
        get() = (prefs.getString(KEY_RELAPSE_HISTORY, "") ?: "")
            .split(",").mapNotNull { it.toLongOrNull() }

    fun recordRelapseWithHistory(nowMs: Long) {
        val history = (relapseHistoryMs + nowMs).takeLast(50)
        prefs.edit().putString(KEY_RELAPSE_HISTORY, history.joinToString(",")).apply()
        recordRelapse(nowMs)
    }

    /** Task completion counts for the last [days] days, oldest first. */
    fun taskHistory(days: Int): List<Pair<String, Int>> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE", L10n.locale(context))
        val taskIds = listOf("quran", "adhkar_morning", "adhkar_evening", "hadith")
        val cal = java.util.Calendar.getInstance()
        val result = mutableListOf<Pair<String, Int>>()
        for (offset in days - 1 downTo 0) {
            val c = cal.clone() as java.util.Calendar
            c.add(java.util.Calendar.DAY_OF_YEAR, -offset)
            val key = fmt.format(c.time)
            result.add(labelFmt.format(c.time) to taskIds.count { isTaskDone(it, key) })
        }
        return result
    }

    // ---- Automatic protection setup ----
    var setupInProgress: Boolean
        get() = prefs.getBoolean(KEY_SETUP_IN_PROGRESS, false)
        set(v) = prefs.edit().putBoolean(KEY_SETUP_IN_PROGRESS, v).apply()

    /** Step whose system screen is currently open ("" when none). */
    var setupPendingStep: String
        get() = prefs.getString(KEY_SETUP_PENDING_STEP, "") ?: ""
        set(v) = prefs.edit().putString(KEY_SETUP_PENDING_STEP, v).apply()

    var setupSkippedSteps: Set<String>
        get() = prefs.getStringSet(KEY_SETUP_SKIPPED, emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet(KEY_SETUP_SKIPPED, v).apply()

    /** Accessibility service is configuring Private DNS in Settings. */
    var dnsAutoPending: Boolean
        get() = prefs.getBoolean(KEY_DNS_AUTO_PENDING, false)
        set(v) = prefs.edit().putBoolean(KEY_DNS_AUTO_PENDING, v).apply()

    var dnsAutoDeadlineMs: Long
        get() = prefs.getLong(KEY_DNS_AUTO_DEADLINE, 0L)
        set(v) = prefs.edit().putLong(KEY_DNS_AUTO_DEADLINE, v).apply()

    /** idle | pending | done | failed */
    var dnsAutoStatus: String
        get() = prefs.getString(KEY_DNS_AUTO_STATUS, "idle") ?: "idle"
        set(v) = prefs.edit().putString(KEY_DNS_AUTO_STATUS, v).apply()

    var protectionActivated: Boolean
        get() = prefs.getBoolean(KEY_PROTECTION_ACTIVATED, false)
        set(v) = prefs.edit().putBoolean(KEY_PROTECTION_ACTIVATED, v).apply()

    // ---- Protection profiles / focus session ----
    fun profileEnabled(profile: String): Boolean =
        prefs.getBoolean("profile_${profile}_enabled", Profiles.defaultEnabled(profile))
    fun setProfileEnabled(profile: String, v: Boolean) =
        prefs.edit().putBoolean("profile_${profile}_enabled", v).apply()
    fun profileScheduleEnabled(profile: String): Boolean =
        prefs.getBoolean("profile_${profile}_schedule", Profiles.defaultScheduleEnabled(profile))
    fun setProfileScheduleEnabled(profile: String, v: Boolean) =
        prefs.edit().putBoolean("profile_${profile}_schedule", v).apply()
    fun profileStartHour(profile: String): Int =
        prefs.getInt("profile_${profile}_start", Profiles.defaultStartHour(profile))
    fun setProfileStartHour(profile: String, v: Int) =
        prefs.edit().putInt("profile_${profile}_start", v).apply()
    fun profileEndHour(profile: String): Int =
        prefs.getInt("profile_${profile}_end", Profiles.defaultEndHour(profile))
    fun setProfileEndHour(profile: String, v: Int) =
        prefs.edit().putInt("profile_${profile}_end", v).apply()
    fun profileDailyLimit(profile: String): Int =
        prefs.getInt("profile_${profile}_limit_min", 0)
    fun setProfileDailyLimit(profile: String, v: Int) =
        prefs.edit().putInt("profile_${profile}_limit_min", v).apply()
    fun profileToggle(profile: String, field: String): Boolean =
        prefs.getBoolean("profile_${profile}_$field", field != PROFILE_SILENCE || profile == Profiles.NIGHT || profile == Profiles.FOCUS)
    fun setProfileToggle(profile: String, field: String, v: Boolean) =
        prefs.edit().putBoolean("profile_${profile}_$field", v).apply()

    var focusUntilMs: Long
        get() = prefs.getLong(KEY_FOCUS_UNTIL, 0L)
        set(v) = prefs.edit().putLong(KEY_FOCUS_UNTIL, v).apply()
    var breakUntilMs: Long
        get() = prefs.getLong(KEY_BREAK_UNTIL, 0L)
        set(v) = prefs.edit().putLong(KEY_BREAK_UNTIL, v).apply()
    /** Previous DND interruption filter to restore, -1 = none saved. */
    var savedDndFilter: Int
        get() = prefs.getInt(KEY_SAVED_DND_FILTER, -1)
        set(v) = prefs.edit().putInt(KEY_SAVED_DND_FILTER, v).apply()

    // ---- Strict-mode unlock method ----
    /** timer | pin | longtext | qr | friend */
    var strictUnlockMethod: String
        get() = prefs.getString(KEY_STRICT_UNLOCK_METHOD, "timer") ?: "timer"
        set(v) = prefs.edit().putString(KEY_STRICT_UNLOCK_METHOD, v).apply()
    var strictUnlockSeed: String
        get() = prefs.getString(KEY_STRICT_UNLOCK_SEED, "") ?: ""
        set(v) = prefs.edit().putString(KEY_STRICT_UNLOCK_SEED, v).apply()
    var strictUnlockHash: String
        get() = prefs.getString(KEY_STRICT_UNLOCK_HASH, "") ?: ""
        set(v) = prefs.edit().putString(KEY_STRICT_UNLOCK_HASH, v).apply()

    // ---- Optional PIN lock (salted hash only) ----
    val pinEnabled: Boolean get() = prefs.contains(KEY_PIN_HASH)

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        prefs.edit()
            .putString(KEY_PIN_SALT, saltHex)
            .putString(KEY_PIN_HASH, pinHash(saltHex, pin))
            .apply()
    }

    fun clearPin() {
        prefs.edit().remove(KEY_PIN_SALT).remove(KEY_PIN_HASH).apply()
    }

    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val expected = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return MessageDigest.isEqual(
            pinHash(salt, pin).toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8)
        )
    }

    private fun pinHash(saltHex: String, pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$saltHex:$pin".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    companion object {
        const val DEFAULT_ACCENT: Int = 0xFF10B981.toInt()
        private const val KEY_STREAK_START = "streak_start_ms"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_TOTAL_CLEAN = "total_clean_days"
        private const val KEY_BEST_STREAK = "best_streak_days"
        private const val KEY_WHY = "why_i_started"
        private const val KEY_QURAN_MIN = "quran_minutes"
        private const val KEY_PERSONAL_HASHES = "personal_block_hashes"
        private const val KEY_BLOCK_REELS = "block_reels"
        private const val KEY_BLOCK_KEYWORDS = "block_keywords"
        private const val KEY_BLOCK_COUNT = "block_count"
        private const val KEY_STRICT_UNTIL = "strict_until_ms"
        private const val KEY_ACCENT = "accent_color"
        private const val KEY_DISGUISE = "disguise"
        private const val KEY_PROTECTION_MODE = "protection_mode"
        private const val KEY_NIGHT_ENABLED = "night_guard_enabled"
        private const val KEY_NIGHT_START = "night_start_hour"
        private const val KEY_NIGHT_END = "night_end_hour"
        private const val KEY_APPEARANCE_STYLE = "appearance_style"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_BLOCK_IMAGE = "block_image"
        private const val KEY_ONBOARDED = "onboarded"
        private const val KEY_GUARD_ENABLED = "app_guard_enabled"
        private const val KEY_GUARDED_PACKAGES = "guarded_packages"
        private const val KEY_RELAPSE_HISTORY = "relapse_history_ms"
        private const val KEY_SETUP_IN_PROGRESS = "setup_in_progress"
        private const val KEY_SETUP_PENDING_STEP = "setup_pending_step"
        private const val KEY_SETUP_SKIPPED = "setup_skipped_steps"
        private const val KEY_DNS_AUTO_PENDING = "dns_auto_pending"
        private const val KEY_DNS_AUTO_DEADLINE = "dns_auto_deadline_ms"
        private const val KEY_DNS_AUTO_STATUS = "dns_auto_status"
        private const val KEY_PROTECTION_ACTIVATED = "protection_activated"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_FOCUS_UNTIL = "focus_until_ms"
        private const val KEY_BREAK_UNTIL = "break_until_ms"
        private const val KEY_SAVED_DND_FILTER = "saved_dnd_filter"
        private const val KEY_STRICT_UNLOCK_METHOD = "strict_unlock_method"
        private const val KEY_STRICT_UNLOCK_SEED = "strict_unlock_seed"
        private const val KEY_STRICT_UNLOCK_HASH = "strict_unlock_hash"
        const val PROFILE_APPS = "apps"
        const val PROFILE_WEBSITES = "websites"
        const val PROFILE_KEYWORDS = "keywords"
        const val PROFILE_REELS = "reels"
        const val PROFILE_SILENCE = "silence"
    }
}

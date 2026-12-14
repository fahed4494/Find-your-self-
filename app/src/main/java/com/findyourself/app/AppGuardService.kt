package com.findyourself.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/**
 * App Guard: blocks user-selected risky apps entirely.
 *
 * Uses Usage Access (granted by the user in system settings) to notice
 * when a user-selected risky app comes to the foreground, then shows the
 * block screen. This deliberately does NOT use an Accessibility service:
 * Play Protect hard-blocks internet-sideloaded APKs that declare one.
 * Everything is checked on-device; no usage data leaves the phone.
 */
class AppGuardService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: Store
    private var lastBlockedPackage: String? = null
    private var lastBlockAtMs: Long = 0L
    private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        startForegroundWithNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!running) {
            running = true
            handler.post(pollRunnable)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            checkForegroundApp()
            handler.postDelayed(this, POLL_MS)
        }
    }

    private fun checkForegroundApp() {
        NotificationSilence.sync(this, store)
        val eff = Profiles.effective(store)
        val limitReached = UsageInsights.dailyLimitReached(this, eff.dailyLimitMinutes)
        val strictLayer = store.isNightWindowActive() || eff.focusSessionActive ||
            limitReached
        if (!eff.blockApps) return
        if (store.protectionMode == "pause" && !store.isStrictActive(System.currentTimeMillis()) && !strictLayer) return
        if (!store.appGuardEnabled && !strictLayer) return
        val guarded = if (strictLayer) {
            store.guardedPackages + Content.RISKY_APPS.map { it.first }
        } else store.guardedPackages
        if (guarded.isEmpty()) return
        val foreground = foregroundPackage() ?: return
        if (foreground == packageName) return
        if (foreground !in guarded) {
            lastBlockedPackage = null
            return
        }
        val now = System.currentTimeMillis()
        // One block screen per entry; brief cooldown avoids relaunch loops
        // while the block screen itself is coming forward.
        if (foreground == lastBlockedPackage && now - lastBlockAtMs < COOLDOWN_MS) return
        lastBlockedPackage = foreground
        lastBlockAtMs = now
        store.blockCount = store.blockCount + 1
        val intent = Intent(this, BlockActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(BlockActivity.EXTRA_REASON, "app_guard")
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            // Background-launch restrictions can refuse this without the
            // overlay permission; setup UI asks the user to grant it.
        }
    }

    /** Most recent app moved to foreground, via usage events. */
    private fun foregroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val end = System.currentTimeMillis()
        val begin = end - LOOKBACK_MS
        val events = try {
            usm.queryEvents(begin, end)
        } catch (_: Exception) {
            return null
        }
        var latestPackage: String? = null
        var latestTime = 0L
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isForeground = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= 29 &&
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            if (isForeground && event.timeStamp >= latestTime) {
                latestTime = event.timeStamp
                latestPackage = event.packageName
            }
        }
        return latestPackage
    }

    private fun startForegroundWithNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Find Your Self", NotificationManager.IMPORTANCE_LOW
            ).apply { description = L10n.tr(this@AppGuardService, "حماية التطبيقات المختارة") }
            manager?.createNotificationChannel(channel)
        }
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Find Your Self")
            .setContentText(L10n.tr(this, "الحماية تعمل على جهازك"))
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "app_guard"
        private const val NOTIFICATION_ID = 1001
        private const val POLL_MS = 900L
        private const val LOOKBACK_MS = 60_000L
        private const val COOLDOWN_MS = 8_000L

        fun start(context: Context) {
            val intent = Intent(context, AppGuardService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AppGuardService::class.java))
        }
    }
}

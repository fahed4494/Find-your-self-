package com.findyourself.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts the optional App Guard after reboot if the user enabled it. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val store = Store(context)
        if ((store.appGuardEnabled && store.guardedPackages.isNotEmpty()) || store.nightGuardEnabled || store.focusUntilMs > System.currentTimeMillis()) {
            try {
                AppGuardService.start(context)
            } catch (_: Exception) {
                // Some OEMs restrict FGS start from boot; the guard also
                // restarts next time the user opens the app.
            }
        }
    }
}

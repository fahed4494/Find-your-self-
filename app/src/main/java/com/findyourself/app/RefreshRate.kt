package com.findyourself.app

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.Display
import android.view.WindowManager

/**
 * Refresh-rate-aware UI.
 *
 * The app never caps animations at 60fps: all motion is driven by the
 * platform vsync (Choreographer / view animators), and on launch we ask
 * the window for the display's highest-refresh mode at the current
 * resolution. Android and the user's own display/battery settings remain
 * in charge — this is a preference vote, not an override.
 *
 * Works from API 23 (display modes); on a Galaxy A52s this reaches the
 * 120Hz mode when the user has enabled it in phone settings.
 */
object RefreshRate {

    data class Info(
        val currentHz: Float,
        val maxHz: Float,
        val supportedHz: List<Float>
    )

    fun info(context: Context): Info {
        val display = displayOf(context)
        val modes = display?.supportedModes?.toList().orEmpty()
        val rates = modes.map { it.refreshRate }.distinct().sorted()
        val current = display?.mode?.refreshRate ?: display?.refreshRate ?: 60f
        return Info(
            currentHz = current,
            maxHz = rates.maxOrNull() ?: current,
            supportedHz = rates
        )
    }

    /** Asks the window for the smoothest mode at the current resolution. */
    fun requestHighest(activity: Activity) {
        val display = displayOf(activity) ?: return
        val currentMode = display.mode ?: return
        val best = display.supportedModes
            .filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            .maxByOrNull { it.refreshRate }
            ?: return
        if (best.modeId == currentMode.modeId) return
        val attrs: WindowManager.LayoutParams = activity.window.attributes
        attrs.preferredDisplayModeId = best.modeId
        if (Build.VERSION.SDK_INT >= 23) {
            @Suppress("DEPRECATION")
            attrs.preferredRefreshRate = best.refreshRate
        }
        activity.window.attributes = attrs
    }

    private fun displayOf(context: Context): Display? {
        return if (Build.VERSION.SDK_INT >= 30 && context is Activity) {
            context.display
        } else {
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
        }
    }
}

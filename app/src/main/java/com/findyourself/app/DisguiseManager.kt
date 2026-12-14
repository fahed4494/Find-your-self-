package com.findyourself.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Optional launcher disguises via activity-aliases declared in the manifest.
 * The default is Find Your Self (no disguise); disguises are opt-in from
 * settings only. Switching enables the target alias first,
 * then disables the others, so the launcher never has zero entries.
 */
object DisguiseManager {
    const val CALCULATOR = "Calculator"
    const val FIND_YOUR_SELF = "FindYourSelf"
    const val PRIVATE = "Private"
    const val NOTES = "Notes"
    const val FILES = "Files"

    val ALL: List<String> = listOf(FIND_YOUR_SELF, CALCULATOR, PRIVATE, NOTES, FILES)

    fun labelFor(disguise: String): String = when (disguise) {
        FIND_YOUR_SELF -> "Find Your Self"
        else -> disguise
    }

    fun current(context: Context): String {
        val pm = context.packageManager
        for (name in ALL) {
            val state = pm.getComponentEnabledSetting(component(context, name))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return name
        }
        // Manifest default (FindYourSelf enabled, disguises disabled) reports as DEFAULT.
        return FIND_YOUR_SELF
    }

    fun switchTo(context: Context, target: String) {
        require(target in ALL) { "Unknown disguise: $target" }
        val pm = context.packageManager
        pm.setComponentEnabledSetting(
            component(context, target),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        for (name in ALL) {
            if (name == target) continue
            pm.setComponentEnabledSetting(
                component(context, name),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    private fun component(context: Context, alias: String): ComponentName =
        ComponentName(context.packageName, "${context.packageName}.alias.$alias")
}

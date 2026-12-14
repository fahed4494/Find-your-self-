package com.findyourself.app

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.provider.Settings

/**
 * One-tap automatic protection setup.
 *
 * Android does not let a normal app silently grant itself Accessibility,
 * overlay, usage access, device admin, or write the system Private DNS
 * setting. So "Activate protection" walks the user through the system
 * approval screens one after another, and — once Accessibility is on —
 * the shield service itself configures the filtered Private DNS in the
 * system settings UI (transparently, after the user tapped Activate).
 * The filtered hostname is never shown for manual copy/paste.
 */
object ProtectionSetup {

    /** Filtered Private DNS provider. Internal only; never displayed. */
    const val FILTERED_DNS_HOST = "family.adguard-dns.com"

    enum class Step { ACCESSIBILITY, OVERLAY, USAGE, NOTIFICATIONS, DEVICE_ADMIN, PRIVATE_DNS, DONE }

    fun accessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.startsWith(context.packageName + "/") }
    }

    fun overlayGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(context)

    fun usageAccessGranted(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun notificationsGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun deviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE)
            as? DevicePolicyManager ?: return false
        return dpm.isAdminActive(ComponentName(context, AdminReceiver::class.java))
    }

    /** True when the active network already uses the filtered Private DNS. */
    fun privateDnsConfigured(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 28) return false
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val props = cm.getLinkProperties(network) ?: return false
        return props.isPrivateDnsActive &&
            props.privateDnsServerName.equals(FILTERED_DNS_HOST, ignoreCase = true)
    }

    fun privateDnsActiveName(context: Context): String? {
        if (Build.VERSION.SDK_INT < 28) return null
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return null
        val props = cm.activeNetwork?.let { cm.getLinkProperties(it) } ?: return null
        return if (props.isPrivateDnsActive) props.privateDnsServerName else null
    }

    fun isStepDone(context: Context, step: Step): Boolean = when (step) {
        Step.ACCESSIBILITY -> accessibilityEnabled(context)
        Step.OVERLAY -> overlayGranted(context)
        Step.USAGE -> usageAccessGranted(context)
        Step.NOTIFICATIONS -> notificationsGranted(context)
        Step.DEVICE_ADMIN -> deviceAdminActive(context)
        Step.PRIVATE_DNS -> Build.VERSION.SDK_INT < 28 || privateDnsConfigured(context)
        Step.DONE -> true
    }

    /** First incomplete step, honouring steps the user chose to skip. */
    fun nextStep(context: Context, skipped: Set<String>): Step {
        for (step in Step.entries) {
            if (step == Step.DONE) return Step.DONE
            if (step.name in skipped) continue
            if (!isStepDone(context, step)) return step
        }
        return Step.DONE
    }

    fun privateDnsSettingsIntents(): List<Intent> = listOf(
        Intent("android.settings.PRIVATE_DNS_SETTINGS"),
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS)
    )
}

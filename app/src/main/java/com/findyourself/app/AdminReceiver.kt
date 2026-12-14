package com.findyourself.app

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Basic Device Admin receiver. Honest scope: this adds friction against
 * quick stopping, but it does NOT prevent uninstall or safe-mode bypass.
 * That requires the future Device Owner phase.
 */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        Toast.makeText(context, "الحماية مفعلة", Toast.LENGTH_SHORT).show()
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Toast.makeText(context, "تم إيقاف الحماية", Toast.LENGTH_SHORT).show()
    }
}

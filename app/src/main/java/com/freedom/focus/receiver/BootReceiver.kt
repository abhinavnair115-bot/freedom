package com.freedom.focus.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.freedom.focus.FreedomApp

/**
 * Ensures Freedom never permanently traps a user after a device reboot.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            FreedomApp.instance.prefs.reconcileAfterReboot()
        }
    }
}

package com.freedom.focus

import android.app.Application
import com.freedom.focus.data.FreedomDatabase
import com.freedom.focus.data.FreedomPrefs
import com.freedom.focus.service.NotificationHelper

class FreedomApp : Application() {
    lateinit var prefs: FreedomPrefs
        private set
    lateinit var db: FreedomDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = FreedomPrefs(this)
        db = FreedomDatabase(this)
        NotificationHelper.ensureChannels(this)
        // Reconcile any stale session from before a device reboot so user is never trapped.
        prefs.reconcileAfterReboot()
    }

    companion object {
        lateinit var instance: FreedomApp
            private set
    }
}

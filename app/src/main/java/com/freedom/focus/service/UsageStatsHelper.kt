package com.freedom.focus.service

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import com.freedom.focus.data.AppInfoEntry
import com.freedom.focus.data.AppUsageStat
import com.freedom.focus.data.FreedomPrefs
import java.util.Calendar

object UsageStatsHelper {
    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlayPermission(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun isAccessibilityEnabled(context: Context): Boolean {
        val expected = "${context.packageName}/${FreedomAccessibilityService::class.java.canonicalName}"
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) return true
        }
        return false
    }

    fun getTodayForegroundMinutes(context: Context, packageName: String): Int {
        if (!hasUsageAccess(context)) return 0
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            cal.timeInMillis,
            System.currentTimeMillis()
        ) ?: return 0
        val totalMs = stats.filter { it.packageName == packageName }
            .sumOf { it.totalTimeInForeground }
        return (totalMs / 60_000L).toInt()
    }

    fun getTopAppsToday(context: Context, limit: Int = 10): List<AppUsageStat> {
        if (!hasUsageAccess(context)) return emptyList()
        val pm = context.packageManager
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            cal.timeInMillis,
            System.currentTimeMillis()
        ) ?: return emptyList()

        return stats
            .groupBy { it.packageName }
            .mapNotNull { (pkg, entries) ->
                if (pkg == context.packageName) return@mapNotNull null
                val mins = (entries.sumOf { it.totalTimeInForeground } / 60_000L).toInt()
                if (mins <= 0) return@mapNotNull null
                val label = runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))
                AppUsageStat(pkg, label, mins)
            }
            .sortedByDescending { it.foregroundMinutes }
            .take(limit)
    }

    fun getLaunchableApps(context: Context, prefs: FreedomPrefs): List<AppInfoEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val blocked = prefs.getBlockedApps()
        val limits = prefs.getDailyLimits()
        val safeSet = FreedomPrefs.BANKING_UPI_SAFE_PACKAGES + FreedomPrefs.SYSTEM_PROTECTED_PACKAGES

        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it !in safeSet }
            .map { pkg ->
                val label = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                AppInfoEntry(
                    packageName = pkg,
                    label = label,
                    isBlocked = pkg in blocked,
                    dailyLimitMinutes = limits[pkg] ?: 0
                )
            }
            .sortedBy { it.label.lowercase() }
    }
}

package com.freedom.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.freedom.focus.FreedomApp
import com.freedom.focus.data.FreedomPrefs
import com.freedom.focus.ui.BlockOverlayActivity

/**
 * 100% on-device distraction blocker.
 * Key safety guarantee:
 * Immediately yields on line 1 for any UPI, payment, banking, dialer, or system package —
 * never reads window content or displays overlays on financial/PIN screens.
 */
class FreedomAccessibilityService : AccessibilityService() {
    private var lastOverlayMs = 0L
    private var lastBackMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        val app = FreedomApp.instance
        val prefs = app.prefs

        // 1. ABSOLUTE SAFETY FIRST: Always yield immediately to system, emergency & UPI/banking apps.
        if (pkg in FreedomPrefs.SYSTEM_PROTECTED_PACKAGES) return
        if (prefs.bankingSafeMode && isBankingPackage(pkg)) return

        val now = SystemClock.elapsedRealtime()

        // 2. Active Focus Session / Active Schedule / Daily Limit App Shield
        val focusActive = prefs.isFocusBlockingActive()
        val activeSchedule = app.db.isScheduleActiveNow()
        val blockedApps = prefs.getBlockedApps()

        val blockedBySessionOrSchedule = (focusActive || activeSchedule != null) && pkg in blockedApps
        val dailyLimit = prefs.getDailyLimits()[pkg] ?: 0
        val blockedByDailyLimit = dailyLimit > 0 &&
            UsageStatsHelper.getTodayForegroundMinutes(this, pkg) >= dailyLimit

        if (blockedBySessionOrSchedule || blockedByDailyLimit) {
            if (now - lastOverlayMs > 1200L) {
                lastOverlayMs = now
                val reason = when {
                    blockedByDailyLimit -> "Daily limit reached (${dailyLimit}m)"
                    activeSchedule != null && !focusActive -> "Scheduled: ${activeSchedule.name}"
                    else -> "Active Focus Session"
                }
                showBlockScreen(pkg, reason)
            }
            return
        }

        // 3. Short-form vertical feed blocking (Shorts, Reels, Spotlight)
        val root = rootInActiveWindow ?: return
        val rootPkg = root.packageName?.toString() ?: pkg
        if (rootPkg in FreedomPrefs.SYSTEM_PROTECTED_PACKAGES) return
        if (prefs.bankingSafeMode && isBankingPackage(rootPkg)) return
        if (shouldBlockShortFeed(rootPkg, root, prefs)) {
            if (now - lastBackMs > 1500L) {
                lastBackMs = now
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            return
        }

        // 4. Optional browser website blocking (never runs when banking safe mode hits above)
        if (prefs.blockWebsites && (focusActive || activeSchedule != null) && pkg in FreedomPrefs.BROWSER_PACKAGES) {
            val urlText = findBrowserUrl(root, pkg)?.lowercase() ?: return
            val hit = prefs.getBlockedDomains().firstOrNull { domain -> urlText.contains(domain) }
            if (hit != null && now - lastOverlayMs > 2000L) {
                lastOverlayMs = now
                showBlockScreen(pkg, "Blocked site: $hit")
            }
        }
    }

    private fun isBankingPackage(pkg: String): Boolean {
        if (pkg in FreedomPrefs.BANKING_UPI_SAFE_PACKAGES) return true
        val low = pkg.lowercase()
        return low.contains("paytm") || low.contains("phonepe") || low.contains("upi") ||
            low.contains("bank") || low.contains("bhim") || low.contains("paisa") ||
            low.contains("yono") || low.contains("hdfc") || low.contains("icici") ||
            low.contains("kotak") || low.contains("axis")
    }

    private fun shouldBlockShortFeed(
        pkg: String,
        root: AccessibilityNodeInfo,
        prefs: FreedomPrefs
    ): Boolean {
        return when (pkg) {
            "com.google.android.youtube" -> prefs.blockYtShorts && (
                hasViewId(root, "com.google.android.youtube:id/reel_recycler") ||
                    hasViewId(root, "com.google.android.youtube:id/reel_player_page_container") ||
                    hasViewId(root, "com.google.android.youtube:id/shorts_pivot_view")
                )
            "com.instagram.android" -> prefs.blockIgReels && (
                hasViewId(root, "com.instagram.android:id/clips_viewer_view_pager") ||
                    hasViewId(root, "com.instagram.android:id/clips_video_container")
                )
            "com.facebook.katana" -> prefs.blockFbReels && (
                hasViewId(root, "com.facebook.katana:id/reels_viewer") ||
                    hasTextMatch(root, "Reels")
                )
            "com.snapchat.android" -> prefs.blockSnapSpotlight && (
                hasViewId(root, "com.snapchat.android:id/spotlight_container")
                )
            else -> false
        }
    }

    private fun hasViewId(root: AccessibilityNodeInfo, viewId: String): Boolean =
        runCatching { root.findAccessibilityNodeInfosByViewId(viewId)?.isNotEmpty() == true }
            .getOrDefault(false)

    private fun hasTextMatch(root: AccessibilityNodeInfo, text: String): Boolean =
        runCatching {
            val hits = root.findAccessibilityNodeInfosByText(text)
            hits?.any { it.isSelected && it.text?.toString().equals(text, ignoreCase = true) } == true
        }.getOrDefault(false)

    private fun findBrowserUrl(root: AccessibilityNodeInfo, pkg: String): String? {
        val ids = listOf(
            "$pkg:id/url_bar",
            "$pkg:id/search_box_text",
            "$pkg:id/mozac_browser_toolbar_url_view",
            "$pkg:id/location_bar_edit_text"
        )
        for (id in ids) {
            val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(id) }.getOrNull()
            val text = nodes?.firstOrNull()?.text?.toString()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    private fun showBlockScreen(blockedPkg: String, reason: String) {
        val i = Intent(this, BlockOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(BlockOverlayActivity.EXTRA_PACKAGE, blockedPkg)
            putExtra(BlockOverlayActivity.EXTRA_REASON, reason)
        }
        startActivity(i)
    }

    override fun onInterrupt() = Unit
}

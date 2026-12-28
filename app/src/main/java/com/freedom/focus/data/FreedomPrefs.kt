package com.freedom.focus.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fast synchronous preferences store used by UI, ForegroundService, and AccessibilityService.
 * Uses SystemClock.elapsedRealtime() for active session deadlines so changing phone clock
 * cannot bypass a focus session or Strict Mode.
 */
class FreedomPrefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("freedom_prefs", Context.MODE_PRIVATE)

    private val _sessionFlow = MutableStateFlow(loadSession())
    val sessionFlow: StateFlow<ActiveSessionState> = _sessionFlow.asStateFlow()

    private val _blockedAppsFlow = MutableStateFlow(getBlockedApps())
    val blockedAppsFlow: StateFlow<Set<String>> = _blockedAppsFlow.asStateFlow()

    private val _darkThemeFlow = MutableStateFlow(isDarkTheme())
    val darkThemeFlow: StateFlow<Boolean> = _darkThemeFlow.asStateFlow()

    fun loadSession(): ActiveSessionState {
        val phase = runCatching {
            SessionPhase.valueOf(sp.getString(KEY_PHASE, SessionPhase.IDLE.name) ?: SessionPhase.IDLE.name)
        }.getOrDefault(SessionPhase.IDLE)
        val mode = runCatching {
            TimerMode.valueOf(sp.getString(KEY_MODE, TimerMode.FOCUS.name) ?: TimerMode.FOCUS.name)
        }.getOrDefault(TimerMode.FOCUS)
        return ActiveSessionState(
            phase = phase,
            mode = mode,
            tag = sp.getString(KEY_TAG, "Deep Study") ?: "Deep Study",
            strictMode = sp.getBoolean(KEY_STRICT, false),
            durationMs = sp.getLong(KEY_DURATION_MS, 25 * 60_000L),
            breakDurationMs = sp.getLong(KEY_BREAK_MS, 5 * 60_000L),
            startElapsedMs = sp.getLong(KEY_START_ELAPSED, 0L),
            endElapsedMs = sp.getLong(KEY_END_ELAPSED, 0L),
            pausedRemainingMs = sp.getLong(KEY_PAUSED_REMAINING, 0L),
            pausedElapsedSoFarMs = sp.getLong(KEY_PAUSED_ELAPSED, 0L),
            pomodoroRound = sp.getInt(KEY_POMO_ROUND, 1),
            pomodoroTotalRounds = sp.getInt(KEY_POMO_TOTAL, 4),
            wallStartMs = sp.getLong(KEY_WALL_START, 0L)
        )
    }

    fun saveSession(state: ActiveSessionState) {
        sp.edit()
            .putString(KEY_PHASE, state.phase.name)
            .putString(KEY_MODE, state.mode.name)
            .putString(KEY_TAG, state.tag)
            .putBoolean(KEY_STRICT, state.strictMode)
            .putLong(KEY_DURATION_MS, state.durationMs)
            .putLong(KEY_BREAK_MS, state.breakDurationMs)
            .putLong(KEY_START_ELAPSED, state.startElapsedMs)
            .putLong(KEY_END_ELAPSED, state.endElapsedMs)
            .putLong(KEY_PAUSED_REMAINING, state.pausedRemainingMs)
            .putLong(KEY_PAUSED_ELAPSED, state.pausedElapsedSoFarMs)
            .putInt(KEY_POMO_ROUND, state.pomodoroRound)
            .putInt(KEY_POMO_TOTAL, state.pomodoroTotalRounds)
            .putLong(KEY_WALL_START, state.wallStartMs)
            .apply()
        _sessionFlow.value = state
    }

    fun resetSession() {
        val prev = loadSession()
        saveSession(
            ActiveSessionState(
                phase = SessionPhase.IDLE,
                mode = prev.mode,
                tag = prev.tag,
                strictMode = prev.strictMode,
                durationMs = prev.durationMs,
                breakDurationMs = prev.breakDurationMs,
                pomodoroTotalRounds = prev.pomodoroTotalRounds
            )
        )
    }

    /**
     * Prevents permanent lockout after a device reboot when elapsedRealtime resets to 0.
     */
    fun reconcileAfterReboot() {
        val s = loadSession()
        if (s.phase == SessionPhase.FOCUSING || s.phase == SessionPhase.BREAK) {
            val now = SystemClock.elapsedRealtime()
            if (now < s.startElapsedMs) {
                resetSession()
            } else if (s.mode != TimerMode.STOPWATCH && s.endElapsedMs in 1..now) {
                saveSession(s.copy(phase = SessionPhase.COMPLETED))
            }
        }
    }

    fun isFocusBlockingActive(): Boolean {
        val s = loadSession()
        if (s.phase != SessionPhase.FOCUSING) return false
        if (s.mode == TimerMode.STOPWATCH) return true
        return SystemClock.elapsedRealtime() < s.endElapsedMs
    }

    fun getBlockedApps(): Set<String> =
        sp.getStringSet(KEY_BLOCKED_APPS, emptySet())?.toSet() ?: emptySet()

    fun setBlockedApps(pkgs: Set<String>) {
        sp.edit().putStringSet(KEY_BLOCKED_APPS, pkgs).apply()
        _blockedAppsFlow.value = pkgs
    }

    fun toggleBlockedApp(pkg: String) {
        val next = getBlockedApps().toMutableSet()
        if (!next.add(pkg)) next.remove(pkg)
        setBlockedApps(next)
    }

    fun getTags(): List<String> {
        val raw = sp.getString(KEY_TAGS, DEFAULT_TAGS) ?: DEFAULT_TAGS
        return raw.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun addTag(tag: String) {
        val clean = tag.trim().replace("|", "")
        if (clean.isEmpty()) return
        val list = getTags().toMutableList()
        if (list.none { it.equals(clean, ignoreCase = true) }) {
            list.add(clean)
            sp.edit().putString(KEY_TAGS, list.joinToString("|")).apply()
        }
    }

    var blockYtShorts: Boolean
        get() = sp.getBoolean(KEY_BLOCK_YT_SHORTS, true)
        set(v) = sp.edit().putBoolean(KEY_BLOCK_YT_SHORTS, v).apply()

    var blockIgReels: Boolean
        get() = sp.getBoolean(KEY_BLOCK_IG_REELS, true)
        set(v) = sp.edit().putBoolean(KEY_BLOCK_IG_REELS, v).apply()

    var blockFbReels: Boolean
        get() = sp.getBoolean(KEY_BLOCK_FB_REELS, true)
        set(v) = sp.edit().putBoolean(KEY_BLOCK_FB_REELS, v).apply()

    var blockSnapSpotlight: Boolean
        get() = sp.getBoolean(KEY_BLOCK_SNAP_SPOTLIGHT, true)
        set(v) = sp.edit().putBoolean(KEY_BLOCK_SNAP_SPOTLIGHT, v).apply()

    var blockWebsites: Boolean
        get() = sp.getBoolean(KEY_BLOCK_WEBSITES, false)
        set(v) = sp.edit().putBoolean(KEY_BLOCK_WEBSITES, v).apply()

    var bankingSafeMode: Boolean
        get() = sp.getBoolean(KEY_BANKING_SAFE, true)
        set(v) = sp.edit().putBoolean(KEY_BANKING_SAFE, v).apply()

    var defaultFocusMinutes: Int
        get() = sp.getInt(KEY_DEFAULT_FOCUS_MIN, 45)
        set(v) = sp.edit().putInt(KEY_DEFAULT_FOCUS_MIN, v.coerceIn(5, 240)).apply()

    var defaultBreakMinutes: Int
        get() = sp.getInt(KEY_DEFAULT_BREAK_MIN, 5)
        set(v) = sp.edit().putInt(KEY_DEFAULT_BREAK_MIN, v.coerceIn(1, 60)).apply()

    var showLaunchAnimation: Boolean
        get() = sp.getBoolean(KEY_SHOW_LAUNCH_ANIM, true)
        set(v) = sp.edit().putBoolean(KEY_SHOW_LAUNCH_ANIM, v).apply()

    var userName: String
        get() = sp.getString(KEY_USER_NAME, "") ?: ""
        set(v) = sp.edit().putString(KEY_USER_NAME, v.trim()).apply()

    fun isDarkTheme(): Boolean = sp.getBoolean(KEY_DARK_THEME, true)
    fun setDarkTheme(dark: Boolean) {
        sp.edit().putBoolean(KEY_DARK_THEME, dark).apply()
        _darkThemeFlow.value = dark
    }

    fun getBlockedDomains(): Set<String> =
        sp.getStringSet(KEY_BLOCKED_DOMAINS, DEFAULT_BLOCKED_DOMAINS)?.toSet()
            ?: DEFAULT_BLOCKED_DOMAINS

    fun setBlockedDomains(domains: Set<String>) {
        sp.edit().putStringSet(
            KEY_BLOCKED_DOMAINS,
            domains.map { it.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/') }
                .filter { it.isNotBlank() }.toSet()
        ).apply()
    }

    fun getDailyLimits(): Map<String, Int> {
        val raw = sp.getString(KEY_DAILY_LIMITS, "") ?: ""
        if (raw.isBlank()) return emptyMap()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split("=")
            if (parts.size == 2) parts[0] to (parts[1].toIntOrNull() ?: 0) else null
        }.filter { it.second > 0 }.toMap()
    }

    fun setDailyLimit(pkg: String, minutes: Int) {
        val map = getDailyLimits().toMutableMap()
        if (minutes <= 0) map.remove(pkg) else map[pkg] = minutes
        sp.edit().putString(
            KEY_DAILY_LIMITS,
            map.entries.joinToString(";") { "${it.key}=${it.value}" }
        ).apply()
    }

    fun clearAllPreferences() {
        sp.edit().clear().apply()
        _sessionFlow.value = ActiveSessionState()
        _blockedAppsFlow.value = emptySet()
        _darkThemeFlow.value = true
    }

    companion object {
        private const val KEY_PHASE = "session_phase"
        private const val KEY_MODE = "session_mode"
        private const val KEY_TAG = "session_tag"
        private const val KEY_STRICT = "session_strict"
        private const val KEY_DURATION_MS = "session_duration_ms"
        private const val KEY_BREAK_MS = "session_break_ms"
        private const val KEY_START_ELAPSED = "session_start_elapsed"
        private const val KEY_END_ELAPSED = "session_end_elapsed"
        private const val KEY_PAUSED_REMAINING = "session_paused_remaining"
        private const val KEY_PAUSED_ELAPSED = "session_paused_elapsed"
        private const val KEY_POMO_ROUND = "session_pomo_round"
        private const val KEY_POMO_TOTAL = "session_pomo_total"
        private const val KEY_WALL_START = "session_wall_start"
        private const val KEY_BLOCKED_APPS = "blocked_apps"
        private const val KEY_TAGS = "study_tags"
        private const val KEY_BLOCK_YT_SHORTS = "block_yt_shorts"
        private const val KEY_BLOCK_IG_REELS = "block_ig_reels"
        private const val KEY_BLOCK_FB_REELS = "block_fb_reels"
        private const val KEY_BLOCK_SNAP_SPOTLIGHT = "block_snap_spotlight"
        private const val KEY_BLOCK_WEBSITES = "block_websites"
        private const val KEY_BANKING_SAFE = "banking_safe_mode"
        private const val KEY_DEFAULT_FOCUS_MIN = "default_focus_min"
        private const val KEY_DEFAULT_BREAK_MIN = "default_break_min"
        private const val KEY_SHOW_LAUNCH_ANIM = "show_launch_anim"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_BLOCKED_DOMAINS = "blocked_domains"
        private const val KEY_DAILY_LIMITS = "daily_limits"

        private const val DEFAULT_TAGS = "Deep Study|Physics|Maths|Chemistry|Biology|Coding|Revision|Reading"

        val DEFAULT_BLOCKED_DOMAINS = setOf(
            "instagram.com",
            "facebook.com",
            "x.com",
            "twitter.com",
            "reddit.com",
            "snapchat.com",
            "netflix.com",
            "primevideo.com",
            "hotstar.com"
        )

        /**
         * UPI, payments, and banking apps that Freedom ALWAYS yields to automatically.
         * AccessibilityService returns immediately without reading content or drawing overlays.
         */
        val BANKING_UPI_SAFE_PACKAGES = setOf(
            "net.one97.paytm",
            "com.google.android.apps.nbu.paisa.user",
            "com.phonepe.app",
            "in.org.npci.upiapp",
            "com.dreamplug.androidapp",
            "com.mobikwik_new",
            "com.freecharge.android",
            "com.naviapp",
            "com.bharatpe.app",
            "com.sbi.lotusintouch",
            "com.sbi.SBIFreedomPlus",
            "com.snapwork.hdfc",
            "com.csam.icici.bank.imobile",
            "com.axis.mobile",
            "com.msf.kbank.mobile",
            "com.kotak.bank.mobile",
            "com.Version1",
            "com.baroda.mpassbook",
            "com.idfcfirstbank.optimus",
            "com.upi.axispay",
            "com.samsung.android.spay",
            "in.amazon.mShop.android.shopping",
            "com.icicibank.pockets",
            "com.indusind.indie",
            "com.federal.fedmobile",
            "com.boi.ua.android",
            "com.canarabank.mobility",
            "com.unionbank.ecommerce.mobile.android",
            "com.hdfcbank.payzapp"
        )

        val SYSTEM_PROTECTED_PACKAGES = setOf(
            "com.freedom.focus",
            "com.android.systemui",
            "com.android.phone",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.incallui",
            "com.android.emergency",
            "com.google.android.apps.safetyhub",
            "com.android.settings"
        )

        val BROWSER_PACKAGES = setOf(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.brave.browser",
            "com.microsoft.emmx",
            "com.opera.browser",
            "com.sec.android.app.sbrowser",
            "com.duckduckgo.mobile.android"
        )
    }
}

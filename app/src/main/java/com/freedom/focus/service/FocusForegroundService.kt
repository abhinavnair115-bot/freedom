package com.freedom.focus.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.SystemClock
import com.freedom.focus.FreedomApp
import com.freedom.focus.data.ActiveSessionState
import com.freedom.focus.data.SessionPhase
import com.freedom.focus.data.StudySessionRecord
import com.freedom.focus.data.TimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Reliable foreground service driving active focus/break/stopwatch sessions
 * using monotonic SystemClock.elapsedRealtime() so changing wall-clock time
 * cannot skip or corrupt a session. Auto-unblocks and alerts cleanly on completion.
 */
class FocusForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val app = FreedomApp.instance
                val s = app.prefs.loadSession()
                startForeground(
                    NotificationHelper.ID_TIMER,
                    NotificationHelper.buildTimerNotification(
                        this,
                        titleFor(s),
                        "Protecting your focus"
                    )
                )
                startLoop()
            }
            ACTION_PAUSE -> {
                pauseSession()
                stopLoopAndForeground()
            }
            ACTION_RESUME -> {
                resumeSession()
                val s = FreedomApp.instance.prefs.loadSession()
                startForeground(
                    NotificationHelper.ID_TIMER,
                    NotificationHelper.buildTimerNotification(this, titleFor(s), "Resumed")
                )
                startLoop()
            }
            ACTION_SKIP_BREAK -> {
                startNextPomodoroFocus()
                startLoop()
            }
            ACTION_STOP -> {
                stopAndRecord(completed = false)
                stopLoopAndForeground()
            }
        }
        return START_NOT_STICKY
    }

    private fun startLoop() {
        tickJob?.cancel()
        tickJob = scope.launch {
            val prefs = FreedomApp.instance.prefs
            while (isActive) {
                val s = prefs.loadSession()
                val now = SystemClock.elapsedRealtime()

                if (s.phase == SessionPhase.IDLE || s.phase == SessionPhase.PAUSED || s.phase == SessionPhase.COMPLETED) {
                    stopLoopAndForeground()
                    break
                }

                if (s.mode == TimerMode.STOPWATCH && s.phase == SessionPhase.FOCUSING) {
                    val elapsed = (now - s.startElapsedMs).coerceAtLeast(0L)
                    updateNotification("Focusing · ${s.tag}", "Elapsed ${formatMs(elapsed)}")
                } else {
                    val remaining = (s.endElapsedMs - now).coerceAtLeast(0L)
                    if (remaining <= 0L) {
                        handlePhaseFinished(s)
                    } else {
                        val prefix = if (s.phase == SessionPhase.BREAK) "Break" else "Focusing · ${s.tag}"
                        val suffix = if (s.strictMode && s.phase == SessionPhase.FOCUSING) " (Strict)" else ""
                        updateNotification(prefix + suffix, "${formatMs(remaining)} remaining")
                    }
                }
                delay(1000L)
            }
        }
    }

    private fun handlePhaseFinished(s: ActiveSessionState) {
        val app = FreedomApp.instance
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()

        if (s.phase == SessionPhase.FOCUSING) {
            app.db.insertSession(
                StudySessionRecord(
                    tag = s.tag,
                    mode = s.mode.name,
                    durationSeconds = (s.durationMs / 1000L).coerceAtLeast(1L),
                    startedAtMs = s.wallStartMs.takeIf { it > 0L } ?: (nowWall - s.durationMs),
                    endedAtMs = nowWall,
                    completed = true
                )
            )
            if (s.mode == TimerMode.POMODORO && s.pomodoroRound < s.pomodoroTotalRounds) {
                // Transition cleanly into break — never traps or loops endlessly.
                val breakState = s.copy(
                    phase = SessionPhase.BREAK,
                    startElapsedMs = nowElapsed,
                    endElapsedMs = nowElapsed + s.breakDurationMs
                )
                app.prefs.saveSession(breakState)
                NotificationHelper.postAlert(
                    this,
                    "Round ${s.pomodoroRound} complete!",
                    "Take a ${s.breakDurationMs / 60_000L} min break. Apps are unblocked."
                )
            } else {
                app.prefs.saveSession(s.copy(phase = SessionPhase.COMPLETED))
                NotificationHelper.postAlert(
                    this,
                    "Focus session complete!",
                    "Great work on ${s.tag}. All apps are now unblocked."
                )
                stopLoopAndForeground()
            }
        } else if (s.phase == SessionPhase.BREAK) {
            // Re-lock and start next Pomodoro round automatically!
            val nextRound = s.pomodoroRound + 1
            if (nextRound <= s.pomodoroTotalRounds) {
                val next = s.copy(
                    phase = SessionPhase.FOCUSING,
                    pomodoroRound = nextRound,
                    startElapsedMs = nowElapsed,
                    endElapsedMs = nowElapsed + s.durationMs,
                    wallStartMs = nowWall
                )
                app.prefs.saveSession(next)
                NotificationHelper.postAlert(
                    this,
                    "Break over — Round $nextRound of ${s.pomodoroTotalRounds}",
                    "Focus guard is back on for ${s.tag}."
                )
            } else {
                app.prefs.saveSession(s.copy(phase = SessionPhase.COMPLETED))
                NotificationHelper.postAlert(
                    this,
                    "All Pomodoro rounds done!",
                    "You finished ${s.pomodoroTotalRounds} rounds of ${s.tag}."
                )
                stopLoopAndForeground()
            }
        }
    }

    private fun startNextPomodoroFocus() {
        val prefs = FreedomApp.instance.prefs
        val s = prefs.loadSession()
        val now = SystemClock.elapsedRealtime()
        val nextRound = (s.pomodoroRound + 1).coerceAtMost(s.pomodoroTotalRounds)
        prefs.saveSession(
            s.copy(
                phase = SessionPhase.FOCUSING,
                pomodoroRound = nextRound,
                startElapsedMs = now,
                endElapsedMs = now + s.durationMs,
                wallStartMs = System.currentTimeMillis()
            )
        )
    }

    private fun pauseSession() {
        val prefs = FreedomApp.instance.prefs
        val s = prefs.loadSession()
        if (s.strictMode && s.phase == SessionPhase.FOCUSING) return
        val now = SystemClock.elapsedRealtime()
        if (s.mode == TimerMode.STOPWATCH) {
            prefs.saveSession(
                s.copy(
                    phase = SessionPhase.PAUSED,
                    pausedElapsedSoFarMs = (now - s.startElapsedMs).coerceAtLeast(0L)
                )
            )
        } else {
            prefs.saveSession(
                s.copy(
                    phase = SessionPhase.PAUSED,
                    pausedRemainingMs = (s.endElapsedMs - now).coerceAtLeast(0L)
                )
            )
        }
    }

    private fun resumeSession() {
        val prefs = FreedomApp.instance.prefs
        val s = prefs.loadSession()
        if (s.phase != SessionPhase.PAUSED) return
        val now = SystemClock.elapsedRealtime()
        if (s.mode == TimerMode.STOPWATCH) {
            prefs.saveSession(
                s.copy(
                    phase = SessionPhase.FOCUSING,
                    startElapsedMs = now - s.pausedElapsedSoFarMs
                )
            )
        } else {
            val rem = s.pausedRemainingMs.coerceAtLeast(1000L)
            prefs.saveSession(
                s.copy(
                    phase = SessionPhase.FOCUSING,
                    startElapsedMs = now,
                    endElapsedMs = now + rem
                )
            )
        }
    }

    private fun stopAndRecord(completed: Boolean) {
        val app = FreedomApp.instance
        val s = app.prefs.loadSession()
        if (s.phase == SessionPhase.FOCUSING || s.phase == SessionPhase.PAUSED) {
            val now = SystemClock.elapsedRealtime()
            val elapsedMs = when {
                s.phase == SessionPhase.PAUSED && s.mode == TimerMode.STOPWATCH -> s.pausedElapsedSoFarMs
                s.phase == SessionPhase.PAUSED -> (s.durationMs - s.pausedRemainingMs).coerceAtLeast(0L)
                s.mode == TimerMode.STOPWATCH -> (now - s.startElapsedMs).coerceAtLeast(0L)
                else -> (s.durationMs - (s.endElapsedMs - now)).coerceAtLeast(0L)
            }
            if (elapsedMs >= 60_000L) {
                app.db.insertSession(
                    StudySessionRecord(
                        tag = s.tag,
                        mode = s.mode.name,
                        durationSeconds = elapsedMs / 1000L,
                        startedAtMs = s.wallStartMs.takeIf { it > 0L } ?: (System.currentTimeMillis() - elapsedMs),
                        endedAtMs = System.currentTimeMillis(),
                        completed = completed
                    )
                )
            }
        }
        app.prefs.resetSession()
    }

    private fun updateNotification(title: String, body: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        runCatching {
            nm.notify(
                NotificationHelper.ID_TIMER,
                NotificationHelper.buildTimerNotification(this, title, body)
            )
        }
    }

    private fun stopLoopAndForeground() {
        tickJob?.cancel()
        NotificationHelper.cancelOngoing(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun titleFor(s: ActiveSessionState): String =
        if (s.phase == SessionPhase.BREAK) "Break · ${s.tag}" else "Focusing · ${s.tag}"

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.freedom.focus.ACTION_START"
        const val ACTION_PAUSE = "com.freedom.focus.ACTION_PAUSE"
        const val ACTION_RESUME = "com.freedom.focus.ACTION_RESUME"
        const val ACTION_SKIP_BREAK = "com.freedom.focus.ACTION_SKIP_BREAK"
        const val ACTION_STOP = "com.freedom.focus.ACTION_STOP"

        fun formatMs(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val h = totalSec / 3600L
            val m = (totalSec % 3600L) / 60L
            val s = totalSec % 60L
            return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
        }

        fun startSession(
            context: Context,
            mode: TimerMode,
            durationMinutes: Int,
            breakMinutes: Int,
            tag: String,
            strictMode: Boolean,
            pomodoroRounds: Int = 4
        ) {
            val now = SystemClock.elapsedRealtime()
            val durMs = durationMinutes.coerceAtLeast(1) * 60_000L
            val breakMs = breakMinutes.coerceAtLeast(1) * 60_000L
            FreedomApp.instance.prefs.saveSession(
                ActiveSessionState(
                    phase = SessionPhase.FOCUSING,
                    mode = mode,
                    tag = tag,
                    strictMode = strictMode,
                    durationMs = durMs,
                    breakDurationMs = breakMs,
                    startElapsedMs = now,
                    endElapsedMs = if (mode == TimerMode.STOPWATCH) 0L else now + durMs,
                    pomodoroRound = 1,
                    pomodoroTotalRounds = pomodoroRounds,
                    wallStartMs = System.currentTimeMillis()
                )
            )
            val i = Intent(context, FocusForegroundService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                androidx.core.content.ContextCompat.startForegroundService(context, i)
            }
        }

        fun sendAction(context: Context, action: String) {
            val i = Intent(context, FocusForegroundService::class.java).apply {
                this.action = action
            }
            runCatching {
                context.startService(i)
            }
        }
    }
}

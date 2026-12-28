package com.freedom.focus.data

enum class TimerMode(val label: String) {
    FOCUS("Focus"),
    POMODORO("Pomodoro"),
    STOPWATCH("Stopwatch")
}

enum class SessionPhase {
    IDLE,
    FOCUSING,
    BREAK,
    PAUSED,
    COMPLETED
}

data class ActiveSessionState(
    val phase: SessionPhase = SessionPhase.IDLE,
    val mode: TimerMode = TimerMode.FOCUS,
    val tag: String = "Deep Study",
    val strictMode: Boolean = false,
    val durationMs: Long = 25 * 60_000L,
    val breakDurationMs: Long = 5 * 60_000L,
    val startElapsedMs: Long = 0L,
    val endElapsedMs: Long = 0L,
    val pausedRemainingMs: Long = 0L,
    val pausedElapsedSoFarMs: Long = 0L,
    val pomodoroRound: Int = 1,
    val pomodoroTotalRounds: Int = 4,
    val wallStartMs: Long = 0L
)

data class StudySessionRecord(
    val id: Long = 0,
    val tag: String,
    val mode: String,
    val durationSeconds: Long,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val completed: Boolean
)

data class StudyChannel(
    val id: Long = 0,
    val name: String,
    val url: String,
    val subject: String
)

data class FocusSchedule(
    val id: Long = 0,
    val name: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysMask: Int, // bit 0 = Mon .. bit 6 = Sun
    val enabled: Boolean = true,
    val strictMode: Boolean = false
)

data class AppInfoEntry(
    val packageName: String,
    val label: String,
    val isBlocked: Boolean,
    val dailyLimitMinutes: Int
)

data class AppUsageStat(
    val packageName: String,
    val label: String,
    val foregroundMinutes: Int
)

data class DayStudyTotal(
    val dayLabel: String,
    val dateKey: String,
    val minutes: Int
)

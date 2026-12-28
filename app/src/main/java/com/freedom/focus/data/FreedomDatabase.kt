package com.freedom.focus.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class FreedomDatabase(context: Context) :
    SQLiteOpenHelper(context, "freedom.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                tag TEXT NOT NULL,
                mode TEXT NOT NULL,
                duration_seconds INTEGER NOT NULL,
                started_at_ms INTEGER NOT NULL,
                ended_at_ms INTEGER NOT NULL,
                completed INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE channels (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                url TEXT NOT NULL,
                subject TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE schedules (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                start_minute INTEGER NOT NULL,
                end_minute INTEGER NOT NULL,
                days_mask INTEGER NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                strict_mode INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        // Helpful default study channels (user can add/delete freely)
        val defaults = listOf(
            Triple("MIT OpenCourseWare", "https://m.youtube.com/@mitocw/videos", "Science & CS"),
            Triple("Khan Academy", "https://m.youtube.com/@khanacademy/videos", "Maths & Basics"),
            Triple("3Blue1Brown", "https://m.youtube.com/@3blue1brown/videos", "Mathematics"),
            Triple("Physics Wallah", "https://m.youtube.com/@PhysicsWallah/videos", "JEE / NEET"),
            Triple("freeCodeCamp", "https://m.youtube.com/@freecodecamp/videos", "Coding")
        )
        for ((name, url, subj) in defaults) {
            val cv = ContentValues().apply {
                put("name", name)
                put("url", url)
                put("subject", subj)
            }
            db.insert("channels", null, cv)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun insertSession(record: StudySessionRecord): Long {
        val cv = ContentValues().apply {
            put("tag", record.tag)
            put("mode", record.mode)
            put("duration_seconds", record.durationSeconds)
            put("started_at_ms", record.startedAtMs)
            put("ended_at_ms", record.endedAtMs)
            put("completed", if (record.completed) 1 else 0)
        }
        return writableDatabase.insert("sessions", null, cv)
    }

    fun getAllSessions(): List<StudySessionRecord> {
        val list = mutableListOf<StudySessionRecord>()
        readableDatabase.rawQuery(
            "SELECT id, tag, mode, duration_seconds, started_at_ms, ended_at_ms, completed FROM sessions ORDER BY started_at_ms DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    StudySessionRecord(
                        id = c.getLong(0),
                        tag = c.getString(1),
                        mode = c.getString(2),
                        durationSeconds = c.getLong(3),
                        startedAtMs = c.getLong(4),
                        endedAtMs = c.getLong(5),
                        completed = c.getInt(6) == 1
                    )
                )
            }
        }
        return list
    }

    fun getTodayMinutes(): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = cal.timeInMillis
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(duration_seconds), 0) FROM sessions WHERE ended_at_ms >= ?",
            arrayOf(startMs.toString())
        ).use { c ->
            return if (c.moveToFirst()) (c.getLong(0) / 60L).toInt() else 0
        }
    }

    fun getTotalMinutes(): Int {
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(duration_seconds), 0) FROM sessions",
            null
        ).use { c ->
            return if (c.moveToFirst()) (c.getLong(0) / 60L).toInt() else 0
        }
    }

    fun getLast7Days(): List<DayStudyTotal> {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val lblFmt = SimpleDateFormat("EEE", Locale.US)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        val startMs = cal.timeInMillis
        val totals = mutableMapOf<String, Long>()
        readableDatabase.rawQuery(
            "SELECT ended_at_ms, duration_seconds FROM sessions WHERE ended_at_ms >= ?",
            arrayOf(startMs.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val key = keyFmt.format(Date(c.getLong(0)))
                totals[key] = (totals[key] ?: 0L) + c.getLong(1)
            }
        }
        val result = mutableListOf<DayStudyTotal>()
        repeat(7) {
            val d = cal.time
            val key = keyFmt.format(d)
            result.add(
                DayStudyTotal(
                    dayLabel = lblFmt.format(d).take(2),
                    dateKey = key,
                    minutes = ((totals[key] ?: 0L) / 60L).toInt()
                )
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return result
    }

    fun getSubjectBreakdown(): List<Pair<String, Int>> {
        val list = mutableListOf<Pair<String, Int>>()
        readableDatabase.rawQuery(
            "SELECT tag, SUM(duration_seconds) AS secs FROM sessions GROUP BY tag ORDER BY secs DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(c.getString(0) to (c.getLong(1) / 60L).toInt())
            }
        }
        return list
    }

    fun getCurrentStreakDays(): Int {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val activeDays = mutableSetOf<String>()
        readableDatabase.rawQuery(
            "SELECT ended_at_ms FROM sessions WHERE duration_seconds >= 60",
            null
        ).use { c ->
            while (c.moveToNext()) {
                activeDays.add(keyFmt.format(Date(c.getLong(0))))
            }
        }
        if (activeDays.isEmpty()) return 0
        val cal = Calendar.getInstance()
        var streak = 0
        if (!activeDays.contains(keyFmt.format(cal.time))) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        while (activeDays.contains(keyFmt.format(cal.time))) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    fun getChannels(): List<StudyChannel> {
        val list = mutableListOf<StudyChannel>()
        readableDatabase.rawQuery(
            "SELECT id, name, url, subject FROM channels ORDER BY name ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(StudyChannel(c.getLong(0), c.getString(1), c.getString(2), c.getString(3)))
            }
        }
        return list
    }

    fun addChannel(name: String, url: String, subject: String): Long {
        val normalized = normalizeYoutubeUrl(url)
        val cv = ContentValues().apply {
            put("name", name.trim())
            put("url", normalized)
            put("subject", subject.trim().ifEmpty { "General" })
        }
        return writableDatabase.insert("channels", null, cv)
    }

    fun deleteChannel(id: Long) {
        writableDatabase.delete("channels", "id = ?", arrayOf(id.toString()))
    }

    fun getSchedules(): List<FocusSchedule> {
        val list = mutableListOf<FocusSchedule>()
        readableDatabase.rawQuery(
            "SELECT id, name, start_minute, end_minute, days_mask, enabled, strict_mode FROM schedules ORDER BY start_minute ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    FocusSchedule(
                        id = c.getLong(0),
                        name = c.getString(1),
                        startMinuteOfDay = c.getInt(2),
                        endMinuteOfDay = c.getInt(3),
                        daysMask = c.getInt(4),
                        enabled = c.getInt(5) == 1,
                        strictMode = c.getInt(6) == 1
                    )
                )
            }
        }
        return list
    }

    fun addSchedule(s: FocusSchedule): Long {
        val cv = ContentValues().apply {
            put("name", s.name.trim())
            put("start_minute", s.startMinuteOfDay)
            put("end_minute", s.endMinuteOfDay)
            put("days_mask", s.daysMask)
            put("enabled", if (s.enabled) 1 else 0)
            put("strict_mode", if (s.strictMode) 1 else 0)
        }
        return writableDatabase.insert("schedules", null, cv)
    }

    fun toggleSchedule(id: Long, enabled: Boolean) {
        val cv = ContentValues().apply { put("enabled", if (enabled) 1 else 0) }
        writableDatabase.update("schedules", cv, "id = ?", arrayOf(id.toString()))
    }

    fun deleteSchedule(id: Long) {
        writableDatabase.delete("schedules", "id = ?", arrayOf(id.toString()))
    }

    fun isScheduleActiveNow(): FocusSchedule? {
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        // Map Calendar.DAY_OF_WEEK (Sun=1..Sat=7) to Mon=0..Sun=6
        val dayBit = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
        return getSchedules().firstOrNull { s ->
            if (!s.enabled) return@firstOrNull false
            if ((s.daysMask and (1 shl dayBit)) == 0) return@firstOrNull false
            if (s.startMinuteOfDay <= s.endMinuteOfDay) {
                nowMin in s.startMinuteOfDay until s.endMinuteOfDay
            } else {
                nowMin >= s.startMinuteOfDay || nowMin < s.endMinuteOfDay
            }
        }
    }

    fun clearAllData() {
        writableDatabase.apply {
            delete("sessions", null, null)
            delete("schedules", null, null)
        }
    }

    companion object {
        fun normalizeYoutubeUrl(raw: String): String {
            val s = raw.trim()
            if (s.isEmpty()) return "https://m.youtube.com"
            if (s.startsWith("@")) {
                val handle = s.filter { it.isLetterOrDigit() || it == '@' || it == '_' || it == '.' || it == '-' }
                return "https://m.youtube.com/$handle/videos"
            }
            val candidate = if (s.startsWith("http://", ignoreCase = true)) {
                "https://" + s.substring(7)
            } else {
                s
            }
            if (candidate.startsWith("https://", ignoreCase = true)) {
                val uri = runCatching { java.net.URI(candidate) }.getOrNull()
                val host = uri?.host?.lowercase()?.removePrefix("www.") ?: ""
                if (host in ALLOWED_YOUTUBE_HOSTS) {
                    val path = uri?.rawPath ?: ""
                    val query = uri?.rawQuery?.let { "?$it" } ?: ""
                    return "https://m.youtube.com$path$query"
                }
            }
            return "https://m.youtube.com/results?search_query=${java.net.URLEncoder.encode(s, "UTF-8")}"
        }

        val ALLOWED_YOUTUBE_HOSTS = setOf(
            "youtube.com",
            "m.youtube.com",
            "youtu.be"
        )
    }
}

package com.freedom.focus.data

import org.json.JSONArray
import org.json.JSONObject

object BackupManager {
    fun exportJson(db: FreedomDatabase, prefs: FreedomPrefs): String {
        val root = JSONObject()
        root.put("app", "Freedom")
        root.put("version", 1)
        root.put("exportedAtMs", System.currentTimeMillis())

        val sessionsArr = JSONArray()
        for (s in db.getAllSessions()) {
            sessionsArr.put(
                JSONObject()
                    .put("tag", s.tag)
                    .put("mode", s.mode)
                    .put("durationSeconds", s.durationSeconds)
                    .put("startedAtMs", s.startedAtMs)
                    .put("endedAtMs", s.endedAtMs)
                    .put("completed", s.completed)
            )
        }
        root.put("sessions", sessionsArr)

        val channelsArr = JSONArray()
        for (c in db.getChannels()) {
            channelsArr.put(
                JSONObject()
                    .put("name", c.name)
                    .put("url", c.url)
                    .put("subject", c.subject)
            )
        }
        root.put("channels", channelsArr)

        val schedulesArr = JSONArray()
        for (sc in db.getSchedules()) {
            schedulesArr.put(
                JSONObject()
                    .put("name", sc.name)
                    .put("startMinute", sc.startMinuteOfDay)
                    .put("endMinute", sc.endMinuteOfDay)
                    .put("daysMask", sc.daysMask)
                    .put("enabled", sc.enabled)
                    .put("strictMode", sc.strictMode)
            )
        }
        root.put("schedules", schedulesArr)

        val settings = JSONObject()
            .put("blockedApps", JSONArray(prefs.getBlockedApps().toList()))
            .put("blockedDomains", JSONArray(prefs.getBlockedDomains().toList()))
            .put("tags", JSONArray(prefs.getTags()))
            .put("dailyLimits", JSONObject(prefs.getDailyLimits().mapValues { it.value }))
            .put("blockYtShorts", prefs.blockYtShorts)
            .put("blockIgReels", prefs.blockIgReels)
            .put("blockFbReels", prefs.blockFbReels)
            .put("blockSnapSpotlight", prefs.blockSnapSpotlight)
            .put("blockWebsites", prefs.blockWebsites)
            .put("bankingSafeMode", prefs.bankingSafeMode)
            .put("defaultFocusMinutes", prefs.defaultFocusMinutes)
            .put("defaultBreakMinutes", prefs.defaultBreakMinutes)
        root.put("settings", settings)
        return root.toString(2)
    }

    fun importJson(json: String, db: FreedomDatabase, prefs: FreedomPrefs): Pair<Int, Int> {
        require(json.length <= 5 * 1024 * 1024) { "Backup exceeds 5 MB limit" }
        val root = JSONObject(json)
        var sessionsImported = 0
        var channelsImported = 0

        val existingKeys = db.getAllSessions()
            .map { "${it.startedAtMs}_${it.durationSeconds}" }
            .toSet()

        val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
        val maxSessions = minOf(sessionsArr.length(), 10_000)
        for (i in 0 until maxSessions) {
            val o = sessionsArr.optJSONObject(i) ?: continue
            val start = o.optLong("startedAtMs", 0L)
            val dur = o.optLong("durationSeconds", 0L)
            if (start <= 0L || dur !in 1L..86_400L || "${start}_$dur" in existingKeys) continue
            val ended = o.optLong("endedAtMs", start + dur * 1000L).coerceAtLeast(start)
            db.insertSession(
                StudySessionRecord(
                    tag = o.optString("tag", "Deep Study").take(40).ifBlank { "Deep Study" },
                    mode = o.optString("mode", "FOCUS").take(20),
                    durationSeconds = dur,
                    startedAtMs = start,
                    endedAtMs = ended,
                    completed = o.optBoolean("completed", true)
                )
            )
            sessionsImported++
        }

        val existingUrls = db.getChannels().map { it.url.lowercase() }.toSet()
        val channelsArr = root.optJSONArray("channels") ?: JSONArray()
        val maxChannels = minOf(channelsArr.length(), 200)
        for (i in 0 until maxChannels) {
            val o = channelsArr.optJSONObject(i) ?: continue
            val rawUrl = o.optString("url", "")
            if (rawUrl.isBlank()) continue
            val safeUrl = FreedomDatabase.normalizeYoutubeUrl(rawUrl)
            if (safeUrl.lowercase() in existingUrls) continue
            db.addChannel(
                name = o.optString("name", "Channel").take(60),
                url = safeUrl,
                subject = o.optString("subject", "General").take(40)
            )
            channelsImported++
        }

        val existingSchedules = db.getSchedules()
            .map { "${it.name.lowercase()}_${it.startMinuteOfDay}_${it.endMinuteOfDay}" }
            .toSet()
        val schedulesArr = root.optJSONArray("schedules") ?: JSONArray()
        val maxSchedules = minOf(schedulesArr.length(), 50)
        for (i in 0 until maxSchedules) {
            val o = schedulesArr.optJSONObject(i) ?: continue
            val name = o.optString("name", "Study Window").take(40).ifBlank { "Study Window" }
            val startMin = o.optInt("startMinute", 360).coerceIn(0, 1439)
            val endMin = o.optInt("endMinute", 540).coerceIn(0, 1439)
            val key = "${name.lowercase()}_${startMin}_$endMin"
            if (key in existingSchedules) continue
            db.addSchedule(
                FocusSchedule(
                    name = name,
                    startMinuteOfDay = startMin,
                    endMinuteOfDay = endMin,
                    daysMask = o.optInt("daysMask", 0b1111111).and(0b1111111),
                    enabled = o.optBoolean("enabled", true),
                    strictMode = o.optBoolean("strictMode", false)
                )
            )
        }

        root.optJSONObject("settings")?.let { s ->
            s.optJSONArray("blockedApps")?.let { arr ->
                val count = minOf(arr.length(), 500)
                val safeBlocked = (0 until count).mapNotNull { arr.optString(it).takeIf { p -> p.isNotBlank() && p !in FreedomPrefs.SYSTEM_PROTECTED_PACKAGES } }.toSet()
                prefs.setBlockedApps(safeBlocked)
            }
            s.optJSONArray("blockedDomains")?.let { arr ->
                val count = minOf(arr.length(), 500)
                prefs.setBlockedDomains((0 until count).mapNotNull { arr.optString(it).takeIf { d -> d.isNotBlank() } }.toSet())
            }
            s.optJSONArray("tags")?.let { arr ->
                val count = minOf(arr.length(), 50)
                for (i in 0 until count) prefs.addTag(arr.optString(i).take(40))
            }
            s.optJSONObject("dailyLimits")?.let { limObj ->
                val keys = limObj.keys()
                var seen = 0
                while (keys.hasNext() && seen < 500) {
                    val pkg = keys.next()
                    val mins = limObj.optInt(pkg, 0).coerceIn(0, 1440)
                    if (pkg.isNotBlank() && pkg !in FreedomPrefs.SYSTEM_PROTECTED_PACKAGES) {
                        prefs.setDailyLimit(pkg, mins)
                    }
                    seen++
                }
            }
            prefs.blockYtShorts = s.optBoolean("blockYtShorts", prefs.blockYtShorts)
            prefs.blockIgReels = s.optBoolean("blockIgReels", prefs.blockIgReels)
            prefs.blockFbReels = s.optBoolean("blockFbReels", prefs.blockFbReels)
            prefs.blockSnapSpotlight = s.optBoolean("blockSnapSpotlight", prefs.blockSnapSpotlight)
            prefs.blockWebsites = s.optBoolean("blockWebsites", prefs.blockWebsites)
            prefs.bankingSafeMode = s.optBoolean("bankingSafeMode", prefs.bankingSafeMode)
            prefs.defaultFocusMinutes = s.optInt("defaultFocusMinutes", prefs.defaultFocusMinutes)
            prefs.defaultBreakMinutes = s.optInt("defaultBreakMinutes", prefs.defaultBreakMinutes)
        }
        return sessionsImported to channelsImported
    }
}

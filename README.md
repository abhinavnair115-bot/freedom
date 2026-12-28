# Freedom — Free, Open-Source Focus & Study App (Android)

**100% Free. Zero Subscriptions. Zero Ads. Zero Trackers. MIT Licensed.**

Freedom is a clean-room, open-source Android study timer and distraction blocker built in Kotlin + Jetpack Compose. Every design decision directly addresses real pain points reported by students using commercial focus blockers.

## Download APK
Grab the latest installable APK from **[GitHub Releases](../../releases/latest)** (`Freedom-v1.0.0.apk`).

## Features
- **Interactive Launch Screen:** 60fps Canvas orbital particle physics — drag to attract glowing particles, hold the ring to charge & shatter into a celebratory burst into Home (always 1-tap **Skip** so repeat opens stay instant).
- **Focus, Pomodoro & Stopwatch Modes:** Clock-tamper-proof timer powered by `SystemClock.elapsedRealtime()` so changing phone time cannot bypass sessions.
- **Strict Mode (Free Forever):** Locks early pause/exit during a session while keeping UPI, banking, Settings, and emergency dialer accessible. Never traps you after a reboot.
- **Short-Form Feed Blocker (Free):** Blocks YouTube Shorts, Instagram Reels, Facebook Reels, and Snapchat Spotlight locally on-device.
- **Lecture-Grade YouTube Study Mode (Free):** Channel whitelist + distraction-free player with Shorts/recommendations removed, **dedicated `-10s` / `Play-Pause` / `+10s` buttons**, and `0.75x–2.0x` playback speed controls.
- **UPI & Banking Auto-Yield:** Automatically pauses Accessibility intervention for Paytm, GPay, PhonePe, BHIM, YONO SBI, HDFC, ICICI, Axis, Kotak, and other banking apps so payments never break.
- **Website Blocker & Recurring Schedules:** Optional browser domain blocking and daily study schedules.
- **Insights & Local JSON Backup/Restore:** 7-day study bar chart, streaks, subject breakdown, Usage Access screen time, and 1-tap JSON Export/Import so history survives reinstalls.

## Security & Privacy Guarantees
- **0** ad SDKs, **0** analytics/telemetry SDKs, **0** billing/paywall libraries.
- `android:allowBackup="false"` — no silent cloud backups.
- Strict HTTPS YouTube-only `WebView` host allowlist (`allowFileAccess=false`, `allowContentAccess=false`, `MIXED_CONTENT_NEVER_ALLOW`).
- Hardened JSON backup import with size, duration, schedule, and URL bounds checks.
- Accessibility data never leaves your device.

## Build from Source
Requirements: JDK 17/21, Gradle 8.8+, Android SDK 35.
```bash
gradle testDebugUnitTest
gradle assembleRelease
```
APK output: `app/build/outputs/apk/release/app-release.apk`

## License
MIT License — free to use, modify, and share.

*Disclaimer: "Freedom" is an independent open-source project name chosen by the author and is not affiliated with Freedom.to or any commercial app blocker.*

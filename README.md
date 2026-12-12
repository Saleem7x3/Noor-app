# Noor Prayer

**Noor Prayer** is a modern, minimalist Android Islamic prayer time and spiritual habit tracker crafted in Kotlin and Jetpack Compose. Designed with an **Editorial Swiss Minimal** interface, it pairs precision astronomical prayer calculations with calm typography, dual Light/OLED themes, intelligent congregation (Jama'ah) reminders, Qaza tracking, and daily Athkaar.

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![MinSDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-111111?style=flat-square)
![TargetSDK](https://img.shields.io/badge/Target%20SDK-36-111111?style=flat-square)

---

## Features

### First-Time Guided Onboarding
- **4-Step Interactive Setup**: Automatically guides new users on first launch (and re-runnable anytime from **Settings**):
  1. **Location & Live GPS**: Search worldwide cities, enter custom coordinates, or tap **Use Live GPS** (requests location permission and opens Android Location Settings automatically if device GPS is off, resolving as soon as you return).
  2. **Asr Madhab & Calculation Convention**: Choose **Standard (Shafi'i, Maliki, Hanbali — 1× shadow)** or **Hanafi (Later Asr — 2× shadow)** and pick from **12 global calculation presets** or **Manual Custom Angles** with live Fajr/Asr/Isha previews.
  3. **Time-Aware Prayer Catch-Up**: Marks prayers already passed today—or, if opened **past midnight before Fajr**, prompts for **yesterday's 5 prayers (Fajr–Isha)** using the 4-state selector (`Jama'ah`, `Solo`, `Qaza`, `Missed`).
  4. **Analytics Starting Point**: Choose to **Start Fresh from Today (Ignore Prior Days)** or **Mark Prior Days Manually**.

### Astronomical Prayer Engine
- **12 Global Calculation Presets + Manual Angles**: Supports **MWL**, **Karachi**, **ISNA**, **Umm al-Qura (Makkah)**, **Egyptian Authority**, **Dubai / Gulf**, **Qatar**, **Kuwait**, **Turkey (Diyanet)**, **Singapore (MUIS)**, **Tehran**, **Moonsighting**, and **Manual / Custom** Fajr & Isha twilight angles (or fixed minutes after Maghrib).
- **Asr Juristic School (Madhab)**: Switch anytime between **Standard (Shafi'i, Maliki, Hanbali — 1× shadow)** and **Hanafi (Later Asr — 2× shadow)**.
- **Three-Tier Schedule**: Independently configure **Prayer Start Time (PST)**, **Mosque Adhan**, and **Jama'ah (Congregation)** times using either fixed clock times or minute offsets (with keyboard and clock dial pickers).
- **Friday Jumu'ah Support**: Separate daily Dhuhr and Friday Jumu'ah timing configurations.
- **True Islamic Midnight & Late-Night Isha**: Calculates true solar Islamic midnight (midpoint between Maghrib and Fajr) and keeps unprayed Isha actionable on the hero screen until Fajr.
- **Prohibited Solar Windows (Makruh)**: Collapsible daily tracker highlighting Sunrise, Zawal (solar noon), and Sunset windows when active.

### Editorial Swiss Minimal UI, Five-Pillar Identity & Themes
- **Five-Pillar Matrix Dynamic Adaptive Icons (10 Variants + Neutral Default) & Interactive Preview Studio**: Automatically updates the home-screen launcher icon across **5 prayer windows × Light/Dark** themes (**Fajr** Sky Blue, **Dhuhr/Zuhr** Gold, **Asr** Amber, **Maghrib** Coral Red, **Isha** Indigo — staying on Isha post-midnight before Fajr, and resting on a neutral **Five-Pillar Default** icon with no colored dot between Sunrise and Dhuhr), complete with Android 13+ monochrome themed icon layers. **Settings → Appearance** includes an enlarged **Five-Pillar Preview Studio** with interactive prayer pills, a local Light/Dark preview switcher, tile animation replay, and an on-demand **Full-Screen Launch** overlay replay.
- **Theme-Aware 5-Pillar Cold-Start & In-App Loader**: Plays a smooth theme-matched Five-Pillar settle animation (`NoorLaunchOverlay`) once per cold start before crossfading into the app, and powers indeterminate 1→5 wave loaders for live GPS resolution, city search, and update checks.
- **Regional Islamic Terminology (`Auto` · `International` · `South Asian`)**: Automatically adapts terminology to **Azan**, **Jamaat**, **Zuhr**, **Jummah**, and **Azkar** for Pakistan, India, and Bangladesh timezones/cities (and **Adhan**, **Jama'ah**, **Dhuhr**, **Jumu'ah**, **Athkaar** elsewhere), with an instant override toggle in **Settings → Appearance** propagating across every screen, dialog, and notification.
- **Cycling Upcoming Hero Countdown (Screen 2)**: Once the current prayer is marked prayed (or before the next prayer window starts), the Prayers hero countdown cycles smoothly every 2.8s (or on tap) across **Next prayer in**, **Next Adhan/Azan in**, and **Next Jama'ah/Jamaat/Jumu'ah/Jummah in** with stage indicator dots.
- **Auto-Update Recommendations (App Open + Weekly Background Notification)**: Checks **GitHub Releases** on app open (throttled) and once every **7 days** in the background, presenting an editorial update recommendation dialog (**Download Update**, **Later**, **Skip Version**) and a dedicated **App Updates** notification channel, configurable in **Settings → App Updates**.
- **Dual Theme System**: Switch seamlessly between **System Auto**, **Apple White** (warm gallery off-white `#F6F6F4` & pure white inset surfaces), and true **OLED Dark** (`#000000` canvas & obsidian surfaces), persisted via DataStore.
- **Switchable Prayer Hero Style**: Choose between the framed **Wave Card** with calm multi-layered animated solar waves (default) or the borderless **Minimal Editorial** typographic hero in **Settings → Appearance**.
- **Bottom Dynamic Island Alert Squircle**: Persistent Qaza Pending (`Log 1`), locked prayer alerts, status notices, and 4-second Undo prompts live inside a floating squircle positioned above the **Prayers** and **Analytics** navigation buttons, morphing smoothly in place.
- **Zero-Ellipsis Responsive Layout & Display Scaling**: Auto-fitting single-line headers, compact top bar (with full city & coordinates on tap), 3-column horological schedule and solar strips, and a **Display & Font Scale** toggle in Settings (**Adaptive** capped scaling vs. **Fixed Scale** locking app typography to 100% regardless of system display zoom).
- **Crafted Typography & Full Arabic Rendering**: Locally bundled **DM Sans** (editorial display & UI), **IBM Plex Mono** (tabular `tnum` horological countdowns & timestamps), and **Amiri** (Arabic calligraphy configured with full line height and zero negative tracking so sweeping glyphs like `الفجر` never clip).

### Smart Alerts & Masjid Etiquette
- **Live Lock Screen Preview & Timeline**: Live digital clock with inline seconds, interactive **Hijri moonsighting offset (`-2d` to `+2d`)**, 3-column Start/Adhan/End strip, and a checkpoint progress track for Adhan and Jama'ah.
- **Doze-Exempt Multi-Stage Notification Engine**:
  - Uses Android `AlarmManager.setAlarmClock` for primary prayer milestones so alerts fire reliably on time even under aggressive OEM Doze / battery optimization (e.g. Samsung One UI).
  - Configurable **Pre-Adhan** (`Off`, `5m`, `10m`, `15m`) and **Pre-Jama'ah** (`5m`–`30m`) alerts.
  - Periodic **Unticked Prayer Follow-Up** reminders starting +10m after Jama'ah until marked prayed, with working **5m Snooze** (preserving exact window progress) and **Dismiss** suppression for the dismissed window.
  - **Urgent End-of-Window Warnings** (`Last 15m`–`45m`) before the prayer window closes, plus automatic re-sync whenever permissions are granted on app resume.
  - Per-tier audio customization (**Alarm**, **Chime**, **Silent**, or **Custom** device ringtone/audio file) with live in-app preview, crisp monochrome status-bar icon, and a **Send Test Notification** button in **Lock & Alert** and **Settings** to verify delivery at any hour.
  - Direct notification shade actions that auto-detect Jama'ah vs. Individual within your configured window.
- **Masjid Auto-Silence**: Automatically silences sound and vibration for 15 minutes starting at Jama'ah time.

### Analytics, Qaza Backlog & Daily Athkaar
- **Editorial KPI Strip**: Honest, zero-inflated metrics showing Today's goal completion, active streak, Jama'ah rate, and on-time consistency.
- **7-Week Consistency Grid with Muted Prior Days**: Tap any day square to inspect or edit historical prayers (`Jama'ah`, `Individual`, `Qaza Done`, or `Missed`). When **Ignore Prior Days** is enabled, days before your tracking start date render in a distinct muted tone (`–`), are excluded from Qaza and KPI stats, and remain tappable to log manually anytime.
- **Qaza Make-Up Backlog**: Tracks auto-detected missed prayers and manual make-up completions, surfaced in both Analytics and the persistent bottom alert squircle.
- **Daily Athkaar**: Unified Morning, Evening, and Bedtime Athkaar trackers with tactile step counters and completion haptics.

### Worldwide Location & GPS
- Searchable built-in world cities database, live place search, custom latitude/longitude entry, and one-tap Fused Location GPS resolution with automatic Android Location Settings redirection when GPS is disabled.

---

## Architecture & Tech Stack

```text
MainActivity (Edge-to-Edge + Dynamic Light/Dark System Bars + 11 Launcher Aliases)
 ├── NoorLaunchOverlay                    (Theme-Aware 5-Pillar Cold-Start Animation)
 ├── OnboardingScreenContent              (First-Time 4-Step Setup Flow)
 └── NoorPrayerAppRoot (Floating Minimal Dock + 4 Screens)
      ├── NotificationLockScreenContent   (Alerts & Lock Screen Preview)
      ├── PrayerHomeScreenContent         (Open Hero, Daily Prayers, Makruh, Modals)
      ├── AnalyticsScreenContent          (KPI Strip, Qaza Backlog, 7w Grid, Athkaar)
      └── ArchitectureBlueprintScreen     (Appearance, Dynamic Icon, Calculation, Madhab, GPS)
                    │
                    ▼
           PrayerHabitViewModel (StateFlow<PrayerDashboardUiState>)
          ├── PrayerTimeCalculator        (12 Global Methods + Manual Angles + Hanafi/Standard Asr)
          ├── LauncherIconManager         (10 Prayer × Theme Aliases + Neutral Default Sync)
          ├── PrayerHabitDatabase (Room)  (Daily logs, custom timings, Athkaar, history)
          ├── PrayerAlarmDataStore        (Onboarding, calculation config, theme, icon toggle)
          └── PrayerAlarmScheduler        (Exact AlarmManager + BroadcastReceiver + Icon Sync)
```

- **UI**: Jetpack Compose, Material 3, Edge-to-Edge WindowInsets
- **State & Concurrency**: MVVM, `ViewModel`, Kotlin Coroutines, `StateFlow`
- **Persistence**: Room (SQLite via KSP) + Jetpack DataStore Preferences
- **Location**: Google Play Services Fused Location Provider
- **Testing**: JUnit 4, Robolectric, Compose UI Test

---

## Download & Install

Pre-built Android APKs are published automatically to the **[GitHub Releases](../../releases)** page (and mirrored in the `/release` folder).

1. Go to the **Releases** section on GitHub and download the latest `NoorPrayer-*.apk`.
2. Transfer or open the `.apk` on your Android device (Android 7.0 / API 24+).
3. Allow **Install unknown apps** if prompted by Android, then install.
4. For reliable background prayer alerts on Android 12+, grant **Notifications** and **Alarms & Reminders** permissions when prompted.

---

## Building Locally

### Prerequisites
- **JDK 11** or higher
- **Android SDK** with `compileSdk 36`

### Build & Test Commands

```bash
# Compile and assemble the debug APK
gradle :app:assembleDebug

# Run JVM and Robolectric unit tests
gradle :app:testDebugUnitTest
```

The built debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk` and copied to `release/NoorPrayer-debug.apk`.

---

## Automated GitHub Releases

This repository includes `.github/workflows/publish-release.yml`, which automatically publishes the APK from `/release` to **GitHub Releases** along with a generated `SHA256SUMS.txt` file whenever:

1. An updated `.apk` is pushed to `release/` on `main` or `master`.
2. The workflow is triggered manually via **Actions → Publish APK to GitHub Releases → Run workflow** (with optional custom tag, release title, and pre-release toggle).

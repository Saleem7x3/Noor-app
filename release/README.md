# Noor Prayer Releases

Release APKs for **Noor Prayer** (`com.creationers.noorprayer`) are built, tested, and signed directly in GitHub Actions (`.github/workflows/publish-release.yml`) and published to the repository's **[GitHub Releases](../../releases)** page. Pre-built `.apk` binaries are no longer committed to git (`release/*.apk` is ignored in `.gitignore`).

## Automated GitHub Releases

Push a semantic version tag (e.g., `git tag v1.0.0 && git push origin v1.0.0`) or trigger **Actions → Build & Publish Noor Prayer Release → Run workflow** to run the full Robolectric test suite, assemble the R8-minified signed release APK, compute `SHA256SUMS.txt`, and publish the release automatically.

## Latest Build Highlights

- **Production Open-Source Polish (`com.creationers.noorprayer`)**: Refactored package identity and `applicationId` to `com.creationers.noorprayer`, enabled R8 minification, resource shrinking, and PNG crunching for release builds with explicit Room/DataStore/Receiver/Enum keep rules, removed ~73 MB of committed binary/screenshot bloat, and upgraded GitHub Actions to build and sign release APKs directly in CI.
- **Simplified Next-Event Notification & Natural Labels**: Tracks only the immediate next milestone (**Starts**, **Adhan/Azan**, **Jama'ah/Jamaat**, or **Ends**) all day with a single `0% → 100%` loading bar filling up until that exact event's time, **Mark as Prayed** (during active unprayed windows), **Snooze 5m**, and **Dismiss** actions. Removed post-Jama'ah repeating nag loops and the nagging foreground service, standardized every alert to **Notification Sound** by default (never Alarm sound), and added **Settings → Notifications → After Marking Prayed** (**Next Prayer** default vs. **Hide Until Next**).
- **Direct GitHub Releases Auto-Updater (`Saleem7x3/Noor-app` Stable)**: Pointed directly at `Saleem7x3/Noor-app`'s latest stable GitHub Releases (`/releases/latest`) with weekly background notifications and zero-permission in-app APK downloading via Android's `DownloadManager` with live progress, cancel, and GitHub Release fallback.
- **Regional South Asian Terminology (`Auto` · `International` · `South Asian`)**: Automatically switches to **Azan**, **Jamaat**, **Zuhr**, **Jummah**, and **Azkar** for Pakistan, India, and Bangladesh timezones/cities (with an instant Settings toggle propagating across all screens, dialogs, onboarding, and notifications).
- **Screen 2 Cycling Upcoming Countdown**: When the current prayer is marked prayed (or before the next prayer begins), the Prayers hero countdown cycles smoothly across **Next prayer in**, **Next Adhan/Azan in**, and **Next Jama'ah/Jamaat/Jumu'ah/Jummah in** with tap-to-advance haptics and stage dots.
- **Enhanced Settings Five-Pillar Preview Studio & Dynamic Adaptive Icons**: 10 adaptive launcher icon variants (5 prayers × OLED Dark / Apple White Light) plus a neutral default icon for Sunrise→Dhuhr (with Android 13+ monochrome layers), interactive prayer pills, local Light/Dark preview switcher, tile replay, and Full-Screen Launch overlay replay.
- **4-Step First-Time Onboarding & 12 Global Calculation Methods**: Guided GPS/Location, Asr Madhab (**Standard** 1× vs. **Hanafi** 2× shadow), 12 calculation presets + Manual Custom Angles, Time-Aware Prayer Catch-Up, and Analytics Starting Point.

## Manual Sideload Installation

1. Download the latest `NoorPrayer-*.apk` from **[GitHub Releases](../../releases)**.
2. Open the APK on your Android phone (Android 7.0+).
3. Allow *Install unknown apps* if prompted by Android.

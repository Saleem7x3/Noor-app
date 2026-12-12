# Noor Prayer Releases

Signed R8-minified release APKs for **Noor Prayer** (`com.creationers.noorprayer`) are stored in `/release` (e.g., `release/NoorPrayer-v2.0.0.apk`) and automatically published to the repository's **[GitHub Releases (latest)](../../releases/latest)** page by `.github/workflows/publish-release.yml`.

## Automated GitHub Releases

Push an updated APK in `release/*.apk`, push a version tag (e.g., `git tag v2.0.0 && git push origin v2.0.0`), or trigger **Actions → Build & Publish Noor Prayer Release → Run workflow** to publish the APK directly to `releases/latest` along with `SHA256SUMS.txt`.

## Latest Build Highlights

- **100% FOSS & Smaller APK Footprint**: Replaced Google Play Services Location with native Android `LocationManager` for full F-Droid/FOSS readiness, removed `material-icons-extended` in favor of lightweight local vector drawables, trimmed unused font assets, and verified R8 minification, resource shrinking, and PNG crunching.
- **Ultra-Low Battery & CPU Architecture**: Split `PrayerHabitViewModel` into pure domain use-cases (`ResolveActivePrayerWindowUseCase`, `ComputeAnalyticsUseCase`, `PrayerCatchUpUseCase`, `AthkaarUseCase`), isolated the 1 Hz live countdown to only the Hero Timer and Lock Preview while subscribed, and replaced background notification polling with Android's native live SystemUI chronometer paired with the stage progress bar.
- **Classic Screen 1 + Live Next-Event System Notifications**: Restored Screen 1's glanceable 3-column `Starts / Adhan / Ends` schedule, rotating countdown with dual `Adhan` and `Jama'ah` checkpoints, `Unlocks at` / `Mark as Prayed` actions, and expandable `Alert Armed` test panel—while keeping streamlined Next-Event Android system notifications with **Mark as Prayed**, **Snooze 5m**, and **Dismiss** actions.
- **Smoother Compose Rendering & Modular Feature Screens**: Added `@Immutable` UI state annotations, stable LazyColumn/grid keys, and memoized derivations across Home, Alerts, Analytics, Onboarding, and Settings.
- **Offline JSON Backup & Restore (Zero Permissions)**: Export all prayer history, streaks, Qaza backlog, custom Mosque Adhan & Jama'ah schedules, Athkaar logs, location, and preferences into `noor-backup-YYYY-MM-DD.json` via Android's Storage Access Framework (`Settings → Backup & Restore`), and restore atomically from **Onboarding Step 1** (skipping setup) or **Settings**.
- **Direct GitHub Releases Auto-Updater & Regional Terminology**: Seamless in-app updates from `Saleem7x3/Noor-app` stable releases, automatic South Asian / International terminology (`Auto` · `International` · `South Asian`), 12 calculation methods, dynamic adaptive launcher icons, and guided 4-step onboarding.

## Migrating from Legacy Noor (`com.aistudio.noorprayer.kxmzqp`)

1. Install `release/NoorPrayer-Legacy-Exporter-kxmzqp.apk` over your old Noor app (upgrades in place while preserving all local data).
2. Open the old app and tap **Export** on the top migration banner (or **Settings → Backup & Restore → Export Backup**) to save `noor-backup-YYYY-MM-DD.json`.
3. Install `release/NoorPrayer-v2.0.0.apk`, tap **Restore Backup** right on Step 1 of Onboarding, and select your JSON file — all streaks, Mosque schedules, and alarms restore immediately.
4. Once verified, you can uninstall the legacy Noor app.

## Manual Sideload Installation

1. Download the latest `NoorPrayer-*.apk` from **[GitHub Releases](../../releases)**.
2. Open the APK on your Android phone (Android 7.0+).
3. Allow *Install unknown apps* if prompted by Android.

# Noor Prayer Releases

Release APKs for **Noor Prayer** (`com.creationers.noorprayer`) are built, tested, and signed directly in GitHub Actions (`.github/workflows/publish-release.yml`) and published to the repository's **[GitHub Releases](../../releases)** page. Pre-built `.apk` binaries are no longer committed to git (`release/*.apk` is ignored in `.gitignore`).

## Automated GitHub Releases

Push a semantic version tag (e.g., `git tag v2.0.0 && git push origin v2.0.0`) or trigger **Actions → Build & Publish Noor Prayer Release → Run workflow** to run the full Robolectric test suite, assemble the R8-minified signed release APK, compute `SHA256SUMS.txt`, and publish the release automatically.

## Latest Build Highlights

- **100% FOSS & Smaller APK Footprint**: Replaced Google Play Services Location with native Android `LocationManager` for full F-Droid/FOSS readiness, removed `material-icons-extended` in favor of lightweight local vector drawables, trimmed unused font assets, and verified R8 minification, resource shrinking, and PNG crunching.
- **Ultra-Low Battery & CPU Architecture**: Split `PrayerHabitViewModel` into pure domain use-cases (`ResolveActivePrayerWindowUseCase`, `ComputeAnalyticsUseCase`, `PrayerCatchUpUseCase`, `AthkaarUseCase`), isolated the 1 Hz live countdown to only the Hero Timer and Lock Preview while subscribed, and replaced background notification polling with Android's native live SystemUI chronometer paired with the stage progress bar.
- **Classic Screen 1 + Live Next-Event System Notifications**: Restored Screen 1's glanceable 3-column `Starts / Adhan / Ends` schedule, rotating countdown with dual `Adhan` and `Jama'ah` checkpoints, `Unlocks at` / `Mark as Prayed` actions, and expandable `Alert Armed` test panel—while keeping streamlined Next-Event Android system notifications with **Mark as Prayed**, **Snooze 5m**, and **Dismiss** actions.
- **Smoother Compose Rendering & Modular Feature Screens**: Added `@Immutable` UI state annotations, stable LazyColumn/grid keys, and memoized derivations across Home, Alerts, Analytics, Onboarding, and Settings.
- **Direct GitHub Releases Auto-Updater & Regional Terminology**: Seamless in-app updates from `Saleem7x3/Noor-app` stable releases, automatic South Asian / International terminology (`Auto` · `International` · `South Asian`), 12 calculation methods, dynamic adaptive launcher icons, and guided 4-step onboarding.

## Manual Sideload Installation

1. Download the latest `NoorPrayer-*.apk` from **[GitHub Releases](../../releases)**.
2. Open the APK on your Android phone (Android 7.0+).
3. Allow *Install unknown apps* if prompted by Android.

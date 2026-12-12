package com.creationers.noorprayer

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.creationers.noorprayer.domain.AppUpdateCheckResult
import com.creationers.noorprayer.domain.AppUpdateChecker
import com.creationers.noorprayer.domain.AppUpdateDownloadState
import com.creationers.noorprayer.domain.AppUpdateDownloader
import com.creationers.noorprayer.domain.AppUpdateInfo
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.IslamicTerminologyResolver
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.PrayerIconSlot
import com.creationers.noorprayer.domain.TerminologyMode
import com.creationers.noorprayer.domain.UpdateCheckUiState
import com.creationers.noorprayer.ui.feature.settings.ArchitectureBlueprintScreenContent
import com.creationers.noorprayer.ui.theme.MyApplicationTheme
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import com.creationers.noorprayer.viewmodel.PrayerHabitViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.HttpURLConnection

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TerminologyAndUpdateTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `auto terminology selects South Asian vocabulary for Pakistan India and Bangladesh`() {
        val karachi = CityLocation("karachi", "Karachi", "Pakistan", 24.8607, 67.0011, 5.0)
        val delhi = CityLocation("delhi", "New Delhi", "India", 28.6139, 77.2090, 5.5)
        val dhaka = CityLocation("dhaka", "Dhaka", "Bangladesh", 23.8103, 90.4125, 6.0)

        for (city in listOf(karachi, delhi, dhaka)) {
            val terms = IslamicTerminologyResolver.resolve(TerminologyMode.AUTO, city, "UTC")
            assertTrue("Expected South Asian terms for ${city.name}", terms.isSouthAsian)
            assertEquals("Azan", terms.adhan)
            assertEquals("Jamaat", terms.jamaah)
            assertEquals("Zuhr", terms.dhuhr)
            assertEquals("Jummah", terms.jumuah)
            assertEquals("Azkar", terms.athkaar)
        }

        // Device timezone detection when no city is specified
        assertTrue(IslamicTerminologyResolver.resolve(TerminologyMode.AUTO, null, "Asia/Karachi").isSouthAsian)
        assertTrue(IslamicTerminologyResolver.resolve(TerminologyMode.AUTO, null, "Asia/Kolkata").isSouthAsian)
        assertTrue(IslamicTerminologyResolver.resolve(TerminologyMode.AUTO, null, "Asia/Calcutta").isSouthAsian)
        assertTrue(IslamicTerminologyResolver.resolve(TerminologyMode.AUTO, null, "Asia/Dhaka").isSouthAsian)
    }

    @Test
    fun `auto terminology selects International vocabulary for non-South-Asian regions and respects explicit overrides`() {
        val london = CityLocation("london", "London", "United Kingdom", 51.5072, -0.1276, 0.0)
        val riyadh = CityLocation("riyadh", "Riyadh", "Saudi Arabia", 24.7136, 46.6753, 3.0)
        val karachi = CityLocation("karachi", "Karachi", "Pakistan", 24.8607, 67.0011, 5.0)

        for (city in listOf(london, riyadh)) {
            val terms = IslamicTerminologyResolver.resolve(TerminologyMode.AUTO, city, "Europe/London")
            assertFalse("Expected International terms for ${city.name}", terms.isSouthAsian)
            assertEquals("Adhan", terms.adhan)
            assertEquals("Jama'ah", terms.jamaah)
            assertEquals("Dhuhr", terms.dhuhr)
            assertEquals("Jumu'ah", terms.jumuah)
            assertEquals("Athkaar", terms.athkaar)
        }

        // Explicit overrides always win
        assertTrue(IslamicTerminologyResolver.resolve(TerminologyMode.SOUTH_ASIAN, london, "Europe/London").isSouthAsian)
        assertFalse(IslamicTerminologyResolver.resolve(TerminologyMode.INTERNATIONAL, karachi, "Asia/Karachi").isSouthAsian)
    }

    @Test
    fun `updater targets Saleem7x3 Noor-app latest stable releases and maps 404 calmly`() {
        assertEquals("Saleem7x3/Noor-app", AppUpdateChecker.OFFICIAL_REPO_SLUG)
        assertEquals(
            "https://api.github.com/repos/Saleem7x3/Noor-app/releases/latest",
            AppUpdateChecker.LATEST_RELEASE_API_URL
        )
        assertEquals(
            "https://github.com/Saleem7x3/Noor-app/releases",
            AppUpdateChecker.RELEASES_PAGE_URL
        )
        assertEquals(
            "https://github.com/Saleem7x3/Noor-app/releases/latest",
            AppUpdateChecker.LATEST_RELEASE_PAGE_URL
        )

        val notPublished = AppUpdateChecker.interpretHttpResponse(
            httpCode = HttpURLConnection.HTTP_NOT_FOUND,
            responseBody = null,
            currentVersionName = "1.0",
            currentVersionCode = 1
        )
        assertEquals(AppUpdateCheckResult.NoReleasesPublished, notPublished)
    }

    @Test
    fun `version comparison handles semver and CI build tags`() {
        assertTrue(AppUpdateChecker.isRemoteVersionNewer("v1.1.0", "1.0", 1))
        assertTrue(AppUpdateChecker.isRemoteVersionNewer("2.0", "1.9.5", 10))
        assertFalse(AppUpdateChecker.isRemoteVersionNewer("v1.0.0", "1.0", 1))
        assertFalse(AppUpdateChecker.isRemoteVersionNewer("v0.9.9", "1.0", 1))

        // Workflow tag format v1.0-build.5-abc1234
        assertTrue(AppUpdateChecker.isRemoteVersionNewer("v1.0-build.5-abc1234", "1.0", 1))
        assertFalse(AppUpdateChecker.isRemoteVersionNewer("v1.0-build.1-abc1234", "1.0", 1))
    }

    @Test
    fun `GitHub release JSON parser extracts tag apk asset ignores prereleases and cleans notes`() {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "name": "Noor Prayer 1.2.0",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/Saleem7x3/Noor-app/releases/tag/v1.2.0",
              "published_at": "2026-12-11T10:00:00Z",
              "body": "## Highlights\n- **South Asian terminology** support\n- SHA-256: deadbeef",
              "assets": [
                {
                  "name": "SHA256SUMS.txt",
                  "browser_download_url": "https://github.com/Saleem7x3/Noor-app/releases/download/v1.2.0/SHA256SUMS.txt"
                },
                {
                  "name": "NoorPrayer-v1.2.0.apk",
                  "browser_download_url": "https://github.com/Saleem7x3/Noor-app/releases/download/v1.2.0/NoorPrayer-v1.2.0.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateChecker.parseGitHubReleaseJson(sampleJson)
        assertNotNull(parsed)
        assertEquals("v1.2.0", parsed!!.latestVersionTag)
        assertEquals("Noor Prayer 1.2.0", parsed.releaseTitle)
        assertEquals("NoorPrayer-v1.2.0.apk", parsed.apkFileName)
        assertEquals(
            "https://github.com/Saleem7x3/Noor-app/releases/download/v1.2.0/NoorPrayer-v1.2.0.apk",
            parsed.apkDownloadUrl
        )
        assertTrue(parsed.releaseNotes.contains("South Asian terminology"))
        assertFalse(parsed.releaseNotes.contains("SHA-256"))

        // Prereleases must be ignored
        val prereleaseJson = sampleJson.replace("\"prerelease\": false", "\"prerelease\": true")
        assertNull(AppUpdateChecker.parseGitHubReleaseJson(prereleaseJson))

        // Multi-APK releases must ignore Legacy/Exporter helper APKs and pick the main NoorPrayer APK
        val multiApkJson = """
            {
              "tag_name": "v2.0.0",
              "name": "Noor Prayer v2.0.0",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/Saleem7x3/Noor-app/releases/tag/v2.0.0",
              "published_at": "2026-12-12T10:00:00Z",
              "body": "Includes main APK and legacy exporter.",
              "assets": [
                {
                  "name": "Legacy-Noor-Exporter-kxmzqp.apk",
                  "browser_download_url": "https://github.com/Saleem7x3/Noor-app/releases/download/v2.0.0/Legacy-Noor-Exporter-kxmzqp.apk"
                },
                {
                  "name": "NoorPrayer-Legacy-Exporter-kxmzqp.apk",
                  "browser_download_url": "https://github.com/Saleem7x3/Noor-app/releases/download/v2.0.0/NoorPrayer-Legacy-Exporter-kxmzqp.apk"
                },
                {
                  "name": "NoorPrayer-v2.0.0.apk",
                  "browser_download_url": "https://github.com/Saleem7x3/Noor-app/releases/download/v2.0.0/NoorPrayer-v2.0.0.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedMulti = AppUpdateChecker.parseGitHubReleaseJson(multiApkJson)
        assertNotNull(parsedMulti)
        assertEquals("NoorPrayer-v2.0.0.apk", parsedMulti!!.apkFileName)
    }

    @Test
    fun `downloader sanitizes filenames and formats byte progress`() {
        assertEquals(
            "NoorPrayer-v1.2.0.apk",
            AppUpdateDownloader.sanitizeApkFileName("NoorPrayer-v1.2.0.apk", "v1.2.0")
        )
        assertEquals(
            "NoorPrayer-v1.2.0.apk",
            AppUpdateDownloader.sanitizeApkFileName("../../evil/NoorPrayer-v1.2.0.apk", "v1.2.0")
        )
        assertEquals(
            "NoorPrayer-v1.3.apk",
            AppUpdateDownloader.sanitizeApkFileName(null, "v1.3")
        )
        assertEquals(50, AppUpdateDownloader.computeProgressPercent(5 * 1024 * 1024L, 10 * 1024 * 1024L))
        assertEquals(-1, AppUpdateDownloader.computeProgressPercent(1024L, 0L))
        assertEquals("5.0 / 10.0 MB", AppUpdateDownloader.formatBytesProgress(5 * 1024 * 1024L, 10 * 1024 * 1024L))
    }

    @Test
    fun `upcoming hero blink items cycle prayer adhan and jamaah in both regional modes`() {
        val intl = PrayerHabitViewModel.buildUpcomingHeroBlinkItems(
            untilPrayerText = "01:15:20",
            untilAdhanText = "01:30:20",
            untilJamaahText = "01:45:20",
            terms = IslamicTerms.International,
            isJumuah = false
        )
        assertEquals(
            listOf(
                "Next prayer in 01:15:20",
                "Next Adhan in 01:30:20",
                "Next Jama'ah in 01:45:20"
            ),
            intl
        )

        val southAsian = PrayerHabitViewModel.buildUpcomingHeroBlinkItems(
            untilPrayerText = "01:15:20",
            untilAdhanText = "01:30:20",
            untilJamaahText = "01:45:20",
            terms = IslamicTerms.SouthAsian,
            isJumuah = false
        )
        assertEquals(
            listOf(
                "Next prayer in 01:15:20",
                "Next Azan in 01:30:20",
                "Next Jamaat in 01:45:20"
            ),
            southAsian
        )

        val southAsianFriday = PrayerHabitViewModel.buildUpcomingHeroBlinkItems(
            untilPrayerText = "00:45:00",
            untilAdhanText = "01:00:00",
            untilJamaahText = "01:30:00",
            terms = IslamicTerms.SouthAsian,
            isJumuah = true
        )
        assertEquals("Next Jummah in 01:30:00", southAsianFriday[2])
    }

    @Test
    fun `settings app updates shows fixed Saleem7x3 channel without editable field and triggers in-app download`() {
        var downloadedRelease: AppUpdateInfo? = null
        val release = AppUpdateInfo(
            latestVersionTag = "v1.2.0",
            releaseTitle = "Noor Prayer 1.2.0",
            releaseNotes = "Direct in-app updates.",
            releasePageUrl = "https://github.com/Saleem7x3/Noor-app/releases/tag/v1.2.0",
            apkDownloadUrl = "https://github.com/Saleem7x3/Noor-app/releases/download/v1.2.0/NoorPrayer-v1.2.0.apk",
            apkFileName = "NoorPrayer-v1.2.0.apk",
            publishedAt = "2026-12-11T10:00:00Z"
        )
        val uiState = PrayerDashboardUiState(
            updateCheckState = UpdateCheckUiState.UpdateAvailable(release),
            appUpdateDownloadState = AppUpdateDownloadState.Idle
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                ArchitectureBlueprintScreenContent(
                    uiState = uiState,
                    onRequestGpsLocation = {},
                    onDownloadUpdate = { downloadedRelease = it },
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        }

        // Editable repository input & Save button must be removed
        composeTestRule.onNodeWithTag("settings_update_repo_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_save_repo_button").assertDoesNotExist()

        // Fixed Saleem7x3/Noor-app stable channel row is displayed
        composeTestRule.onNodeWithTag("settings_release_source_row")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Saleem7x3/Noor-app · Stable").assertIsDisplayed()

        // Tapping Download triggers the in-app downloader callback
        composeTestRule.onNodeWithTag("settings_download_update_button")
            .performScrollTo()
            .performClick()
        assertEquals(release, downloadedRelease)
    }

    @Test
    fun `settings five pillar preview studio triggers full screen launch with chosen slot and local theme`() {
        var replayedPillarIndex: Int? = -1
        var replayedDarkMode: Boolean? = null

        val uiState = PrayerDashboardUiState(
            activeIconPrayerSlot = PrayerIconSlot.FAJR,
            terms = IslamicTerms.SouthAsian
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                ArchitectureBlueprintScreenContent(
                    uiState = uiState,
                    onRequestGpsLocation = {},
                    onReplayFullScreenLaunch = { pillarIdx, isDark ->
                        replayedPillarIndex = pillarIdx
                        replayedDarkMode = isDark
                    },
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        }

        // Select Maghrib pillar slot & switch local preview switcher to Light mode
        composeTestRule.onNodeWithTag("settings_preview_slot_maghrib")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("settings_preview_theme_light")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("settings_preview_fullscreen_launch_button")
            .performScrollTo()
            .performClick()

        assertEquals(3, replayedPillarIndex) // Maghrib = pillar index 3
        assertEquals(false, replayedDarkMode) // Local preview switched to Light
    }
}

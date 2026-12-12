package com.example

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.domain.AppUpdateChecker
import com.example.domain.CityLocation
import com.example.domain.IslamicTerminologyResolver
import com.example.domain.IslamicTerms
import com.example.domain.PrayerIconSlot
import com.example.domain.TerminologyMode
import com.example.ui.screens.ArchitectureBlueprintScreenContent
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.PrayerDashboardUiState
import com.example.viewmodel.PrayerHabitViewModel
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
    fun `repo slug normalization accepts plain slugs and full GitHub URLs`() {
        assertEquals("noor-app/noor-prayer", AppUpdateChecker.normalizeRepoSlug("noor-app/noor-prayer"))
        assertEquals(
            "noor-app/noor-prayer",
            AppUpdateChecker.normalizeRepoSlug("https://github.com/noor-app/noor-prayer/releases")
        )
        assertEquals(
            "noor-app/noor-prayer",
            AppUpdateChecker.normalizeRepoSlug("github.com/noor-app/noor-prayer.git")
        )
        assertNull(AppUpdateChecker.normalizeRepoSlug("not-a-valid-slug"))
        assertNull(AppUpdateChecker.normalizeRepoSlug("   "))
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
    fun `GitHub release JSON parser extracts tag apk asset and cleaned release notes`() {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "name": "Noor Prayer 1.2.0",
              "html_url": "https://github.com/noor-app/noor-prayer/releases/tag/v1.2.0",
              "published_at": "2026-12-11T10:00:00Z",
              "body": "## Highlights\n- **South Asian terminology** support\n- SHA-256: deadbeef",
              "assets": [
                {
                  "name": "NoorPrayer-debug.apk",
                  "browser_download_url": "https://github.com/noor-app/noor-prayer/releases/download/v1.2.0/NoorPrayer-debug.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateChecker.parseGitHubReleaseJson(sampleJson, "noor-app/noor-prayer")
        assertNotNull(parsed)
        assertEquals("v1.2.0", parsed!!.latestVersionTag)
        assertEquals("Noor Prayer 1.2.0", parsed.releaseTitle)
        assertEquals(
            "https://github.com/noor-app/noor-prayer/releases/download/v1.2.0/NoorPrayer-debug.apk",
            parsed.preferredOpenUrl
        )
        assertTrue(parsed.releaseNotes.contains("South Asian terminology"))
        assertFalse(parsed.releaseNotes.contains("SHA-256"))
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

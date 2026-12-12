package com.creationers.noorprayer

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.creationers.noorprayer.ui.components.NoorLaunchOverlay
import com.creationers.noorprayer.ui.components.NoorPillarLoader
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NoorPillarLoaderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `indeterminate wave loader displays with loading accessibility description`() {
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            NoorPillarLoader(
                activePrayerIndex = null,
                isDarkTheme = true,
                settleToNeutral = false,
                modifier = Modifier.size(48.dp)
            )
        }

        composeTestRule.mainClock.advanceTimeBy(250L)

        composeTestRule.onNodeWithTag("noor_pillar_loader")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Loading")
    }

    @Test
    fun `active prayer intro sweep settles on target pillar and fires onIntroComplete`() {
        var introCompleted = false

        composeTestRule.setContent {
            NoorPillarLoader(
                activePrayerIndex = 2,
                isDarkTheme = false,
                introDurationMillis = 900,
                onIntroComplete = { introCompleted = true },
                modifier = Modifier.size(116.dp)
            )
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("noor_pillar_loader")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Noor Prayer Asr active indicator")
        assertTrue("Expected onIntroComplete to fire after active prayer sweep", introCompleted)
    }

    @Test
    fun `neutral sunrise to dhuhr settle renders neutral emblem and fires onIntroComplete`() {
        var introCompleted = false

        composeTestRule.setContent {
            NoorPillarLoader(
                activePrayerIndex = null,
                isDarkTheme = true,
                settleToNeutral = true,
                introDurationMillis = 900,
                onIntroComplete = { introCompleted = true },
                modifier = Modifier.size(116.dp)
            )
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("noor_pillar_loader")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Noor Prayer neutral five-pillar emblem")
        assertTrue("Expected onIntroComplete to fire after neutral settle", introCompleted)
    }

    @Test
    fun `launch overlay renders wordmark and loader then dismisses cleanly`() {
        var overlayVisible by mutableStateOf(true)
        var introCompleted = false

        composeTestRule.setContent {
            NoorLaunchOverlay(
                visible = overlayVisible,
                isDataReady = true,
                activePrayerIndex = 4,
                isDarkTheme = true,
                onIntroComplete = { introCompleted = true }
            )
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("noor_launch_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithText("NOOR PRAYER").assertIsDisplayed()
        composeTestRule.onNodeWithTag("noor_pillar_loader")
            .assertContentDescriptionEquals("Noor Prayer Isha active indicator")
        assertTrue("Expected launch overlay intro to complete", introCompleted)

        overlayVisible = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("noor_launch_overlay").assertDoesNotExist()
    }
}

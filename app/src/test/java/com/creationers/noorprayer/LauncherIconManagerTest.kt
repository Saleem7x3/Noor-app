package com.creationers.noorprayer

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.creationers.noorprayer.domain.CalculatedPrayerTimes
import com.creationers.noorprayer.domain.LauncherIconManager
import com.creationers.noorprayer.domain.PrayerIconSlot
import com.creationers.noorprayer.ui.theme.AppThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LauncherIconManagerTest {

    private val sampleTimes = CalculatedPrayerTimes(
        fajrMinutes = 5 * 60,           // 05:00
        sunriseMinutes = 6 * 60 + 30,   // 06:30
        dhuhrMinutes = 12 * 60 + 30,    // 12:30
        asrMinutes = 16 * 60,           // 16:00
        maghribMinutes = 18 * 60 + 45,  // 18:45
        ishaMinutes = 20 * 60 + 15,     // 20:15
        islamicMidnightMinutes = 23 * 60 + 52
    )

    private val pkg = "com.creationers.noorprayer"

    @Test
    fun `all five prayer windows map to expected dark and light components`() {
        val windows = listOf(
            Triple(5 * 60 + 15, LauncherIconManager.ALIAS_FAJR_DARK, LauncherIconManager.ALIAS_FAJR_LIGHT),
            Triple(13 * 60, LauncherIconManager.ALIAS_DHUHR_DARK, LauncherIconManager.ALIAS_DHUHR_LIGHT),
            Triple(16 * 60 + 30, LauncherIconManager.ALIAS_ASR_DARK, LauncherIconManager.ALIAS_ASR_LIGHT),
            Triple(19 * 60, LauncherIconManager.ALIAS_MAGHRIB_DARK, LauncherIconManager.ALIAS_MAGHRIB_LIGHT),
            Triple(21 * 60, LauncherIconManager.ALIAS_ISHA_DARK, LauncherIconManager.ALIAS_ISHA_LIGHT)
        )

        for ((minutesOfDay, expectedDarkAlias, expectedLightAlias) in windows) {
            val slot = LauncherIconManager.resolvePrayerIconSlot(minutesOfDay, sampleTimes)
            val darkComp = LauncherIconManager.resolveTargetComponent(
                packageName = pkg,
                themeMode = AppThemeMode.APPLE_OLED_DARK,
                systemNightModeActive = false,
                slot = slot,
                dynamicEnabled = true
            )
            val lightComp = LauncherIconManager.resolveTargetComponent(
                packageName = pkg,
                themeMode = AppThemeMode.APPLE_WHITE_LIGHT,
                systemNightModeActive = true,
                slot = slot,
                dynamicEnabled = true
            )
            assertEquals(ComponentName(pkg, expectedDarkAlias), darkComp)
            assertEquals(ComponentName(pkg, expectedLightAlias), lightComp)
        }
    }

    @Test
    fun `system auto follows system night mode for dark and light icon selection`() {
        val dhuhrSlot = LauncherIconManager.resolvePrayerIconSlot(13 * 60 + 10, sampleTimes)
        assertEquals(PrayerIconSlot.DHUHR, dhuhrSlot)

        val autoDark = LauncherIconManager.resolveTargetComponent(
            packageName = pkg,
            themeMode = AppThemeMode.SYSTEM_AUTO,
            systemNightModeActive = true,
            slot = dhuhrSlot,
            dynamicEnabled = true
        )
        val autoLight = LauncherIconManager.resolveTargetComponent(
            packageName = pkg,
            themeMode = AppThemeMode.SYSTEM_AUTO,
            systemNightModeActive = false,
            slot = dhuhrSlot,
            dynamicEnabled = true
        )

        assertEquals(ComponentName(pkg, LauncherIconManager.ALIAS_DHUHR_DARK), autoDark)
        assertEquals(ComponentName(pkg, LauncherIconManager.ALIAS_DHUHR_LIGHT), autoLight)
    }

    @Test
    fun `post midnight before fajr remains mapped to isha`() {
        val lateNightTimes = listOf(0, 1 * 60 + 30, 4 * 60 + 59)
        for (minute in lateNightTimes) {
            val slot = LauncherIconManager.resolvePrayerIconSlot(minute, sampleTimes)
            assertEquals("minute=$minute should map to ISHA", PrayerIconSlot.ISHA, slot)
            assertEquals(
                ComponentName(pkg, LauncherIconManager.ALIAS_ISHA_DARK),
                LauncherIconManager.resolveTargetComponent(
                    packageName = pkg,
                    themeMode = AppThemeMode.APPLE_OLED_DARK,
                    systemNightModeActive = false,
                    slot = slot,
                    dynamicEnabled = true
                )
            )
            assertEquals(
                ComponentName(pkg, LauncherIconManager.ALIAS_ISHA_LIGHT),
                LauncherIconManager.resolveTargetComponent(
                    packageName = pkg,
                    themeMode = AppThemeMode.APPLE_WHITE_LIGHT,
                    systemNightModeActive = true,
                    slot = slot,
                    dynamicEnabled = true
                )
            )
        }
    }

    @Test
    fun `sunrise to dhuhr window resolves to neutral default alias`() {
        val postSunriseTimes = listOf(6 * 60 + 30, 9 * 60, 12 * 60 + 29)
        for (minute in postSunriseTimes) {
            val slot = LauncherIconManager.resolvePrayerIconSlot(minute, sampleTimes)
            assertEquals("minute=$minute should map to DEFAULT", PrayerIconSlot.DEFAULT, slot)
            assertEquals(
                ComponentName(pkg, LauncherIconManager.ALIAS_DEFAULT),
                LauncherIconManager.resolveTargetComponent(
                    packageName = pkg,
                    themeMode = AppThemeMode.APPLE_OLED_DARK,
                    systemNightModeActive = true,
                    slot = slot,
                    dynamicEnabled = true
                )
            )
            assertEquals(
                ComponentName(pkg, LauncherIconManager.ALIAS_DEFAULT),
                LauncherIconManager.resolveTargetComponent(
                    packageName = pkg,
                    themeMode = AppThemeMode.APPLE_WHITE_LIGHT,
                    systemNightModeActive = false,
                    slot = slot,
                    dynamicEnabled = true
                )
            )
        }
    }

    @Test
    fun `disabled dynamic launcher icon always resolves to neutral default alias`() {
        for (slot in PrayerIconSlot.entries) {
            val darkComp = LauncherIconManager.resolveTargetComponent(
                packageName = pkg,
                themeMode = AppThemeMode.APPLE_OLED_DARK,
                systemNightModeActive = true,
                slot = slot,
                dynamicEnabled = false
            )
            val lightComp = LauncherIconManager.resolveTargetComponent(
                packageName = pkg,
                themeMode = AppThemeMode.APPLE_WHITE_LIGHT,
                systemNightModeActive = false,
                slot = slot,
                dynamicEnabled = false
            )
            assertEquals(ComponentName(pkg, LauncherIconManager.ALIAS_DEFAULT), darkComp)
            assertEquals(ComponentName(pkg, LauncherIconManager.ALIAS_DEFAULT), lightComp)
        }
    }

    @Test
    fun `applyAliasIfNeeded switches active alias atomically and skips redundant writes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val appPkg = context.packageName

        val firstSwitch = LauncherIconManager.applyAliasIfNeeded(context, LauncherIconManager.ALIAS_ASR_DARK)
        assertTrue(firstSwitch)
        assertEquals(
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            pm.getComponentEnabledSetting(ComponentName(appPkg, LauncherIconManager.ALIAS_ASR_DARK))
        )
        assertEquals(
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            pm.getComponentEnabledSetting(ComponentName(appPkg, LauncherIconManager.ALIAS_DEFAULT))
        )

        val redundantSwitch = LauncherIconManager.applyAliasIfNeeded(context, LauncherIconManager.ALIAS_ASR_DARK)
        assertFalse(redundantSwitch)

        val secondSwitch = LauncherIconManager.applyAliasIfNeeded(context, LauncherIconManager.ALIAS_FAJR_LIGHT)
        assertTrue(secondSwitch)
        assertEquals(
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            pm.getComponentEnabledSetting(ComponentName(appPkg, LauncherIconManager.ALIAS_FAJR_LIGHT))
        )
        assertEquals(
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            pm.getComponentEnabledSetting(ComponentName(appPkg, LauncherIconManager.ALIAS_ASR_DARK))
        )
    }
}

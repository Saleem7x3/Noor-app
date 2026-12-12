package com.creationers.noorprayer.viewmodel

import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.data.PrayerRepository
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.IslamicTerminologyResolver
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.TerminologyMode
import com.creationers.noorprayer.notification.ExactPrayerAlarmScheduler
import com.creationers.noorprayer.notification.PrayerNotificationHelper
import com.creationers.noorprayer.ui.theme.AppThemeMode
import com.creationers.noorprayer.ui.theme.DisplayScaleMode
import com.creationers.noorprayer.ui.theme.HeroCardStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Encapsulates user preference and notification configuration writes to DataStore/Room so
 * [PrayerHabitViewModel] focuses on orchestration and prayer habit actions.
 */
internal class PrayerPreferencesCoordinator(
    private val scope: CoroutineScope,
    private val repository: PrayerRepository,
    private val alarmDataStore: PrayerAlarmDataStore,
    private val alarmScheduler: ExactPrayerAlarmScheduler,
    private val getSelectedCity: () -> CityLocation,
    private val onArmAlarms: (CityLocation, Boolean) -> Unit,
    private val onBannerMessage: (String) -> Unit
) {
    fun updateCalculationConfig(
        config: PrayerCalculationConfig,
        onConfigApplied: (PrayerCalculationConfig) -> Unit
    ) {
        onConfigApplied(config)
        scope.launch {
            alarmDataStore.setCalculationConfig(config)
            repository.updateCalculationMethod(config.method.name)
            onArmAlarms(getSelectedCity(), false)
            onBannerMessage("Calculation updated: ${config.shortSummaryBadge}")
        }
    }

    fun updateAnalyticsTrackingPreference(
        ignorePriorDays: Boolean,
        resolvedStartDateIso: String
    ) {
        scope.launch {
            alarmDataStore.setAnalyticsTrackingPreference(resolvedStartDateIso, ignorePriorDays)
            onBannerMessage(
                if (ignorePriorDays) "Analytics tracking from $resolvedStartDateIso (prior days muted)"
                else "Prior days enabled for manual logging in Analytics"
            )
        }
    }

    fun updateHijriDayOffset(newOffset: Int) {
        val clamped = newOffset.coerceIn(-2, 2)
        scope.launch {
            alarmDataStore.setHijriDayOffset(clamped)
            onBannerMessage(
                when {
                    clamped == 0 -> "Hijri date reset to standard calculation (0d)"
                    clamped > 0 -> "Hijri date adjusted by +$clamped day${if (clamped > 1) "s" else ""}"
                    else -> "Hijri date adjusted by $clamped day${if (clamped < -1) "s" else ""}"
                }
            )
        }
    }

    fun updateAutoJamaahWindowMinutes(windowMinutes: Int) {
        val clamped = windowMinutes.coerceIn(0, 60)
        scope.launch {
            alarmDataStore.setAutoJamaahWindowMinutes(clamped)
            onBannerMessage(
                if (clamped == 0) "Jama'ah logging set to Manual Choice (Prayed in Jama'ah vs Individually)"
                else "Auto-record Prayed in Jama'ah when marked within ±${clamped}m of Jama'ah"
            )
        }
    }

    fun updateAutoSilenceDuringJamaah(enabled: Boolean) {
        scope.launch {
            alarmDataStore.setAutoSilenceDuringJamaah(enabled)
            PrayerNotificationHelper.setMasjidAutoSilenceEnabled(alarmScheduler.appContext, enabled)
            onBannerMessage(
                if (enabled) "Masjid Auto-Silence enabled: Completely silent (no vibration) during 15m Jama'ah window"
                else "Masjid Auto-Silence disabled: Normal chimes during Jama'ah window"
            )
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        scope.launch {
            alarmDataStore.setThemeMode(mode.name)
            onBannerMessage("Appearance: ${mode.displayName}")
        }
    }

    fun updateDynamicLauncherIconEnabled(enabled: Boolean) {
        scope.launch {
            alarmDataStore.setDynamicLauncherIconEnabled(enabled)
            alarmScheduler.scheduleNextLauncherIconBoundarySync(getSelectedCity())
            onBannerMessage(
                if (enabled) "Dynamic Prayer Icon enabled · Updates on prayer times & app exit"
                else "Dynamic Prayer Icon off · Neutral icon applies when leaving app"
            )
        }
    }

    fun updateHeroCardStyle(style: HeroCardStyle) {
        scope.launch {
            alarmDataStore.setHeroCardStyle(style.name)
            onBannerMessage("Hero style: ${style.displayName}")
        }
    }

    fun updateDisplayScaleMode(mode: DisplayScaleMode) {
        scope.launch {
            alarmDataStore.setDisplayScaleMode(mode.name)
            onBannerMessage("Display scale: ${mode.displayName}")
        }
    }

    fun updateAfterPrayedNotificationMode(mode: AfterPrayedNotificationMode) {
        scope.launch {
            alarmDataStore.setAfterPrayedNotificationMode(mode.name)
            alarmScheduler.syncAndArmAllDailyAlarms(getSelectedCity(), postActiveWindowNotificationIfNeeded = true, chimeOnPost = false)
            onBannerMessage(
                if (mode == AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST)
                    "After marking prayed: Notification advances immediately to next prayer's start time"
                else
                    "After marking prayed: Notification hides until the next prayer starts"
            )
        }
    }

    fun updateNotificationRepeatInterval(
        nagIntervalMinutes: Int,
        urgentEndWindowMinutes: Int,
        preAdhanAlertMinutes: Int,
        preJamaahAlertMinutes: Int
    ) {
        scope.launch {
            repository.updateNotificationIntervals(
                nagIntervalMinutes,
                urgentEndWindowMinutes,
                preAdhanAlertMinutes,
                preJamaahAlertMinutes
            )
            onArmAlarms(getSelectedCity(), false)
            onBannerMessage(
                "Alerts updated: Pre-Adhan ${preAdhanAlertMinutes}m • Pre-Jama'ah ${preJamaahAlertMinutes}m • Repeat every ${nagIntervalMinutes}m"
            )
        }
    }

    fun updateTerminologyMode(mode: TerminologyMode) {
        scope.launch {
            alarmDataStore.setTerminologyMode(mode.name)
            val resolved = IslamicTerminologyResolver.resolve(mode, getSelectedCity())
            PrayerNotificationHelper.setSouthAsianTermsActive(alarmScheduler.appContext, resolved.isSouthAsian)
            onArmAlarms(getSelectedCity(), false)
            onBannerMessage("Terminology: ${mode.displayName} (${resolved.adhan} · ${resolved.jamaah})")
        }
    }

    fun updateAutoUpdateCheckEnabled(enabled: Boolean) {
        scope.launch {
            alarmDataStore.setAutoUpdateCheckEnabled(enabled)
            alarmScheduler.scheduleWeeklyUpdateCheck()
            onBannerMessage(if (enabled) "Weekly update checks enabled (every 7 days)" else "Automatic update checks paused")
        }
    }
}

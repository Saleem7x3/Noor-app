package com.creationers.noorprayer.viewmodel

import androidx.compose.runtime.Immutable
import com.creationers.noorprayer.data.AlarmLoopRuntimeState
import com.creationers.noorprayer.data.AthkaarHabitUiModel
import com.creationers.noorprayer.data.DayContributionCell
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.data.PrayerSettingEntity
import com.creationers.noorprayer.data.SolarWarningItemUiModel
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.AppUpdateDownloadState
import com.creationers.noorprayer.domain.AppUpdateInfo
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.NextPrayerEventSnapshot
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.PrayerIconSlot
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.domain.TerminologyMode
import com.creationers.noorprayer.domain.UpdateCheckUiState
import com.creationers.noorprayer.domain.usecase.LiveCountdownContext
import com.creationers.noorprayer.ui.theme.AppThemeMode
import com.creationers.noorprayer.ui.theme.DisplayScaleMode
import com.creationers.noorprayer.ui.theme.HeroCardStyle

typealias OnboardingCatchUpChoice = com.creationers.noorprayer.domain.usecase.OnboardingCatchUpChoice
typealias LiveCountdownUiState = com.creationers.noorprayer.domain.usecase.LiveCountdownUiState

enum class AppDisplayMode {
    SHOWCASE_3_SCREENS,
    INTERACTIVE_SINGLE_SCREEN
}

enum class ActiveTab {
    NOTIFICATION_LOCK,
    HOME_PRAYERS,
    ANALYTICS_HABITS,
    ARCHITECTURE_BLUEPRINT
}

/**
 * Configurable countdown target once a prayer/Jama'ah is completed (or when viewing the next prayer):
 * - NEXT_ADHAN: Shows time remaining until the next prayer's Adhan start time
 * - NEXT_JAMAAH: Shows time remaining until the next prayer's Jama'ah congregation time
 */
enum class NextPrayerCountdownMode {
    NEXT_ADHAN,
    NEXT_JAMAAH
}

@Immutable
data class PrayerDashboardUiState(
    val displayMode: AppDisplayMode = AppDisplayMode.INTERACTIVE_SINGLE_SCREEN,
    val activeTab: ActiveTab = ActiveTab.HOME_PRAYERS,
    val selectedCity: CityLocation = PrayerTimeCalculator.detectBestDefaultCityForDeviceTimeZone(),
    val availableCities: List<CityLocation> = PrayerTimeCalculator.PredefinedCities,
    val locationSearchQuery: String = "",
    val locationSearchResults: List<CityLocation> = PrayerTimeCalculator.PredefinedCities,
    val isSearchingLocations: Boolean = false,
    val sqliteFallbackCityCount: Int = PrayerTimeCalculator.PredefinedCities.size,
    val locationSourceStatus: String = "Makkah • MWL",
    val dayAndDateBadgeText: String = "Friday, 30 Oct",
    val hijriDateText: String = "",
    val gregorianDateText: String = "",
    val currentTimeFormatted: String = "03:36 PM",
    val currentClockSeconds: Int = 42,
    val sunriseTimeFormatted: String = "06:12 AM",
    val islamicMidnightFormatted: String = "11:28 PM",
    val prayers: List<PrayerItemUiModel> = emptyList(),
    val solarWarnings: List<SolarWarningItemUiModel> = emptyList(),
    val heroSolarBadgeText: String = "Shuruq 06:12 AM",
    val featuredPrayer: PrayerItemUiModel? = null,
    val isFeaturedPrayerActiveWindow: Boolean = true,
    val isJamaahTimePassed: Boolean = false,
    val isAllTodayPrayersCompleted: Boolean = false,
    val isIshaMissedAfterMidnight: Boolean = false,
    val isUrgentEndOfWindow: Boolean = false,
    val nextPrayerCountdownMode: NextPrayerCountdownMode = NextPrayerCountdownMode.NEXT_ADHAN,
    val heroHeaderStatusLabel: String = "CURRENT PRAYER",
    val jamaahStatusBadgeText: String = "24 min until Jama'ah",
    val heroJamaahPillText: String = "Jama'ah 04:00 PM",
    val heroLeftTimeLabel: String = "ADHAN TIME",
    val heroLeftTimeValue: String = "03:45 PM",
    val heroCountdownSubtitleText: String = "Next prayer in 24m 00s",
    val primaryRightTimerText: String = "Next prayer in 24m 00s",
    val progressLeftLabelText: String = "Time remaining until Asr",
    val progressRightLabelText: String = "35% elapsed",
    val lockScreenStageTimeText: String = "Starts at 03:39 PM",
    val elapsedSinceJamaahFormatted: String = "0m 00s",
    val prayerWindowEndTimeFormatted: String = "05:56 PM",
    val minutesElapsedSinceJamaah: Int = 0,
    val minutesRemainingUntilPrayerEnds: Int = 60,
    val minutesUntilNextPrayer: Int = 9,
    val minutesUntilJamaah: Int = 24,
    val snoozedExtraMinutes: Int = 0,
    val preAdhanAlertMinutes: Int = 5,
    val preJamaahAlertMinutes: Int = 15,
    val nagIntervalMinutes: Int = 10,
    val urgentEndWindowMinutes: Int = 15,
    val isSnoozeEnabled: Boolean = false,
    val notificationProgressFraction: Float = 0.35f,
    val adhanCheckpointFraction: Float = 0.30f,
    val jamaahCheckpointFraction: Float = 0.65f,
    val lockScreenBlinkItems: List<String> = emptyList(),
    val alarmRuntimeState: AlarmLoopRuntimeState = AlarmLoopRuntimeState(),
    val athkaarList: List<AthkaarHabitUiModel> = emptyList(),
    val weeklyGrid: List<DayContributionCell> = emptyList(),
    val todayPrayersCompleted: Int = 0,
    val todayQadaCount: Int = 0,
    val todayAthkaarCompleted: Int = 1,
    val todayGoalFraction: Float = 0.125f,
    val currentStreakDays: Int = 12,
    val jamaahRatePercent: Int = 92,
    val consistencyPercent: Int = 94,
    val isFridayActiveSheet: Boolean = false,
    val prayerSettingsMap: Map<String, PrayerSettingEntity> = emptyMap(),
    val dhuhrJamaahOffsetMinutes: Int = 15,
    val jumuahJamaahOffsetMinutes: Int = 30,
    val jumuahUseFixedTime: Boolean = false,
    val jumuahFixedTimeMinutes: Int = 795,
    val editingJamaahPrayer: PrayerItemUiModel? = null,
    val editingInitialTab: String = "JAMAAH",
    val statusBannerMessage: String? = null,
    val hijriDayOffset: Int = 0,
    val autoJamaahWindowMinutes: Int = 20,
    val currentClockMinutesNow: Int = 0,
    val totalQazaBacklogCount: Int = 0,
    val autoDetectedQazaCount: Int = 0,
    val manualQazaBacklogCount: Int = 0,
    val pendingQazaPrayerNames: List<String> = emptyList(),
    val autoSilenceDuringJamaah: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM_AUTO,
    val heroCardStyle: HeroCardStyle = HeroCardStyle.WAVE_CARD,
    val displayScaleMode: DisplayScaleMode = DisplayScaleMode.ADAPTIVE_CAPPED,
    val isPreferencesLoaded: Boolean = false,
    val showOnboarding: Boolean = false,
    val calculationConfig: PrayerCalculationConfig = PrayerCalculationConfig(),
    val analyticsStartDateIso: String? = null,
    val ignorePriorAnalyticsDays: Boolean = false,
    val isResolvingGps: Boolean = false,
    val isDeviceLocationEnabled: Boolean = true,
    val dynamicLauncherIconEnabled: Boolean = true,
    val activeIconPrayerSlot: PrayerIconSlot = PrayerIconSlot.DEFAULT,
    val hasCompletedColdStartIntro: Boolean = false,
    val heroCountdownBlinkItems: List<String> = emptyList(),
    val terminologyMode: TerminologyMode = TerminologyMode.AUTO,
    val terms: IslamicTerms = IslamicTerms.International,
    val autoUpdateCheckEnabled: Boolean = true,
    val lastUpdateCheckEpochMs: Long = 0L,
    val updateCheckState: UpdateCheckUiState = UpdateCheckUiState.Idle,
    val pendingUpdateDialogInfo: AppUpdateInfo? = null,
    val appUpdateDownloadState: AppUpdateDownloadState = AppUpdateDownloadState.Idle,
    val nextPrayerEvent: NextPrayerEventSnapshot? = null,
    val afterPrayedNotificationMode: AfterPrayedNotificationMode = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST,
    val liveCountdownContext: LiveCountdownContext = LiveCountdownContext(),
    val nextBoundaryEpochMs: Long = 0L
)

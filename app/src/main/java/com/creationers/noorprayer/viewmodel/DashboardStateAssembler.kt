package com.creationers.noorprayer.viewmodel

import com.creationers.noorprayer.data.AlarmLoopRuntimeState
import com.creationers.noorprayer.data.AthkaarLogEntity
import com.creationers.noorprayer.data.LocalCityEntity
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.data.PrayerRecordEntity
import com.creationers.noorprayer.data.PrayerSettingEntity
import com.creationers.noorprayer.data.UserPreferencesEntity
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.AppUpdateDownloadState
import com.creationers.noorprayer.domain.AppUpdateInfo
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.IslamicTerminologyResolver
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.domain.TerminologyMode
import com.creationers.noorprayer.domain.UpdateCheckUiState
import com.creationers.noorprayer.domain.usecase.AthkaarUseCase
import com.creationers.noorprayer.domain.usecase.ComputeAnalyticsUseCase
import com.creationers.noorprayer.domain.usecase.ResolveActivePrayerWindowUseCase
import com.creationers.noorprayer.ui.theme.AppThemeMode
import com.creationers.noorprayer.ui.theme.DisplayScaleMode
import com.creationers.noorprayer.ui.theme.HeroCardStyle
import java.util.Calendar
import java.util.Locale

internal data class DashboardControlState(
    val displayMode: AppDisplayMode = AppDisplayMode.INTERACTIVE_SINGLE_SCREEN,
    val activeTab: ActiveTab = ActiveTab.HOME_PRAYERS,
    val city: CityLocation = PrayerTimeCalculator.PredefinedCities.first(),
    val locationSourceStatus: String = "",
    val snoozedMinutes: Int = 0,
    val countdownMode: NextPrayerCountdownMode = NextPrayerCountdownMode.NEXT_ADHAN,
    val editingPrayer: PrayerItemUiModel? = null,
    val editingInitialTab: String = "JAMAAH",
    val bannerMessage: String? = null,
    val boundaryRevision: Long = 0L,
    val alarmRuntime: AlarmLoopRuntimeState = AlarmLoopRuntimeState(),
    val userPrefs: UserPreferencesEntity? = null,
    val sqlCities: List<LocalCityEntity> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<CityLocation> = PrayerTimeCalculator.PredefinedCities,
    val isSearching: Boolean = false,
    val preferencesLoaded: Boolean = false,
    val forceShowOnboarding: Boolean = false,
    val isResolvingGps: Boolean = false,
    val hasCompletedColdStartIntro: Boolean = false,
    val updateCheckState: UpdateCheckUiState = UpdateCheckUiState.Idle,
    val pendingUpdateDialogInfo: AppUpdateInfo? = null,
    val appUpdateDownloadState: AppUpdateDownloadState = AppUpdateDownloadState.Idle
)

internal data class DashboardAssemblyResult(
    val uiState: PrayerDashboardUiState,
    val effectiveDateIso: String,
    val calcConfig: PrayerCalculationConfig,
    val newlyExpiredQazaPrayerIds: List<String>,
    val needsAthkaarReset: Boolean
)

/**
 * Pure assembler that combines the 4 domain use-cases and ViewModel control state into
 * [PrayerDashboardUiState] without holding coroutines or mutating repositories.
 */
internal class DashboardStateAssembler(
    private val resolveWindowUseCase: ResolveActivePrayerWindowUseCase,
    private val computeAnalyticsUseCase: ComputeAnalyticsUseCase,
    private val athkaarUseCase: AthkaarUseCase
) {
    fun assemble(
        ctrl: DashboardControlState,
        settingsList: List<PrayerSettingEntity>,
        allPrayerRecords: List<PrayerRecordEntity>,
        allAthkaar: List<AthkaarLogEntity>,
        canScheduleExactAlarms: Boolean,
        isDeviceLocationEnabled: Boolean
    ): DashboardAssemblyResult {
        val calcConfig = ctrl.alarmRuntime.toCalculationConfig()
        val cityTz = PrayerTimeCalculator.getTimeZoneForCity(ctrl.city)
        val nowCal = Calendar.getInstance(cityTz)
        val terminologyMode = TerminologyMode.fromStoredName(ctrl.alarmRuntime.terminologyMode)
        val terms = IslamicTerminologyResolver.resolve(terminologyMode, ctrl.city)
        val afterPrayedMode = AfterPrayedNotificationMode.fromStoredName(ctrl.alarmRuntime.afterPrayedNotificationMode)
        val preAdhanThresholdMin = ctrl.userPrefs?.preAdhanAlertMinutes ?: 5
        val preJamaahThresholdMin = ctrl.userPrefs?.preJamaahAlertMinutes ?: 15
        val nagRepeatMin = ctrl.userPrefs?.nagIntervalMinutes ?: 10
        val urgentThresholdMin = ctrl.userPrefs?.urgentEndWindowMinutes ?: 15

        val resolved = resolveWindowUseCase.resolve(
            city = ctrl.city,
            calcConfig = calcConfig,
            nowCal = nowCal,
            settingsList = settingsList,
            allPrayerRecords = allPrayerRecords,
            terms = terms,
            firstLaunchEpochMs = ctrl.userPrefs?.firstLaunchEpochMs?.takeIf { it > 0L } ?: System.currentTimeMillis(),
            hijriDayOffset = ctrl.alarmRuntime.hijriDayOffset,
            urgentEndWindowMinutes = urgentThresholdMin,
            preJamaahAlertMinutes = preJamaahThresholdMin,
            afterPrayedMode = afterPrayedMode,
            dismissedEventKey = ctrl.alarmRuntime.dismissedPrayerKey,
            snoozeUntilEpochMs = ctrl.alarmRuntime.snoozeUntilEpochMs
        )

        val needsAthkaarReset = athkaarUseCase.needsDailyReset(
            lastAthkaarDateIso = ctrl.alarmRuntime.lastAthkaarDateIso,
            effectiveDateIso = resolved.effectiveDateIso
        )
        val athkaarModels = athkaarUseCase.buildDailyAthkaarModels(resolved.effectiveDateIso, allAthkaar, terms)
        val todayAthkaarDone = athkaarModels.count { it.isCompleted }

        val analytics = computeAnalyticsUseCase.execute(
            activeSheetCal = resolved.activeSheetCal,
            cityTimeZone = resolved.cityTimeZone,
            effectiveDateIso = resolved.effectiveDateIso,
            todayPrayers = resolved.prayers,
            todayAthkaarDone = todayAthkaarDone,
            allPrayerRecords = allPrayerRecords,
            allAthkaar = allAthkaar,
            terms = terms,
            ignorePriorDays = ctrl.alarmRuntime.ignorePriorAnalyticsDays,
            analyticsStartDateIso = ctrl.alarmRuntime.analyticsStartDateIso,
            manualQazaBacklogCount = ctrl.alarmRuntime.manualQazaBacklogCount,
            isIshaMissedAfterMidnight = resolved.isIshaMissedAfterMidnight
        )

        val settingsMap = settingsList.associateBy { it.prayerId }
        val citiesList = (if (ctrl.sqlCities.isNotEmpty()) {
            ctrl.sqlCities.map { e ->
                CityLocation(e.cityId, e.cityName, e.countryName, e.latitude, e.longitude, e.timeZoneOffsetHours)
            }
        } else {
            PrayerTimeCalculator.PredefinedCities
        }).sortedBy { it.name.lowercase(Locale.US) }

        val live = resolved.initialLiveCountdown
        val uiState = PrayerDashboardUiState(
            displayMode = ctrl.displayMode,
            activeTab = ctrl.activeTab,
            selectedCity = ctrl.city,
            availableCities = citiesList,
            locationSearchQuery = ctrl.searchQuery,
            locationSearchResults = if (ctrl.searchQuery.isBlank()) citiesList else ctrl.searchResults,
            isSearchingLocations = ctrl.isSearching,
            sqliteFallbackCityCount = citiesList.size,
            locationSourceStatus = ctrl.locationSourceStatus,
            dayAndDateBadgeText = resolved.dynamicDayBadgeText,
            hijriDateText = resolved.hijriDateText,
            gregorianDateText = resolved.gregorianDateText,
            currentTimeFormatted = live.currentTimeFormatted,
            currentClockSeconds = live.currentClockSeconds,
            sunriseTimeFormatted = resolved.sunriseTimeFormatted,
            islamicMidnightFormatted = resolved.islamicMidnightFormatted,
            prayers = resolved.prayers,
            solarWarnings = resolved.solarWarnings,
            heroSolarBadgeText = resolved.heroSolarBadgeText,
            featuredPrayer = resolved.featuredPrayer,
            isFeaturedPrayerActiveWindow = resolved.isFeaturedPrayerActiveWindow,
            isJamaahTimePassed = live.isJamaahTimePassed,
            isAllTodayPrayersCompleted = resolved.isAllTodayPrayersCompleted,
            isIshaMissedAfterMidnight = resolved.isIshaMissedAfterMidnight,
            isUrgentEndOfWindow = live.isUrgentEndOfWindow,
            nextPrayerCountdownMode = ctrl.countdownMode,
            heroHeaderStatusLabel = resolved.heroHeaderStatusLabel,
            jamaahStatusBadgeText = live.jamaahStatusBadgeText,
            heroJamaahPillText = resolved.heroJamaahPillText,
            heroLeftTimeLabel = live.heroLeftTimeLabel,
            heroLeftTimeValue = live.heroLeftTimeValue,
            heroCountdownSubtitleText = live.heroCountdownSubtitleText,
            primaryRightTimerText = live.primaryRightTimerText,
            progressLeftLabelText = live.progressLeftLabelText,
            progressRightLabelText = live.progressRightLabelText,
            lockScreenStageTimeText = resolved.lockScreenStageTimeText,
            elapsedSinceJamaahFormatted = live.elapsedSinceJamaahFormatted,
            prayerWindowEndTimeFormatted = resolved.prayerWindowEndTimeFormatted,
            minutesElapsedSinceJamaah = live.minutesElapsedSinceJamaah,
            minutesRemainingUntilPrayerEnds = live.minutesRemainingUntilPrayerEnds,
            minutesUntilNextPrayer = live.minutesUntilNextPrayer,
            minutesUntilJamaah = live.minutesUntilJamaah,
            snoozedExtraMinutes = ctrl.snoozedMinutes + ctrl.alarmRuntime.snoozedExtraMinutes,
            preAdhanAlertMinutes = preAdhanThresholdMin,
            preJamaahAlertMinutes = preJamaahThresholdMin,
            nagIntervalMinutes = nagRepeatMin,
            urgentEndWindowMinutes = urgentThresholdMin,
            isSnoozeEnabled = live.isSnoozeEnabled,
            notificationProgressFraction = live.notificationProgressFraction,
            adhanCheckpointFraction = resolved.adhanCheckpointFraction,
            jamaahCheckpointFraction = resolved.jamaahCheckpointFraction,
            lockScreenBlinkItems = live.lockScreenBlinkItems,
            alarmRuntimeState = ctrl.alarmRuntime,
            athkaarList = athkaarModels,
            weeklyGrid = analytics.weeklyGrid,
            todayPrayersCompleted = resolved.todayPrayersCompleted,
            todayQadaCount = resolved.todayQadaCount,
            todayAthkaarCompleted = todayAthkaarDone,
            todayGoalFraction = analytics.todayGoalFraction,
            currentStreakDays = analytics.currentStreakDays,
            jamaahRatePercent = analytics.jamaahRatePercent,
            consistencyPercent = analytics.consistencyPercent,
            isFridayActiveSheet = resolved.isFridayActiveSheet,
            prayerSettingsMap = settingsMap,
            dhuhrJamaahOffsetMinutes = settingsMap["DHUHR"]?.jamaahOffsetMinutes ?: 15,
            jumuahJamaahOffsetMinutes = settingsMap["JUMUAH"]?.jamaahOffsetMinutes ?: 30,
            jumuahUseFixedTime = settingsMap["JUMUAH"]?.useFixedTime ?: false,
            jumuahFixedTimeMinutes = settingsMap["JUMUAH"]?.fixedTimeMinutes ?: (13 * 60 + 15),
            editingJamaahPrayer = ctrl.editingPrayer,
            editingInitialTab = ctrl.editingInitialTab,
            statusBannerMessage = ctrl.bannerMessage,
            hijriDayOffset = ctrl.alarmRuntime.hijriDayOffset,
            autoJamaahWindowMinutes = ctrl.alarmRuntime.autoJamaahWindowMinutes,
            currentClockMinutesNow = resolved.effectiveNowMinutes,
            totalQazaBacklogCount = analytics.totalQazaBacklogCount,
            autoDetectedQazaCount = analytics.autoDetectedQazaCount,
            manualQazaBacklogCount = analytics.manualQazaBacklogCount,
            pendingQazaPrayerNames = analytics.pendingQazaPrayerNames,
            autoSilenceDuringJamaah = ctrl.alarmRuntime.autoSilenceDuringJamaah,
            canScheduleExactAlarms = canScheduleExactAlarms,
            themeMode = AppThemeMode.fromStoredName(ctrl.alarmRuntime.themeMode),
            heroCardStyle = HeroCardStyle.fromStoredName(ctrl.alarmRuntime.heroCardStyle),
            displayScaleMode = DisplayScaleMode.fromStoredName(ctrl.alarmRuntime.displayScaleMode),
            isPreferencesLoaded = ctrl.preferencesLoaded,
            showOnboarding = ctrl.preferencesLoaded && (!ctrl.alarmRuntime.hasCompletedOnboarding || ctrl.forceShowOnboarding),
            calculationConfig = calcConfig,
            analyticsStartDateIso = ctrl.alarmRuntime.analyticsStartDateIso,
            ignorePriorAnalyticsDays = ctrl.alarmRuntime.ignorePriorAnalyticsDays,
            isResolvingGps = ctrl.isResolvingGps,
            isDeviceLocationEnabled = isDeviceLocationEnabled,
            dynamicLauncherIconEnabled = ctrl.alarmRuntime.dynamicLauncherIconEnabled,
            activeIconPrayerSlot = resolved.activeIconPrayerSlot,
            hasCompletedColdStartIntro = ctrl.hasCompletedColdStartIntro,
            heroCountdownBlinkItems = live.heroCountdownBlinkItems,
            terminologyMode = terminologyMode,
            terms = terms,
            autoUpdateCheckEnabled = ctrl.alarmRuntime.autoUpdateCheckEnabled,
            lastUpdateCheckEpochMs = ctrl.alarmRuntime.lastUpdateCheckEpochMs,
            updateCheckState = ctrl.updateCheckState,
            pendingUpdateDialogInfo = ctrl.pendingUpdateDialogInfo,
            appUpdateDownloadState = ctrl.appUpdateDownloadState,
            nextPrayerEvent = resolved.nextPrayerEvent,
            afterPrayedNotificationMode = afterPrayedMode,
            liveCountdownContext = resolved.liveCountdownContext,
            nextBoundaryEpochMs = resolved.nextBoundaryEpochMs
        )

        return DashboardAssemblyResult(
            uiState = uiState,
            effectiveDateIso = resolved.effectiveDateIso,
            calcConfig = calcConfig,
            newlyExpiredQazaPrayerIds = resolved.newlyExpiredQazaPrayerIds,
            needsAthkaarReset = needsAthkaarReset
        )
    }
}

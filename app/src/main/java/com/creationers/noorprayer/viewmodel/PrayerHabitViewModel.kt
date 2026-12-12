package com.creationers.noorprayer.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.creationers.noorprayer.data.AthkaarHabitUiModel
import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.data.PrayerRepository
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.AppUpdateInfo
import com.creationers.noorprayer.domain.BackupRestorePreview
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.LauncherIconManager
import com.creationers.noorprayer.domain.LocationResolutionManager
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.domain.TerminologyMode
import com.creationers.noorprayer.domain.usecase.AthkaarUseCase
import com.creationers.noorprayer.domain.usecase.ComputeAnalyticsUseCase
import com.creationers.noorprayer.domain.usecase.PrayerCatchUpUseCase
import com.creationers.noorprayer.domain.usecase.ResolveActivePrayerWindowUseCase
import com.creationers.noorprayer.notification.ExactPrayerAlarmScheduler
import com.creationers.noorprayer.ui.theme.AppThemeMode
import com.creationers.noorprayer.ui.theme.DisplayScaleMode
import com.creationers.noorprayer.ui.theme.HeroCardStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Collections

class PrayerHabitViewModel(
    private val repository: PrayerRepository,
    private val alarmDataStore: PrayerAlarmDataStore,
    private val alarmScheduler: ExactPrayerAlarmScheduler,
    private val locationManager: LocationResolutionManager,
    private val resolveWindowUseCase: ResolveActivePrayerWindowUseCase = ResolveActivePrayerWindowUseCase(),
    private val computeAnalyticsUseCase: ComputeAnalyticsUseCase = ComputeAnalyticsUseCase(),
    private val prayerCatchUpUseCase: PrayerCatchUpUseCase = PrayerCatchUpUseCase(),
    private val athkaarUseCase: AthkaarUseCase = AthkaarUseCase()
) : ViewModel() {

    private val defaultInitialCity = PrayerTimeCalculator.detectBestDefaultCityForDeviceTimeZone()

    private val _displayMode = MutableStateFlow(AppDisplayMode.INTERACTIVE_SINGLE_SCREEN)
    private val _activeTab = MutableStateFlow(ActiveTab.HOME_PRAYERS)
    private val _nextCountdownMode = MutableStateFlow(NextPrayerCountdownMode.NEXT_ADHAN)
    private val _snoozedExtraMinutes = MutableStateFlow(0)
    private val _editingJamaahPrayer = MutableStateFlow<PrayerItemUiModel?>(null)
    private val _editingInitialTab = MutableStateFlow("JAMAAH")
    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    private val _boundaryRevision = MutableStateFlow(0L)
    private val _preferencesLoaded = MutableStateFlow(false)
    private val _forceShowOnboarding = MutableStateFlow(false)
    private val _hasCompletedColdStartIntro = MutableStateFlow(false)

    private var bannerJob: Job? = null

    @Volatile private var currentCalculationConfig: PrayerCalculationConfig = PrayerCalculationConfig()
    @Volatile private var currentEffectiveDateIso: String =
        resolveWindowUseCase.computeEffectiveDateIso(defaultInitialCity, currentCalculationConfig)
    @Volatile private var lastFiredLiveMilestoneKey: String = ""
    @Volatile private var lastInitializedAthkaarDateIso: String = ""
    private val processedQazaRolloverKeys = Collections.synchronizedSet(mutableSetOf<String>())

    private val assembler = DashboardStateAssembler(resolveWindowUseCase, computeAnalyticsUseCase, athkaarUseCase)

    private val updateCoordinator = AppUpdateCoordinator(
        scope = viewModelScope,
        appContext = alarmScheduler.appContext,
        alarmDataStore = alarmDataStore,
        onBannerMessage = ::showTransientBanner
    )

    private val locationCoordinator = PrayerLocationCoordinator(
        scope = viewModelScope,
        repository = repository,
        alarmDataStore = alarmDataStore,
        locationManager = locationManager,
        defaultCity = defaultInitialCity,
        getCalcConfig = { currentCalculationConfig },
        getAvailableCities = { dashboardState.value.availableCities },
        onCityActivated = { city ->
            currentEffectiveDateIso = resolveWindowUseCase.computeEffectiveDateIso(city, currentCalculationConfig)
            armDailyExactAlarmsForCity(city)
        },
        onBannerMessage = ::showTransientBanner
    )

    private val preferencesCoordinator = PrayerPreferencesCoordinator(
        scope = viewModelScope,
        repository = repository,
        alarmDataStore = alarmDataStore,
        alarmScheduler = alarmScheduler,
        getSelectedCity = { locationCoordinator.selectedCity.value },
        onArmAlarms = { city, postIfNeeded -> armDailyExactAlarmsForCity(city, postIfNeeded) },
        onBannerMessage = ::showTransientBanner
    )

    private val logCoordinator = PrayerLogCoordinator(
        scope = viewModelScope,
        repository = repository,
        alarmDataStore = alarmDataStore,
        alarmScheduler = alarmScheduler,
        athkaarUseCase = athkaarUseCase,
        getDashboardState = { dashboardState.value },
        getSelectedCity = { locationCoordinator.selectedCity.value },
        getEffectiveDateIso = { currentEffectiveDateIso },
        onClearLocalSnooze = { _snoozedExtraMinutes.value = 0 },
        onDismissEditor = { _editingJamaahPrayer.value = null },
        onArmAlarms = { city, postIfNeeded -> armDailyExactAlarmsForCity(city, postIfNeeded) },
        onBannerMessage = ::showTransientBanner
    )

    private val backupCoordinator = BackupRestoreCoordinator(
        scope = viewModelScope,
        appContext = alarmScheduler.appContext,
        repository = repository,
        alarmDataStore = alarmDataStore,
        getActiveCity = { locationCoordinator.selectedCity.value },
        onRestoreApplied = { restoredCity, restoredIsGps, restoredConfig ->
            currentCalculationConfig = restoredConfig
            locationCoordinator.applyInitialCity(restoredCity, restoredIsGps, restoredConfig.method.shortCode)
            currentEffectiveDateIso = resolveWindowUseCase.computeEffectiveDateIso(restoredCity, restoredConfig)
            processedQazaRolloverKeys.clear()
            _snoozedExtraMinutes.value = 0
            _forceShowOnboarding.value = false
            _boundaryRevision.value += 1L
            armDailyExactAlarmsForCity(restoredCity, postActiveWindowNotificationIfNeeded = true)
        },
        onBannerMessage = ::showTransientBanner
    )

    val pendingRestorePreview: StateFlow<BackupRestorePreview?> = backupCoordinator.pendingRestorePreview
    val isBackupBusy: StateFlow<Boolean> = backupCoordinator.isBusy

    private val baseControlFlow = combine(
        _displayMode,
        _activeTab,
        locationCoordinator.selectedCity,
        locationCoordinator.locationSourceStatus,
        _snoozedExtraMinutes
    ) { mode, tab, city, locStatus, snooze ->
        DashboardControlState(mode, tab, city, locStatus, snooze)
    }.combine(_nextCountdownMode) { c, v -> c.copy(countdownMode = v) }
        .combine(_editingJamaahPrayer) { c, v -> c.copy(editingPrayer = v) }
        .combine(_editingInitialTab) { c, v -> c.copy(editingInitialTab = v) }
        .combine(_statusBannerMessage) { c, v -> c.copy(bannerMessage = v) }
        .combine(_boundaryRevision) { c, v -> c.copy(boundaryRevision = v) }
        .combine(alarmDataStore.runtimeStateFlow) { c, v -> c.copy(alarmRuntime = v) }
        .combine(repository.userPreferences) { c, v -> c.copy(userPrefs = v) }
        .combine(repository.localCities) { c, v -> c.copy(sqlCities = v) }
        .combine(locationCoordinator.locationSearchQuery) { c, v -> c.copy(searchQuery = v) }
        .combine(locationCoordinator.locationSearchResults) { c, v -> c.copy(searchResults = v) }
        .combine(locationCoordinator.isSearchingLocations) { c, v -> c.copy(isSearching = v) }
        .combine(_preferencesLoaded) { c, v -> c.copy(preferencesLoaded = v) }
        .combine(_forceShowOnboarding) { c, v -> c.copy(forceShowOnboarding = v) }
        .combine(locationCoordinator.isResolvingGps) { c, v -> c.copy(isResolvingGps = v) }
        .combine(_hasCompletedColdStartIntro) { c, v -> c.copy(hasCompletedColdStartIntro = v) }
        .combine(updateCoordinator.updateCheckState) { c, v -> c.copy(updateCheckState = v) }
        .combine(updateCoordinator.pendingUpdateDialogInfo) { c, v -> c.copy(pendingUpdateDialogInfo = v) }
        .combine(updateCoordinator.appUpdateDownloadState) { c, v -> c.copy(appUpdateDownloadState = v) }

    /**
     * Heavy dashboard state — emits ONLY when prayer logs, settings, location, Athkaar,
     * UI controls, or an exact prayer/Makruh/midnight boundary changes (zero 1-second emissions).
     */
    val dashboardState: StateFlow<PrayerDashboardUiState> = combine(
        baseControlFlow,
        repository.allPrayerSettings,
        repository.allPrayerRecords,
        repository.allAthkaarLogs
    ) { ctrl, settingsList, allPrayerRecords, allAthkaar ->
        val result = assembler.assemble(
            ctrl = ctrl,
            settingsList = settingsList,
            allPrayerRecords = allPrayerRecords,
            allAthkaar = allAthkaar,
            canScheduleExactAlarms = alarmScheduler.canScheduleExactAlarms(),
            isDeviceLocationEnabled = locationCoordinator.isDeviceLocationEnabled()
        )
        currentCalculationConfig = result.calcConfig
        currentEffectiveDateIso = result.effectiveDateIso
        handleAssemblySideEffects(ctrl.city, result)
        result.uiState
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PrayerDashboardUiState()
    )

    /**
     * Lightweight 1 Hz live countdown state — ticks ONLY while Hero Timer or Lock Preview
     * is actively subscribed, leaving prayer list, Makruh card, Athkaar, and Analytics untouched.
     */
    val liveCountdownState: StateFlow<LiveCountdownUiState> = combine(
        dashboardState.map { it.liveCountdownContext }.distinctUntilChanged(),
        flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(1_000L)
            }
        }
    ) { context, nowMs ->
        resolveWindowUseCase.computeLiveCountdown(context, nowMs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LiveCountdownUiState()
    )

    init {
        viewModelScope.launch { initializeSavedLocationAndAlarms() }
        // Boundary-driven watcher: sleeps directly until the next astronomical or stage boundary.
        viewModelScope.launch {
            dashboardState
                .map { it.nextBoundaryEpochMs }
                .distinctUntilChanged()
                .collectLatest { boundaryEpochMs ->
                    if (boundaryEpochMs <= 0L) return@collectLatest
                    val waitMs = (boundaryEpochMs - System.currentTimeMillis()).coerceAtLeast(1_000L)
                    delay(waitMs)
                    _boundaryRevision.value += 1L
                    checkAndFireLiveMinuteMilestone()
                }
        }
    }

    private suspend fun initializeSavedLocationAndAlarms() {
        val initialRuntime = alarmDataStore.runtimeStateFlow.first()
        currentCalculationConfig = initialRuntime.toCalculationConfig()
        val savedSnapshot = alarmDataStore.getSavedCitySnapshot()
        repository.ensureInitialized(currentEffectiveDateIso)
        val savedCityPair = savedSnapshot ?: repository.getSavedSelectedCity()
        val activeCity = if (savedCityPair != null) {
            val (savedCity, isGps) = savedCityPair
            locationCoordinator.applyInitialCity(savedCity, isGps, currentCalculationConfig.method.shortCode)
            repository.updateSelectedLocation(savedCity, isGps = isGps)
            alarmDataStore.saveSelectedCitySnapshot(savedCity, isGps = isGps)
            savedCity
        } else {
            locationCoordinator.selectedCity.value
        }
        currentEffectiveDateIso = resolveWindowUseCase.computeEffectiveDateIso(activeCity, currentCalculationConfig)
        repository.ensureDailyAthkaarInitialized(currentEffectiveDateIso)
        _preferencesLoaded.value = true
        armDailyExactAlarmsForCity(activeCity, postActiveWindowNotificationIfNeeded = initialRuntime.hasCompletedOnboarding)
        checkForAppUpdates(force = false)
    }

    private fun handleAssemblySideEffects(city: CityLocation, result: DashboardAssemblyResult) {
        result.newlyExpiredQazaPrayerIds.forEach { expiredId ->
            val qazaKey = "${result.effectiveDateIso}_$expiredId"
            if (processedQazaRolloverKeys.add(qazaKey)) {
                viewModelScope.launch {
                    repository.markPrayerAsMissedQada(result.effectiveDateIso, expiredId)
                    alarmScheduler.syncAndArmAllDailyAlarms(city, postActiveWindowNotificationIfNeeded = true, chimeOnPost = true)
                }
            }
        }
        if (result.needsAthkaarReset && lastInitializedAthkaarDateIso != result.effectiveDateIso) {
            lastInitializedAthkaarDateIso = result.effectiveDateIso
            viewModelScope.launch {
                repository.ensureDailyAthkaarInitialized(result.effectiveDateIso)
                alarmDataStore.setLastAthkaarDateIso(result.effectiveDateIso)
            }
        }
    }

    private fun armDailyExactAlarmsForCity(city: CityLocation, postActiveWindowNotificationIfNeeded: Boolean = false) {
        viewModelScope.launch {
            currentEffectiveDateIso = resolveWindowUseCase.computeEffectiveDateIso(city, currentCalculationConfig)
            alarmScheduler.syncAndArmAllDailyAlarms(city, postActiveWindowNotificationIfNeeded)
        }
    }

    private fun checkAndFireLiveMinuteMilestone() {
        val state = dashboardState.value
        val nextEvent = state.nextPrayerEvent ?: return
        if (state.alarmRuntimeState.snoozeUntilEpochMs > System.currentTimeMillis() + 1_000L) return
        val observedKey = nextEvent.eventKey
        if (lastFiredLiveMilestoneKey.isEmpty()) {
            lastFiredLiveMilestoneKey = observedKey
            return
        }
        if (lastFiredLiveMilestoneKey != observedKey && nextEvent.shouldShowNotification) {
            lastFiredLiveMilestoneKey = observedKey
            viewModelScope.launch {
                alarmScheduler.syncAndArmAllDailyAlarms(state.selectedCity, postActiveWindowNotificationIfNeeded = true, chimeOnPost = true)
            }
        }
    }

    // --- Navigation, Location & Onboarding Actions ---

    fun setDisplayMode(mode: AppDisplayMode) { _displayMode.value = mode }
    fun selectTab(tab: ActiveTab) { _activeTab.value = tab }
    fun reopenOnboarding() { _forceShowOnboarding.value = true }
    fun markColdStartIntroCompleted() { _hasCompletedColdStartIntro.value = true }
    fun openJamaahEditor(prayer: PrayerItemUiModel, initialTab: String = "JAMAAH") {
        _editingInitialTab.value = initialTab
        _editingJamaahPrayer.value = prayer
    }
    fun dismissJamaahEditor() { _editingJamaahPrayer.value = null }

    fun isDeviceLocationEnabled(): Boolean = locationCoordinator.isDeviceLocationEnabled()
    fun markPendingGpsAfterLocationSettings() = locationCoordinator.markPendingGpsAfterLocationSettings()
    fun updateLocationSearchQuery(query: String) = locationCoordinator.updateLocationSearchQuery(query)
    fun selectCity(city: CityLocation) = locationCoordinator.selectCity(city)
    fun requestGpsOrSqliteFallback() = locationCoordinator.requestGpsOrSqliteFallback()
    fun addAndSelectCustomLocation(townName: String, regionOrCountry: String, latitude: Double, longitude: Double) =
        locationCoordinator.addAndSelectCustomLocation(townName, regionOrCountry, latitude, longitude)

    fun syncAndArmNotificationsNow() =
        armDailyExactAlarmsForCity(locationCoordinator.selectedCity.value, postActiveWindowNotificationIfNeeded = true)

    fun refreshPermissionsAndResyncAlarms() {
        _boundaryRevision.value += 1L
        if (locationCoordinator.consumePendingGpsIfEnabled()) return
        armDailyExactAlarmsForCity(locationCoordinator.selectedCity.value, postActiveWindowNotificationIfNeeded = false)
    }

    fun toggleNextPrayerCountdownMode() {
        val nextMode = if (_nextCountdownMode.value == NextPrayerCountdownMode.NEXT_ADHAN) {
            NextPrayerCountdownMode.NEXT_JAMAAH
        } else {
            NextPrayerCountdownMode.NEXT_ADHAN
        }
        _nextCountdownMode.value = nextMode
        showTransientBanner(
            if (nextMode == NextPrayerCountdownMode.NEXT_JAMAAH) "Countdown set to Next Jama'ah time"
            else "Countdown set to Next Prayer (Adhan) time"
        )
    }

    fun completeOnboarding(
        catchUpDateIso: String?,
        catchUpChoices: Map<String, OnboardingCatchUpChoice>,
        ignorePriorDays: Boolean
    ) {
        viewModelScope.launch {
            val city = locationCoordinator.selectedCity.value
            val activeIso = resolveWindowUseCase.computeEffectiveDateIso(city, currentCalculationConfig)
            currentEffectiveDateIso = activeIso
            val records = prayerCatchUpUseCase.buildCatchUpRecords(catchUpDateIso, catchUpChoices, System.currentTimeMillis())
            if (records.isNotEmpty()) repository.upsertCatchUpPrayerRecords(records)
            val startIso = prayerCatchUpUseCase.resolveAnalyticsStartDateIso(activeIso, catchUpDateIso, catchUpChoices)
            alarmDataStore.completeOnboarding(startIso, ignorePriorDays)
            _forceShowOnboarding.value = false
            armDailyExactAlarmsForCity(city, postActiveWindowNotificationIfNeeded = true)
            showTransientBanner("Setup complete · ${city.name} (${currentCalculationConfig.shortSummaryBadge})")
        }
    }

    fun syncLauncherIconOnAppBackground(context: Context) {
        val appCtx = context.applicationContext
        val citySnapshot = locationCoordinator.selectedCity.value
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { LauncherIconManager.syncIcon(appCtx, cityOverride = citySnapshot) }
        }
    }

    // --- Preferences & Settings Actions ---

    fun updateCalculationConfig(config: PrayerCalculationConfig) =
        preferencesCoordinator.updateCalculationConfig(config) { applied ->
            currentCalculationConfig = applied
            locationCoordinator.updateStatusForMethodChange(applied.method.shortCode)
            currentEffectiveDateIso = resolveWindowUseCase.computeEffectiveDateIso(locationCoordinator.selectedCity.value, applied)
        }

    fun updateAnalyticsTrackingPreference(ignorePriorDays: Boolean, startDateIso: String? = null) =
        preferencesCoordinator.updateAnalyticsTrackingPreference(
            ignorePriorDays = ignorePriorDays,
            resolvedStartDateIso = startDateIso ?: dashboardState.value.analyticsStartDateIso ?: currentEffectiveDateIso
        )

    fun updateHijriDayOffset(newOffset: Int) = preferencesCoordinator.updateHijriDayOffset(newOffset)
    fun updateAutoJamaahWindowMinutes(windowMinutes: Int) = preferencesCoordinator.updateAutoJamaahWindowMinutes(windowMinutes)
    fun updateAutoSilenceDuringJamaah(enabled: Boolean) = preferencesCoordinator.updateAutoSilenceDuringJamaah(enabled)
    fun updateThemeMode(mode: AppThemeMode) = preferencesCoordinator.updateThemeMode(mode)
    fun cycleThemeMode() = preferencesCoordinator.updateThemeMode(dashboardState.value.themeMode.nextCycle())
    fun updateDynamicLauncherIconEnabled(enabled: Boolean) = preferencesCoordinator.updateDynamicLauncherIconEnabled(enabled)
    fun updateHeroCardStyle(style: HeroCardStyle) = preferencesCoordinator.updateHeroCardStyle(style)
    fun updateDisplayScaleMode(mode: DisplayScaleMode) = preferencesCoordinator.updateDisplayScaleMode(mode)
    fun updateAfterPrayedNotificationMode(mode: AfterPrayedNotificationMode) = preferencesCoordinator.updateAfterPrayedNotificationMode(mode)
    fun updateTerminologyMode(mode: TerminologyMode) = preferencesCoordinator.updateTerminologyMode(mode)
    fun updateAutoUpdateCheckEnabled(enabled: Boolean) = preferencesCoordinator.updateAutoUpdateCheckEnabled(enabled)

    fun updateNotificationRepeatInterval(
        nagIntervalMinutes: Int,
        urgentEndWindowMinutes: Int = dashboardState.value.urgentEndWindowMinutes,
        preAdhanAlertMinutes: Int = dashboardState.value.preAdhanAlertMinutes,
        preJamaahAlertMinutes: Int = dashboardState.value.preJamaahAlertMinutes
    ) = preferencesCoordinator.updateNotificationRepeatInterval(
        nagIntervalMinutes, urgentEndWindowMinutes, preAdhanAlertMinutes, preJamaahAlertMinutes
    )

    // --- Prayer Logging, Alarms, Athkaar & Updates ---

    fun adjustQazaBacklogCount(delta: Int) = logCoordinator.adjustQazaBacklogCount(delta)
    fun setPrayerJamaahStatus(prayer: PrayerItemUiModel, isInJamaah: Boolean) = logCoordinator.setPrayerJamaahStatus(prayer, isInJamaah)
    fun togglePrayerCompletion(prayer: PrayerItemUiModel, isInJamaahOverride: Boolean? = null) = logCoordinator.togglePrayerCompletion(prayer, isInJamaahOverride)
    fun markFeaturedPrayerAsPrayed(isInJamaahOverride: Boolean? = null) = logCoordinator.markFeaturedPrayerAsPrayed(isInJamaahOverride)
    fun simulateNextPrayerAutoQadaRollover() = logCoordinator.simulateNextPrayerAutoQadaRollover()
    fun snoozeFeaturedPrayerFiveMinutes() = logCoordinator.snoozeFeaturedPrayerFiveMinutes()
    fun dismissActiveNotification() = logCoordinator.dismissActiveNotification()
    fun stepAthkaarCounter(habit: AthkaarHabitUiModel) = logCoordinator.stepAthkaarCounter(habit)
    fun toggleAthkaarCompletion(habit: AthkaarHabitUiModel) = logCoordinator.toggleAthkaarCompletion(habit)

    fun updateHistoricalPrayerRecord(
        dateIso: String, prayerId: String, prayerName: String,
        isPrayed: Boolean, isInJamaah: Boolean, completionStatus: PrayerCompletionStatus
    ) = logCoordinator.updateHistoricalPrayerRecord(dateIso, prayerId, prayerName, isPrayed, isInJamaah, completionStatus)

    fun savePrayerTimeSettings(
        prayerId: String, adhanOffsetMinutes: Int, useFixedAdhanTime: Boolean, fixedAdhanTimeMinutes: Int,
        jamaahOffsetMinutes: Int, useFixedJamaahTime: Boolean, fixedJamaahTimeMinutes: Int
    ) = logCoordinator.savePrayerTimeSettings(
        prayerId, adhanOffsetMinutes, useFixedAdhanTime, fixedAdhanTimeMinutes,
        jamaahOffsetMinutes, useFixedJamaahTime, fixedJamaahTimeMinutes
    )

    fun saveJamaahOffset(prayerId: String, newOffsetMinutes: Int, useFixedTime: Boolean = false, fixedTimeMinutes: Int = 795) =
        logCoordinator.saveJamaahOffset(prayerId, newOffsetMinutes, useFixedTime, fixedTimeMinutes)

    fun checkForAppUpdates(force: Boolean = false) = updateCoordinator.checkForAppUpdates(force)
    fun startAppUpdateDownload(info: AppUpdateInfo) = updateCoordinator.startAppUpdateDownload(info)
    fun cancelAppUpdateDownload() = updateCoordinator.cancelAppUpdateDownload()
    fun dismissUpdateDialogForSession() = updateCoordinator.dismissUpdateDialogForSession()
    fun skipUpdateVersion(tag: String) = updateCoordinator.skipUpdateVersion(tag)

    // --- Offline JSON Backup & Restore ---

    fun exportBackupToUri(uri: Uri) = backupCoordinator.exportBackupToUri(uri)
    fun inspectBackupFromUri(uri: Uri) = backupCoordinator.inspectBackupFromUri(uri)
    fun confirmPendingRestore() = backupCoordinator.confirmPendingRestore()
    fun dismissRestorePreview() = backupCoordinator.dismissRestorePreview()

    fun showTransientBanner(message: String) {
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            _statusBannerMessage.value = message
            delay(3400L)
            if (_statusBannerMessage.value == message) _statusBannerMessage.value = null
        }
    }

    companion object {
        fun buildUpcomingHeroBlinkItems(
            untilPrayerText: String,
            untilAdhanText: String,
            untilJamaahText: String,
            terms: IslamicTerms,
            isJumuah: Boolean = false
        ): List<String> = ResolveActivePrayerWindowUseCase.buildUpcomingHeroBlinkItems(
            untilPrayerText = untilPrayerText,
            untilAdhanText = untilAdhanText,
            untilJamaahText = untilJamaahText,
            terms = terms,
            isJumuah = isJumuah
        )

        fun provideFactory(
            repository: PrayerRepository,
            alarmDataStore: PrayerAlarmDataStore,
            alarmScheduler: ExactPrayerAlarmScheduler,
            locationManager: LocationResolutionManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = PrayerHabitViewModel(
                repository = repository,
                alarmDataStore = alarmDataStore,
                alarmScheduler = alarmScheduler,
                locationManager = locationManager
            ) as T
        }
    }
}

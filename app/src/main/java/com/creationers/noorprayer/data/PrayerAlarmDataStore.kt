package com.creationers.noorprayer.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.AsrMadhab
import com.creationers.noorprayer.domain.CalculationMethod
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.NoorBackupSettings
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.TerminologyMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.prayerAlarmDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noor_prayer_alarm_state"
)

@Immutable
data class AlarmLoopRuntimeState(
    val activeNagPrayerId: String? = null,
    val activeNagDateIso: String? = null,
    val nagIterationCount: Int = 0,
    val lastTriggerStage: String = "IDLE", // TRIGGER_1_ADHAN, TRIGGER_2_PRE_JAMAAH_15M, TRIGGER_3_NAG_20M, PRAYED_DISMISSED, AUTO_QADA
    val nextScheduledAlarmEpochMs: Long = 0L,
    val snoozedExtraMinutes: Int = 0,
    val isForegroundLoopActive: Boolean = false,
    val lastEventDescription: String = "Exact alarms armed (Trigger 1 @ Adhan, Trigger 2 @ -15m Jama'ah, Nag @ +20m)",
    val hijriDayOffset: Int = 0,
    val autoJamaahWindowMinutes: Int = 20, // 0 = Always Ask / Manual Choice, 15 = Auto within 15m of Jama'ah, 20 = Auto within 20m of Jama'ah
    val manualQazaBacklogCount: Int = 0,
    val autoSilenceDuringJamaah: Boolean = true,
    val savedCityId: String? = null,
    val savedCityName: String? = null,
    val savedCityCountry: String? = null,
    val savedCityLatitude: Double? = null,
    val savedCityLongitude: Double? = null,
    val savedCityTzOffset: Double? = null,
    val savedCityIsGps: Boolean = false,
    val lastAthkaarDateIso: String? = null,
    val themeMode: String = "SYSTEM_AUTO",
    val heroCardStyle: String = "WAVE_CARD",
    val displayScaleMode: String = "ADAPTIVE_CAPPED",
    val dismissedPrayerKey: String? = null,
    val hasCompletedOnboarding: Boolean = false,
    val calculationMethod: String = CalculationMethod.MWL.name,
    val asrMadhab: String = AsrMadhab.STANDARD.name,
    val manualFajrAngle: Double = 18.0,
    val manualIshaUseFixedMinutes: Boolean = false,
    val manualIshaAngle: Double = 17.0,
    val manualIshaMinutesAfterMaghrib: Int = 90,
    val analyticsStartDateIso: String? = null,
    val ignorePriorAnalyticsDays: Boolean = false,
    val dynamicLauncherIconEnabled: Boolean = true,
    val terminologyMode: String = TerminologyMode.AUTO.name,
    val autoUpdateCheckEnabled: Boolean = true,
    val lastUpdateCheckEpochMs: Long = 0L,
    val lastNotifiedReleaseTag: String = "",
    val skippedReleaseTag: String = "",
    val afterPrayedNotificationMode: String = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST.name,
    val snoozeUntilEpochMs: Long = 0L
) {
    fun toCalculationConfig(): PrayerCalculationConfig = PrayerCalculationConfig(
        method = CalculationMethod.fromKey(calculationMethod),
        asrMadhab = AsrMadhab.fromKey(asrMadhab),
        manualFajrAngle = manualFajrAngle.coerceIn(10.0, 24.0),
        manualIshaUseFixedMinutes = manualIshaUseFixedMinutes,
        manualIshaAngle = manualIshaAngle.coerceIn(10.0, 24.0),
        manualIshaMinutesAfterMaghrib = manualIshaMinutesAfterMaghrib.coerceIn(45, 150)
    )
}

class PrayerAlarmDataStore(private val context: Context) {

    private object Keys {
        val ACTIVE_NAG_PRAYER_ID = stringPreferencesKey("active_nag_prayer_id")
        val ACTIVE_NAG_DATE_ISO = stringPreferencesKey("active_nag_date_iso")
        val NAG_ITERATION_COUNT = intPreferencesKey("nag_iteration_count")
        val LAST_TRIGGER_STAGE = stringPreferencesKey("last_trigger_stage")
        val NEXT_ALARM_EPOCH_MS = longPreferencesKey("next_alarm_epoch_ms")
        val SNOOZED_EXTRA_MINUTES = intPreferencesKey("snoozed_extra_minutes")
        val IS_FOREGROUND_LOOP_ACTIVE = booleanPreferencesKey("is_foreground_loop_active")
        val LAST_EVENT_DESCRIPTION = stringPreferencesKey("last_event_description")
        val HIJRI_DAY_OFFSET = intPreferencesKey("hijri_day_offset")
        val AUTO_JAMAAH_WINDOW_MINUTES = intPreferencesKey("auto_jamaah_window_minutes")
        val MANUAL_QAZA_BACKLOG_COUNT = intPreferencesKey("manual_qaza_backlog_count")
        val AUTO_SILENCE_DURING_JAMAAH = booleanPreferencesKey("auto_silence_during_jamaah")
        val SAVED_CITY_ID = stringPreferencesKey("saved_city_id")
        val SAVED_CITY_NAME = stringPreferencesKey("saved_city_name")
        val SAVED_CITY_COUNTRY = stringPreferencesKey("saved_city_country")
        val SAVED_CITY_LATITUDE = doublePreferencesKey("saved_city_latitude")
        val SAVED_CITY_LONGITUDE = doublePreferencesKey("saved_city_longitude")
        val SAVED_CITY_TZ_OFFSET = doublePreferencesKey("saved_city_tz_offset")
        val SAVED_CITY_IS_GPS = booleanPreferencesKey("saved_city_is_gps")
        val LAST_ATHKAAR_DATE_ISO = stringPreferencesKey("last_athkaar_date_iso")
        val THEME_MODE = stringPreferencesKey("app_theme_mode")
        val HERO_CARD_STYLE = stringPreferencesKey("hero_card_style")
        val DISPLAY_SCALE_MODE = stringPreferencesKey("display_scale_mode")
        val DISMISSED_PRAYER_KEY = stringPreferencesKey("dismissed_prayer_key")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val CALCULATION_METHOD = stringPreferencesKey("calculation_method")
        val ASR_MADHAB = stringPreferencesKey("asr_madhab")
        val MANUAL_FAJR_ANGLE = doublePreferencesKey("manual_fajr_angle")
        val MANUAL_ISHA_USE_FIXED_MINUTES = booleanPreferencesKey("manual_isha_use_fixed_minutes")
        val MANUAL_ISHA_ANGLE = doublePreferencesKey("manual_isha_angle")
        val MANUAL_ISHA_MINUTES_AFTER_MAGHRIB = intPreferencesKey("manual_isha_minutes_after_maghrib")
        val ANALYTICS_START_DATE_ISO = stringPreferencesKey("analytics_start_date_iso")
        val IGNORE_PRIOR_ANALYTICS_DAYS = booleanPreferencesKey("ignore_prior_analytics_days")
        val DYNAMIC_LAUNCHER_ICON_ENABLED = booleanPreferencesKey("dynamic_launcher_icon_enabled")
        val TERMINOLOGY_MODE = stringPreferencesKey("terminology_mode")
        val AUTO_UPDATE_CHECK_ENABLED = booleanPreferencesKey("auto_update_check_enabled")
        val LAST_UPDATE_CHECK_EPOCH_MS = longPreferencesKey("last_update_check_epoch_ms")
        val LAST_NOTIFIED_RELEASE_TAG = stringPreferencesKey("last_notified_release_tag")
        val SKIPPED_RELEASE_TAG = stringPreferencesKey("skipped_release_tag")
        val AFTER_PRAYED_NOTIFICATION_MODE = stringPreferencesKey("after_prayed_notification_mode")
        val SNOOZE_UNTIL_EPOCH_MS = longPreferencesKey("snooze_until_epoch_ms")
    }

    val runtimeStateFlow: Flow<AlarmLoopRuntimeState> = context.prayerAlarmDataStore.data.map { prefs ->
        AlarmLoopRuntimeState(
            activeNagPrayerId = prefs[Keys.ACTIVE_NAG_PRAYER_ID]?.takeIf { it.isNotBlank() },
            activeNagDateIso = prefs[Keys.ACTIVE_NAG_DATE_ISO]?.takeIf { it.isNotBlank() },
            nagIterationCount = prefs[Keys.NAG_ITERATION_COUNT] ?: 0,
            lastTriggerStage = prefs[Keys.LAST_TRIGGER_STAGE] ?: "ARMED_EXACT_IDLE",
            nextScheduledAlarmEpochMs = prefs[Keys.NEXT_ALARM_EPOCH_MS] ?: 0L,
            snoozedExtraMinutes = prefs[Keys.SNOOZED_EXTRA_MINUTES] ?: 0,
            isForegroundLoopActive = prefs[Keys.IS_FOREGROUND_LOOP_ACTIVE] ?: false,
            lastEventDescription = prefs[Keys.LAST_EVENT_DESCRIPTION]
                ?: "Exact alarms armed (Trigger 1 @ Adhan, Trigger 2 @ -15m Jama'ah, Nag @ +20m)",
            hijriDayOffset = (prefs[Keys.HIJRI_DAY_OFFSET] ?: 0).coerceIn(-2, 2),
            autoJamaahWindowMinutes = prefs[Keys.AUTO_JAMAAH_WINDOW_MINUTES] ?: 20,
            manualQazaBacklogCount = (prefs[Keys.MANUAL_QAZA_BACKLOG_COUNT] ?: 0).coerceAtLeast(-500),
            autoSilenceDuringJamaah = prefs[Keys.AUTO_SILENCE_DURING_JAMAAH] ?: true,
            savedCityId = prefs[Keys.SAVED_CITY_ID]?.takeIf { it.isNotBlank() },
            savedCityName = prefs[Keys.SAVED_CITY_NAME]?.takeIf { it.isNotBlank() },
            savedCityCountry = prefs[Keys.SAVED_CITY_COUNTRY]?.takeIf { it.isNotBlank() },
            savedCityLatitude = prefs[Keys.SAVED_CITY_LATITUDE],
            savedCityLongitude = prefs[Keys.SAVED_CITY_LONGITUDE],
            savedCityTzOffset = prefs[Keys.SAVED_CITY_TZ_OFFSET],
            savedCityIsGps = prefs[Keys.SAVED_CITY_IS_GPS] ?: false,
            lastAthkaarDateIso = prefs[Keys.LAST_ATHKAAR_DATE_ISO]?.takeIf { it.isNotBlank() },
            themeMode = prefs[Keys.THEME_MODE]?.takeIf { it.isNotBlank() } ?: "SYSTEM_AUTO",
            heroCardStyle = prefs[Keys.HERO_CARD_STYLE]?.takeIf { it.isNotBlank() } ?: "WAVE_CARD",
            displayScaleMode = prefs[Keys.DISPLAY_SCALE_MODE]?.takeIf { it.isNotBlank() } ?: "ADAPTIVE_CAPPED",
            dismissedPrayerKey = prefs[Keys.DISMISSED_PRAYER_KEY]?.takeIf { it.isNotBlank() },
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            calculationMethod = prefs[Keys.CALCULATION_METHOD]?.takeIf { it.isNotBlank() }
                ?: CalculationMethod.MWL.name,
            asrMadhab = prefs[Keys.ASR_MADHAB]?.takeIf { it.isNotBlank() }
                ?: AsrMadhab.STANDARD.name,
            manualFajrAngle = (prefs[Keys.MANUAL_FAJR_ANGLE] ?: 18.0).coerceIn(10.0, 24.0),
            manualIshaUseFixedMinutes = prefs[Keys.MANUAL_ISHA_USE_FIXED_MINUTES] ?: false,
            manualIshaAngle = (prefs[Keys.MANUAL_ISHA_ANGLE] ?: 17.0).coerceIn(10.0, 24.0),
            manualIshaMinutesAfterMaghrib = (prefs[Keys.MANUAL_ISHA_MINUTES_AFTER_MAGHRIB] ?: 90).coerceIn(45, 150),
            analyticsStartDateIso = prefs[Keys.ANALYTICS_START_DATE_ISO]?.takeIf { it.isNotBlank() },
            ignorePriorAnalyticsDays = prefs[Keys.IGNORE_PRIOR_ANALYTICS_DAYS] ?: false,
            dynamicLauncherIconEnabled = prefs[Keys.DYNAMIC_LAUNCHER_ICON_ENABLED] ?: true,
            terminologyMode = prefs[Keys.TERMINOLOGY_MODE]?.takeIf { it.isNotBlank() }
                ?: TerminologyMode.AUTO.name,
            autoUpdateCheckEnabled = prefs[Keys.AUTO_UPDATE_CHECK_ENABLED] ?: true,
            lastUpdateCheckEpochMs = prefs[Keys.LAST_UPDATE_CHECK_EPOCH_MS] ?: 0L,
            lastNotifiedReleaseTag = prefs[Keys.LAST_NOTIFIED_RELEASE_TAG] ?: "",
            skippedReleaseTag = prefs[Keys.SKIPPED_RELEASE_TAG] ?: "",
            afterPrayedNotificationMode = prefs[Keys.AFTER_PRAYED_NOTIFICATION_MODE]?.takeIf { it.isNotBlank() }
                ?: AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST.name,
            snoozeUntilEpochMs = prefs[Keys.SNOOZE_UNTIL_EPOCH_MS] ?: 0L
        )
    }

    suspend fun saveSelectedCitySnapshot(city: CityLocation, isGps: Boolean) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.SAVED_CITY_ID] = city.id
            prefs[Keys.SAVED_CITY_NAME] = city.name
            prefs[Keys.SAVED_CITY_COUNTRY] = city.country
            prefs[Keys.SAVED_CITY_LATITUDE] = city.latitude
            prefs[Keys.SAVED_CITY_LONGITUDE] = city.longitude
            prefs[Keys.SAVED_CITY_TZ_OFFSET] = city.timeZoneOffsetHours
            prefs[Keys.SAVED_CITY_IS_GPS] = isGps
        }
    }

    suspend fun getSavedCitySnapshot(): Pair<CityLocation, Boolean>? {
        val state = runtimeStateFlow.first()
        val id = state.savedCityId ?: return null
        val name = state.savedCityName ?: return null
        val lat = state.savedCityLatitude ?: return null
        val lon = state.savedCityLongitude ?: return null
        val tz = state.savedCityTzOffset ?: return null
        return Pair(
            CityLocation(
                id = id,
                name = name,
                country = state.savedCityCountry ?: "Saved Location",
                latitude = lat,
                longitude = lon,
                timeZoneOffsetHours = tz,
                isGpsSimulated = state.savedCityIsGps
            ),
            state.savedCityIsGps
        )
    }

    suspend fun setCalculationConfig(config: PrayerCalculationConfig) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.CALCULATION_METHOD] = config.method.name
            prefs[Keys.ASR_MADHAB] = config.asrMadhab.name
            prefs[Keys.MANUAL_FAJR_ANGLE] = config.manualFajrAngle.coerceIn(10.0, 24.0)
            prefs[Keys.MANUAL_ISHA_USE_FIXED_MINUTES] = config.manualIshaUseFixedMinutes
            prefs[Keys.MANUAL_ISHA_ANGLE] = config.manualIshaAngle.coerceIn(10.0, 24.0)
            prefs[Keys.MANUAL_ISHA_MINUTES_AFTER_MAGHRIB] = config.manualIshaMinutesAfterMaghrib.coerceIn(45, 150)
        }
    }

    suspend fun completeOnboarding(
        analyticsStartDateIso: String,
        ignorePriorDays: Boolean
    ) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = true
            prefs[Keys.ANALYTICS_START_DATE_ISO] = analyticsStartDateIso
            prefs[Keys.IGNORE_PRIOR_ANALYTICS_DAYS] = ignorePriorDays
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = completed
        }
    }

    suspend fun setAnalyticsTrackingPreference(
        startDateIso: String?,
        ignorePriorDays: Boolean
    ) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.IGNORE_PRIOR_ANALYTICS_DAYS] = ignorePriorDays
            if (startDateIso != null) {
                prefs[Keys.ANALYTICS_START_DATE_ISO] = startDateIso
            }
        }
    }

    suspend fun setLastAthkaarDateIso(dateIso: String) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.LAST_ATHKAAR_DATE_ISO] = dateIso
        }
    }

    suspend fun setHijriDayOffset(offset: Int) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.HIJRI_DAY_OFFSET] = offset.coerceIn(-2, 2)
        }
    }

    suspend fun setAutoJamaahWindowMinutes(windowMinutes: Int) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.AUTO_JAMAAH_WINDOW_MINUTES] = windowMinutes.coerceIn(0, 60)
        }
    }

    suspend fun adjustManualQazaBacklog(delta: Int, minFloor: Int = 0) {
        context.prayerAlarmDataStore.edit { prefs ->
            val current = prefs[Keys.MANUAL_QAZA_BACKLOG_COUNT] ?: 0
            prefs[Keys.MANUAL_QAZA_BACKLOG_COUNT] = (current + delta).coerceAtLeast(minFloor)
        }
    }

    suspend fun setAutoSilenceDuringJamaah(enabled: Boolean) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.AUTO_SILENCE_DURING_JAMAAH] = enabled
        }
    }

    suspend fun setThemeMode(modeName: String) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = modeName
        }
    }

    suspend fun setHeroCardStyle(styleName: String) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.HERO_CARD_STYLE] = styleName
        }
    }

    suspend fun setDisplayScaleMode(modeName: String) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_SCALE_MODE] = modeName
        }
    }

    suspend fun setDynamicLauncherIconEnabled(enabled: Boolean) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_LAUNCHER_ICON_ENABLED] = enabled
        }
    }

    suspend fun setTerminologyMode(modeName: String) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.TERMINOLOGY_MODE] = modeName
        }
    }

    suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.AUTO_UPDATE_CHECK_ENABLED] = enabled
        }
    }

    suspend fun recordLastUpdateCheckEpochMs(epochMs: Long) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_EPOCH_MS] = epochMs
        }
    }

    suspend fun recordLastNotifiedReleaseTag(tag: String) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.LAST_NOTIFIED_RELEASE_TAG] = tag
        }
    }

    suspend fun setSkippedReleaseTag(tag: String) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.SKIPPED_RELEASE_TAG] = tag
        }
    }

    suspend fun recordDismissedPrayerKey(prayerWindowKey: String) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.DISMISSED_PRAYER_KEY] = prayerWindowKey
        }
    }

    suspend fun clearDismissedPrayerKey() {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.DISMISSED_PRAYER_KEY] = ""
        }
    }

    suspend fun recordTriggerActivated(
        prayerId: String,
        dateIso: String,
        triggerStage: String,
        nagIteration: Int,
        nextAlarmEpochMs: Long,
        foregroundActive: Boolean,
        eventDescription: String
    ) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_NAG_PRAYER_ID] = prayerId
            prefs[Keys.ACTIVE_NAG_DATE_ISO] = dateIso
            prefs[Keys.LAST_TRIGGER_STAGE] = triggerStage
            prefs[Keys.NAG_ITERATION_COUNT] = nagIteration
            prefs[Keys.NEXT_ALARM_EPOCH_MS] = nextAlarmEpochMs
            prefs[Keys.IS_FOREGROUND_LOOP_ACTIVE] = foregroundActive
            prefs[Keys.LAST_EVENT_DESCRIPTION] = eventDescription
        }
    }

    suspend fun setAfterPrayedNotificationMode(modeName: String) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.AFTER_PRAYED_NOTIFICATION_MODE] = modeName
        }
    }

    suspend fun clearSnooze() {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.SNOOZE_UNTIL_EPOCH_MS] = 0L
            prefs[Keys.SNOOZED_EXTRA_MINUTES] = 0
        }
    }

    suspend fun recordSnoozeFiveMinutes(
        prayerId: String,
        nextAlarmEpochMs: Long
    ) {
        context.prayerAlarmDataStore.edit { prefs ->
            val currentSnooze = prefs[Keys.SNOOZED_EXTRA_MINUTES] ?: 0
            val updatedSnooze = currentSnooze + 5
            prefs[Keys.SNOOZED_EXTRA_MINUTES] = updatedSnooze
            prefs[Keys.NEXT_ALARM_EPOCH_MS] = nextAlarmEpochMs
            prefs[Keys.SNOOZE_UNTIL_EPOCH_MS] = nextAlarmEpochMs
            prefs[Keys.LAST_TRIGGER_STAGE] = "SNOOZED_+${updatedSnooze}M"
            prefs[Keys.LAST_EVENT_DESCRIPTION] = "$prayerId snoozed +5m • Exact re-trigger scheduled"
        }
    }

    suspend fun clearNaggingLoop(reason: String, stageLabel: String = "PRAYED_RESOLVED") {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_NAG_PRAYER_ID] = ""
            prefs[Keys.NAG_ITERATION_COUNT] = 0
            prefs[Keys.SNOOZED_EXTRA_MINUTES] = 0
            prefs[Keys.SNOOZE_UNTIL_EPOCH_MS] = 0L
            prefs[Keys.IS_FOREGROUND_LOOP_ACTIVE] = false
            prefs[Keys.LAST_TRIGGER_STAGE] = stageLabel
            prefs[Keys.LAST_EVENT_DESCRIPTION] = reason
        }
    }

    suspend fun restoreFromBackup(
        settings: NoorBackupSettings,
        city: CityLocation?,
        isGps: Boolean
    ) {
        context.prayerAlarmDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = settings.themeMode
            prefs[Keys.HERO_CARD_STYLE] = settings.heroCardStyle
            prefs[Keys.DISPLAY_SCALE_MODE] = settings.displayScaleMode
            prefs[Keys.CALCULATION_METHOD] = settings.calculationMethod
            prefs[Keys.ASR_MADHAB] = settings.asrMadhab
            prefs[Keys.MANUAL_FAJR_ANGLE] = settings.manualFajrAngle.coerceIn(10.0, 24.0)
            prefs[Keys.MANUAL_ISHA_USE_FIXED_MINUTES] = settings.manualIshaUseFixedMinutes
            prefs[Keys.MANUAL_ISHA_ANGLE] = settings.manualIshaAngle.coerceIn(10.0, 24.0)
            prefs[Keys.MANUAL_ISHA_MINUTES_AFTER_MAGHRIB] = settings.manualIshaMinutesAfterMaghrib.coerceIn(45, 150)
            if (!settings.analyticsStartDateIso.isNullOrBlank()) {
                prefs[Keys.ANALYTICS_START_DATE_ISO] = settings.analyticsStartDateIso
            } else {
                prefs.remove(Keys.ANALYTICS_START_DATE_ISO)
            }
            prefs[Keys.IGNORE_PRIOR_ANALYTICS_DAYS] = settings.ignorePriorAnalyticsDays
            prefs[Keys.HIJRI_DAY_OFFSET] = settings.hijriDayOffset.coerceIn(-2, 2)
            prefs[Keys.AUTO_JAMAAH_WINDOW_MINUTES] = settings.autoJamaahWindowMinutes.coerceIn(0, 60)
            prefs[Keys.MANUAL_QAZA_BACKLOG_COUNT] = settings.manualQazaBacklogCount.coerceIn(-500, 50_000)
            prefs[Keys.AUTO_SILENCE_DURING_JAMAAH] = settings.autoSilenceDuringJamaah
            prefs[Keys.DYNAMIC_LAUNCHER_ICON_ENABLED] = settings.dynamicLauncherIconEnabled
            prefs[Keys.TERMINOLOGY_MODE] = settings.terminologyMode
            prefs[Keys.AUTO_UPDATE_CHECK_ENABLED] = settings.autoUpdateCheckEnabled
            prefs[Keys.AFTER_PRAYED_NOTIFICATION_MODE] = settings.afterPrayedNotificationMode

            if (city != null) {
                prefs[Keys.SAVED_CITY_ID] = city.id
                prefs[Keys.SAVED_CITY_NAME] = city.name
                prefs[Keys.SAVED_CITY_COUNTRY] = city.country
                prefs[Keys.SAVED_CITY_LATITUDE] = city.latitude
                prefs[Keys.SAVED_CITY_LONGITUDE] = city.longitude
                prefs[Keys.SAVED_CITY_TZ_OFFSET] = city.timeZoneOffsetHours
                prefs[Keys.SAVED_CITY_IS_GPS] = isGps
            }

            // Returning users restoring a backup skip onboarding immediately,
            // and stale notification snooze/dismissed runtime keys are cleared cleanly.
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = true
            prefs[Keys.ACTIVE_NAG_PRAYER_ID] = ""
            prefs[Keys.NAG_ITERATION_COUNT] = 0
            prefs[Keys.SNOOZED_EXTRA_MINUTES] = 0
            prefs[Keys.SNOOZE_UNTIL_EPOCH_MS] = 0L
            prefs[Keys.DISMISSED_PRAYER_KEY] = ""
            prefs[Keys.IS_FOREGROUND_LOOP_ACTIVE] = false
            prefs[Keys.LAST_TRIGGER_STAGE] = "BACKUP_RESTORED"
            prefs[Keys.LAST_EVENT_DESCRIPTION] = "Backup restored • Exact alarms rescheduled"
        }
    }
}

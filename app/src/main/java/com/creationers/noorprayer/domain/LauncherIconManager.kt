package com.creationers.noorprayer.domain

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import com.creationers.noorprayer.data.AppDatabase
import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.data.PrayerRepository
import com.creationers.noorprayer.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.first
import java.util.Calendar

/**
 * Prayer window slots for the Five-Pillar Matrix launcher icon and launch overlay.
 * Between Sunrise and Dhuhr, resolves to [DEFAULT] (neutral five-pillar mark with no colored dot).
 * Post-midnight before Fajr resolves to [ISHA] (Bar 5) to match late-night Isha tracking.
 */
enum class PrayerIconSlot(
    val pillarIndex: Int?,
    val displayLabel: String
) {
    FAJR(0, "Fajr"),
    DHUHR(1, "Dhuhr"),
    ASR(2, "Asr"),
    MAGHRIB(3, "Maghrib"),
    ISHA(4, "Isha"),
    DEFAULT(null, "Default")
}

/**
 * Manages Noor Prayer's 11 launcher `<activity-alias>` variants (1 Neutral Default + 5 Dark + 5 Light).
 *
 * Designed to avoid mid-session launcher restarts: foreground theme/toggle changes defer switching
 * until `ON_STOP`, while background prayer alarms, Sunrise transitions, boot, and time changes
 * update immediately via [syncIcon].
 */
object LauncherIconManager {

    const val ALIAS_DEFAULT = "com.creationers.noorprayer.MainActivityDefault"
    const val ALIAS_FAJR_DARK = "com.creationers.noorprayer.MainActivityFajrDark"
    const val ALIAS_DHUHR_DARK = "com.creationers.noorprayer.MainActivityDhuhrDark"
    const val ALIAS_ASR_DARK = "com.creationers.noorprayer.MainActivityAsrDark"
    const val ALIAS_MAGHRIB_DARK = "com.creationers.noorprayer.MainActivityMaghribDark"
    const val ALIAS_ISHA_DARK = "com.creationers.noorprayer.MainActivityIshaDark"
    const val ALIAS_FAJR_LIGHT = "com.creationers.noorprayer.MainActivityFajrLight"
    const val ALIAS_DHUHR_LIGHT = "com.creationers.noorprayer.MainActivityDhuhrLight"
    const val ALIAS_ASR_LIGHT = "com.creationers.noorprayer.MainActivityAsrLight"
    const val ALIAS_MAGHRIB_LIGHT = "com.creationers.noorprayer.MainActivityMaghribLight"
    const val ALIAS_ISHA_LIGHT = "com.creationers.noorprayer.MainActivityIshaLight"

    val ALL_ALIASES: List<String> = listOf(
        ALIAS_DEFAULT,
        ALIAS_FAJR_DARK,
        ALIAS_DHUHR_DARK,
        ALIAS_ASR_DARK,
        ALIAS_MAGHRIB_DARK,
        ALIAS_ISHA_DARK,
        ALIAS_FAJR_LIGHT,
        ALIAS_DHUHR_LIGHT,
        ALIAS_ASR_LIGHT,
        ALIAS_MAGHRIB_LIGHT,
        ALIAS_ISHA_LIGHT
    )

    fun isSystemNightModeActive(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    fun resolveEffectiveDarkTheme(
        themeMode: AppThemeMode,
        systemNightModeActive: Boolean
    ): Boolean = when (themeMode) {
        AppThemeMode.APPLE_OLED_DARK -> true
        AppThemeMode.APPLE_WHITE_LIGHT -> false
        AppThemeMode.SYSTEM_AUTO -> systemNightModeActive
    }

    fun resolveEffectiveDarkTheme(
        context: Context,
        themeMode: AppThemeMode
    ): Boolean = resolveEffectiveDarkTheme(
        themeMode = themeMode,
        systemNightModeActive = isSystemNightModeActive(context)
    )

    /**
     * Maps local minutes-of-day (0..1439) and daily astronomical prayer times to the active
     * Five-Pillar icon slot:
     * - [00:00, Fajr) -> ISHA (late-night Isha before Fajr)
     * - [Fajr, Sunrise) -> FAJR
     * - [Sunrise, Dhuhr) -> DEFAULT (neutral five-pillar icon with no colored dot)
     * - [Dhuhr, Asr) -> DHUHR
     * - [Asr, Maghrib) -> ASR
     * - [Maghrib, Isha) -> MAGHRIB
     * - [Isha, 24:00) -> ISHA
     */
    fun resolvePrayerIconSlot(
        nowMinutesOfDay: Int,
        times: CalculatedPrayerTimes
    ): PrayerIconSlot {
        val normalized = ((nowMinutesOfDay % 1440) + 1440) % 1440
        return when {
            normalized < times.fajrMinutes -> PrayerIconSlot.ISHA
            normalized < times.sunriseMinutes -> PrayerIconSlot.FAJR
            normalized < times.dhuhrMinutes -> PrayerIconSlot.DEFAULT
            normalized < times.asrMinutes -> PrayerIconSlot.DHUHR
            normalized < times.maghribMinutes -> PrayerIconSlot.ASR
            normalized < times.ishaMinutes -> PrayerIconSlot.MAGHRIB
            else -> PrayerIconSlot.ISHA
        }
    }

    fun resolveTargetAliasClassName(
        slot: PrayerIconSlot,
        isDark: Boolean,
        dynamicEnabled: Boolean = true
    ): String {
        if (!dynamicEnabled || slot == PrayerIconSlot.DEFAULT) {
            return ALIAS_DEFAULT
        }
        return when (slot) {
            PrayerIconSlot.FAJR -> if (isDark) ALIAS_FAJR_DARK else ALIAS_FAJR_LIGHT
            PrayerIconSlot.DHUHR -> if (isDark) ALIAS_DHUHR_DARK else ALIAS_DHUHR_LIGHT
            PrayerIconSlot.ASR -> if (isDark) ALIAS_ASR_DARK else ALIAS_ASR_LIGHT
            PrayerIconSlot.MAGHRIB -> if (isDark) ALIAS_MAGHRIB_DARK else ALIAS_MAGHRIB_LIGHT
            PrayerIconSlot.ISHA -> if (isDark) ALIAS_ISHA_DARK else ALIAS_ISHA_LIGHT
            PrayerIconSlot.DEFAULT -> ALIAS_DEFAULT
        }
    }

    fun resolveTargetComponent(
        packageName: String,
        themeMode: AppThemeMode,
        systemNightModeActive: Boolean,
        slot: PrayerIconSlot,
        dynamicEnabled: Boolean = true
    ): ComponentName {
        val isDark = resolveEffectiveDarkTheme(themeMode, systemNightModeActive)
        val className = resolveTargetAliasClassName(slot, isDark, dynamicEnabled)
        return ComponentName(packageName, className)
    }

    /**
     * Resolves the current theme preference, city, calculation config, and active prayer window
     * from persisted DataStore/Room state and synchronizes the enabled launcher alias if changed.
     *
     * @return `true` if the enabled launcher alias changed, `false` if already up to date.
     */
    suspend fun syncIcon(
        context: Context,
        cityOverride: CityLocation? = null
    ): Boolean {
        val appCtx = context.applicationContext
        val dataStore = PrayerAlarmDataStore(appCtx)
        val runtimeState = dataStore.runtimeStateFlow.first()

        val themeMode = AppThemeMode.fromStoredName(runtimeState.themeMode)
        val isDark = resolveEffectiveDarkTheme(appCtx, themeMode)

        if (!runtimeState.dynamicLauncherIconEnabled) {
            return applyAliasIfNeeded(appCtx, ALIAS_DEFAULT)
        }

        val city = cityOverride
            ?: dataStore.getSavedCitySnapshot()?.first
            ?: runCatching {
                PrayerRepository(AppDatabase.getInstance(appCtx).prayerDao()).getSavedSelectedCity()?.first
            }.getOrNull()
            ?: PrayerTimeCalculator.detectBestDefaultCityForDeviceTimeZone()

        val calcConfig = runtimeState.toCalculationConfig()
        val cityTz = PrayerTimeCalculator.getTimeZoneForCity(city)
        val nowCal = Calendar.getInstance(cityTz)
        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val dailyTimes = PrayerTimeCalculator.calculateDailyPrayers(city, nowCal, calcConfig)
        val slot = resolvePrayerIconSlot(nowMinutes, dailyTimes)
        val targetAlias = resolveTargetAliasClassName(
            slot = slot,
            isDark = isDark,
            dynamicEnabled = true
        )
        return applyAliasIfNeeded(appCtx, targetAlias)
    }

    /**
     * Atomically enables [targetAliasClassName] first and disables all other aliases using
     * [PackageManager.DONT_KILL_APP], only if the currently active alias set differs.
     */
    fun applyAliasIfNeeded(
        context: Context,
        targetAliasClassName: String
    ): Boolean {
        val appCtx = context.applicationContext
        val pm = appCtx.packageManager
        val pkg = appCtx.packageName

        val enabledAliases = ALL_ALIASES.filter { aliasName ->
            isAliasCurrentlyEnabled(pm, ComponentName(pkg, aliasName), isManifestDefault = aliasName == ALIAS_DEFAULT)
        }

        if (enabledAliases.size == 1 && enabledAliases.first() == targetAliasClassName) {
            return false
        }

        val targetComponent = ComponentName(pkg, targetAliasClassName)
        runCatching {
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }

        ALL_ALIASES.forEach { aliasName ->
            if (aliasName != targetAliasClassName) {
                val comp = ComponentName(pkg, aliasName)
                if (isAliasCurrentlyEnabled(pm, comp, isManifestDefault = aliasName == ALIAS_DEFAULT)) {
                    runCatching {
                        pm.setComponentEnabledSetting(
                            comp,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            }
        }
        return true
    }

    private fun isAliasCurrentlyEnabled(
        pm: PackageManager,
        component: ComponentName,
        isManifestDefault: Boolean
    ): Boolean {
        val state = runCatching { pm.getComponentEnabledSetting(component) }
            .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        return when (state) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> false
            else -> isManifestDefault
        }
    }
}

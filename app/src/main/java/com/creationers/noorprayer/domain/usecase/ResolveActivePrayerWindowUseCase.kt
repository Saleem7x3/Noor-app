package com.creationers.noorprayer.domain.usecase

import androidx.compose.runtime.Immutable
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.data.PrayerRecordEntity
import com.creationers.noorprayer.data.PrayerSettingEntity
import com.creationers.noorprayer.data.SolarWarningItemUiModel
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.CalculatedPrayerTimes
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.LauncherIconManager
import com.creationers.noorprayer.domain.NextPrayerEventResolver
import com.creationers.noorprayer.domain.NextPrayerEventSnapshot
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.PrayerIconSlot
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.domain.PrayerWindowSchedule
import com.creationers.noorprayer.notification.ExactPrayerAlarmScheduler
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Compact, immutable snapshot of the active prayer window anchors needed to compute
 * 1-second ticking countdown strings, clock seconds, and progress fractions without
 * re-evaluating Room records, Makruh tables, or 7-week analytics.
 */
@Immutable
data class LiveCountdownContext(
    val cityTimeZoneId: String = TimeZone.getDefault().id,
    val sheetStartEpochMs: Long = 0L,
    val featuredPrayer: PrayerItemUiModel? = null,
    val isFeaturedPrayerActiveWindow: Boolean = false,
    val isIshaMissedAfterMidnight: Boolean = false,
    val fajrMinutes: Int = 300,
    val ishaMinutes: Int = 1200,
    val islamicMidnightMinutes: Int = 1408,
    val previousNightIslamicMidnightMinutes: Int = 1408,
    val strictWindowEndMinutes: Int = 1408,
    val urgentEndWindowMinutes: Int = 15,
    val preJamaahAlertMinutes: Int = 15,
    val terms: IslamicTerms = IslamicTerms.International,
    val nextPrayerEvent: NextPrayerEventSnapshot? = null
)

/**
 * Lightweight, @Immutable UI state emitted at 1 Hz ONLY while the Hero Timer or Lock Preview
 * composable is actively subscribed (SharingStarted.WhileSubscribed(5_000)).
 */
@Immutable
data class LiveCountdownUiState(
    val currentTimeFormatted: String = "03:36 PM",
    val currentClockSeconds: Int = 0,
    val heroCountdownSubtitleText: String = "Next prayer in 24m 00s",
    val heroCountdownBlinkItems: List<String> = emptyList(),
    val heroProgressFraction: Float = 0f,
    val isJamaahTimePassed: Boolean = false,
    val isUrgentEndOfWindow: Boolean = false,
    val heroLeftTimeLabel: String = "ADHAN TIME",
    val heroLeftTimeValue: String = "03:45 PM",
    val jamaahStatusBadgeText: String = "24 min until Jama'ah",
    val primaryRightTimerText: String = "Next prayer in 24m 00s",
    val progressLeftLabelText: String = "Time remaining until Asr",
    val progressRightLabelText: String = "0% loaded",
    val elapsedSinceJamaahFormatted: String = "0m 00s",
    val minutesElapsedSinceJamaah: Int = 0,
    val minutesRemainingUntilPrayerEnds: Int = 60,
    val minutesUntilNextPrayer: Int = 9,
    val minutesUntilJamaah: Int = 24,
    val isSnoozeEnabled: Boolean = false,
    val notificationProgressFraction: Float = 0f,
    val lockScreenBlinkItems: List<String> = emptyList(),
    val lockPreviewCountdownText: String = "Next prayer in 24m 00s",
    val lockPreviewProgressFraction: Float = 0f,
    val lockPreviewProgressPercent: Int = 0
)

/**
 * Full, pure output of resolving the active prayer sheet, solar/Makruh windows,
 * late-night Isha rollover, Qaza expiration candidates, and next-event alarm snapshot.
 */
data class ActivePrayerWindowResolution(
    val activeSheetCal: Calendar,
    val cityTimeZone: TimeZone,
    val effectiveDateIso: String,
    val effectiveNowMinutes: Int,
    val isFridayActiveSheet: Boolean,
    val calcTimes: CalculatedPrayerTimes,
    val dynamicDayBadgeText: String,
    val hijriDateText: String,
    val gregorianDateText: String,
    val sunriseTimeFormatted: String,
    val islamicMidnightFormatted: String,
    val heroSolarBadgeText: String,
    val prayers: List<PrayerItemUiModel>,
    val newlyExpiredQazaPrayerIds: List<String>,
    val solarWarnings: List<SolarWarningItemUiModel>,
    val featuredPrayer: PrayerItemUiModel,
    val isFeaturedPrayerActiveWindow: Boolean,
    val isIshaMissedAfterMidnight: Boolean,
    val isAllTodayPrayersCompleted: Boolean,
    val todayPrayersCompleted: Int,
    val todayQadaCount: Int,
    val heroHeaderStatusLabel: String,
    val heroJamaahPillText: String,
    val lockScreenStageTimeText: String,
    val prayerWindowEndTimeFormatted: String,
    val adhanCheckpointFraction: Float,
    val jamaahCheckpointFraction: Float,
    val activeIconPrayerSlot: PrayerIconSlot,
    val nextPrayerEvent: NextPrayerEventSnapshot?,
    val liveCountdownContext: LiveCountdownContext,
    val initialLiveCountdown: LiveCountdownUiState,
    val nextBoundaryEpochMs: Long
)

/**
 * Pure domain use-case responsible for:
 * 1. Effective sheet date & astronomical Islamic midnight rollover
 * 2. Current / next prayer resolution & late-night unprayed Isha rollover until Fajr
 * 3. Prohibited solar (Makruh) windows
 * 4. Automatic Qaza expiration detection (respecting firstLaunchEpochMs)
 * 5. PST / Adhan / Jama'ah / PET stage snapshots & lightweight 1-second live countdown formatting
 */
class ResolveActivePrayerWindowUseCase {

    /**
     * Computes the active prayer sheet date key (YYYY-MM-DD) for [city] at [nowCal].
     * Right at astronomically calculated Islamic Midnight (midpoint between that night's Maghrib
     * and the next morning's Fajr), the sheet switches to the upcoming day's Fajr-to-Isha schedule.
     */
    fun computeEffectiveDateIso(
        city: CityLocation,
        config: PrayerCalculationConfig,
        nowCal: Calendar = Calendar.getInstance(PrayerTimeCalculator.getTimeZoneForCity(city))
    ): String {
        val cityTz = nowCal.timeZone
        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val calc = PrayerTimeCalculator.calculateDailyPrayers(city, nowCal, config)
        val sheetCal = (nowCal.clone() as Calendar)
        if (nowMinutes < calc.fajrMinutes) {
            val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
            val yesterdayCalc = PrayerTimeCalculator.calculateDailyPrayers(city, yesterdayCal, config)
            if ((nowMinutes + 1440) < yesterdayCalc.islamicMidnightMinutes) {
                sheetCal.add(Calendar.DAY_OF_YEAR, -1)
            }
        } else if (calc.islamicMidnightMinutes < 1440 && nowMinutes >= calc.islamicMidnightMinutes) {
            sheetCal.add(Calendar.DAY_OF_YEAR, 1)
        }
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = cityTz }
        return sdf.format(sheetCal.time)
    }

    fun resolve(
        city: CityLocation,
        calcConfig: PrayerCalculationConfig,
        nowCal: Calendar,
        settingsList: List<PrayerSettingEntity>,
        allPrayerRecords: List<PrayerRecordEntity>,
        terms: IslamicTerms,
        firstLaunchEpochMs: Long,
        hijriDayOffset: Int,
        urgentEndWindowMinutes: Int,
        preJamaahAlertMinutes: Int,
        afterPrayedMode: AfterPrayedNotificationMode,
        dismissedEventKey: String?,
        snoozeUntilEpochMs: Long
    ): ActivePrayerWindowResolution {
        val cityTz = nowCal.timeZone
        val nowHour = nowCal.get(Calendar.HOUR_OF_DAY)
        val nowMinute = nowCal.get(Calendar.MINUTE)
        val nowSecond = nowCal.get(Calendar.SECOND)
        val nowTotalMinutes = nowHour * 60 + nowMinute
        val nowEpochMs = nowCal.timeInMillis

        val initialCalc = PrayerTimeCalculator.calculateDailyPrayers(city, nowCal, calcConfig)

        val activeSheetCal = (nowCal.clone() as Calendar)
        val effectiveNowMinutes: Int
        if (nowTotalMinutes < initialCalc.fajrMinutes) {
            val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
            val yesterdayCalc = PrayerTimeCalculator.calculateDailyPrayers(city, yesterdayCal, calcConfig)
            if ((nowTotalMinutes + 1440) < yesterdayCalc.islamicMidnightMinutes) {
                activeSheetCal.add(Calendar.DAY_OF_YEAR, -1)
                effectiveNowMinutes = nowTotalMinutes + 1440
            } else {
                effectiveNowMinutes = nowTotalMinutes
            }
        } else if (initialCalc.islamicMidnightMinutes < 1440 && nowTotalMinutes >= initialCalc.islamicMidnightMinutes) {
            activeSheetCal.add(Calendar.DAY_OF_YEAR, 1)
            effectiveNowMinutes = nowTotalMinutes - 1440
        } else {
            effectiveNowMinutes = nowTotalMinutes
        }

        val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = cityTz }
        val displayDateFormatter = SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).apply { timeZone = cityTz }
        val englishDayFormatter = SimpleDateFormat("EEEE", Locale.US).apply { timeZone = cityTz }

        val effectiveDateIso = dateFormatter.format(activeSheetCal.time)
        val calcTimes = PrayerTimeCalculator.calculateDailyPrayers(city, activeSheetCal, calcConfig)
        val fajrMin = calcTimes.fajrMinutes
        val sunriseMin = calcTimes.sunriseMinutes
        val dhuhrMin = calcTimes.dhuhrMinutes
        val asrMin = calcTimes.asrMinutes
        val maghribMin = calcTimes.maghribMinutes
        val ishaMin = calcTimes.ishaMinutes
        val islamicMidnightMin = calcTimes.islamicMidnightMinutes
        val islamicMidnightFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(islamicMidnightMin)

        // Bilingual Day Pill: English day advances at civil midnight 12:00 AM; Arabic day advances at Maghrib
        val englishDayName = englishDayFormatter.format(nowCal.time)
        val arabicCal = nowCal.clone() as Calendar
        if (nowTotalMinutes >= initialCalc.maghribMinutes) {
            arabicCal.add(Calendar.DAY_OF_YEAR, 1)
        }
        val arabicDayName = ARABIC_DAYS[arabicCal.get(Calendar.DAY_OF_WEEK)] ?: "الجمعة"
        val dynamicDayBadgeText = "$englishDayName • $arabicDayName"

        val dynamicHeroSolarBadge = when {
            effectiveNowMinutes < dhuhrMin - 30 -> "Shuruq ${PrayerTimeCalculator.formatMinutesTo12Hour(sunriseMin)}"
            effectiveNowMinutes < asrMin -> "${terms.dhuhr} ${PrayerTimeCalculator.formatMinutesTo12Hour(dhuhrMin)}"
            effectiveNowMinutes < ishaMin + 30 -> "Ghurub ${PrayerTimeCalculator.formatMinutesTo12Hour(maghribMin)}"
            else -> "Shuruq ${PrayerTimeCalculator.formatMinutesTo12Hour(sunriseMin)}"
        }

        val isFridaySheet = activeSheetCal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        val settingsMap = settingsList.associateBy { it.prayerId }
        val offsetMap = settingsList.associate { it.prayerId to it.jamaahOffsetMinutes }
        val dhuhrOffsetSaved = settingsMap["DHUHR"]?.jamaahOffsetMinutes ?: 15
        val jumuahOffsetSaved = settingsMap["JUMUAH"]?.jamaahOffsetMinutes ?: 30

        val sheetStartCal = (activeSheetCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sheetStartEpochMs = sheetStartCal.timeInMillis

        val todayPrayerMap = allPrayerRecords
            .filter { it.dateIso == effectiveDateIso }
            .associateBy { it.prayerId }

        val middayEnglish = if (isFridaySheet) terms.jumuah else terms.dhuhr
        val middayArabic = if (isFridaySheet) "الجمعة" else "الظهر"

        val rawPrayers = listOf(
            Triple("FAJR", "Fajr", "الفجر") to fajrMin,
            Triple("DHUHR", middayEnglish, middayArabic) to dhuhrMin,
            Triple("ASR", "Asr", "العصر") to asrMin,
            Triple("MAGHRIB", "Maghrib", "المغرب") to maghribMin,
            Triple("ISHA", "Isha", "العشاء") to ishaMin
        )

        val strictEndMinutesMap = mapOf(
            "FAJR" to sunriseMin,
            "DHUHR" to asrMin,
            "ASR" to maghribMin,
            "MAGHRIB" to ishaMin,
            "ISHA" to islamicMidnightMin
        )

        val displayEndMinutesMap = mapOf(
            "FAJR" to (sunriseMin - 1).coerceAtLeast(fajrMin),
            "DHUHR" to (asrMin - 1).coerceAtLeast(dhuhrMin),
            "ASR" to (maghribMin - 1).coerceAtLeast(asrMin),
            "MAGHRIB" to (ishaMin - 1).coerceAtLeast(maghribMin),
            "ISHA" to islamicMidnightMin
        )

        val sunRisingStart = sunriseMin
        val sunRisingEnd = sunriseMin + 15
        val topOfHeadStart = (dhuhrMin - 8).coerceAtLeast(sunRisingEnd)
        val topOfHeadEnd = dhuhrMin
        val sunSettingStart = (maghribMin - 15).coerceAtLeast(asrMin)
        val sunSettingEnd = maghribMin

        val solarWarningItems = listOf(
            SolarWarningItemUiModel(
                id = "SUN_RISING",
                title = "Sun Rising",
                startMinutes = sunRisingStart,
                endMinutes = sunRisingEnd,
                isActiveNow = effectiveNowMinutes in sunRisingStart until sunRisingEnd
            ),
            SolarWarningItemUiModel(
                id = "TOP_OF_HEAD_SUN",
                title = "Top of Head Sun",
                startMinutes = topOfHeadStart,
                endMinutes = topOfHeadEnd,
                isActiveNow = effectiveNowMinutes in topOfHeadStart until topOfHeadEnd
            ),
            SolarWarningItemUiModel(
                id = "SUN_SETTING",
                title = "Sun Setting",
                startMinutes = sunSettingStart,
                endMinutes = sunSettingEnd,
                isActiveNow = effectiveNowMinutes in sunSettingStart until sunSettingEnd
            )
        )

        val activeWindowId: String? = when {
            effectiveNowMinutes in fajrMin until sunriseMin -> "FAJR"
            effectiveNowMinutes in sunriseMin until dhuhrMin -> null
            effectiveNowMinutes in dhuhrMin until asrMin -> "DHUHR"
            effectiveNowMinutes in asrMin until maghribMin -> "ASR"
            effectiveNowMinutes in maghribMin until ishaMin -> "MAGHRIB"
            effectiveNowMinutes in ishaMin until islamicMidnightMin -> "ISHA"
            else -> null
        }

        val nextUpcomingId: String = when {
            effectiveNowMinutes < fajrMin -> "FAJR"
            effectiveNowMinutes < dhuhrMin -> "DHUHR"
            effectiveNowMinutes < asrMin -> "ASR"
            effectiveNowMinutes < maghribMin -> "MAGHRIB"
            effectiveNowMinutes < ishaMin -> "ISHA"
            else -> "FAJR"
        }

        val activeWindowRec = activeWindowId?.let { todayPrayerMap[it] }
        val isActiveWindowUnprayed = activeWindowId != null &&
            activeWindowRec?.isPrayed != true &&
            activeWindowRec?.completionStatus != PrayerCompletionStatus.MISSED_QADA.name

        val featuredId = if (isActiveWindowUnprayed) activeWindowId!! else nextUpcomingId
        val newlyExpiredQazaIds = mutableListOf<String>()

        val prayerItems = rawPrayers.map { (meta, pstMin) ->
            val id = meta.first
            val settingsKey = if (id == "DHUHR" && isFridaySheet) "JUMUAH" else id
            val settingEntity = settingsMap[settingsKey]
            val defaultUseFixedAdhan = settingsKey != "MAGHRIB"
            val defaultFixedAdhanMin = when (settingsKey) {
                "FAJR" -> 5 * 60
                "DHUHR", "JUMUAH" -> 13 * 60
                "ASR" -> 16 * 60 + 30
                "ISHA" -> 20 * 60 + 15
                else -> pstMin
            }
            val adhanOffset = settingEntity?.adhanOffsetMinutes ?: 0
            val useFixedAdhan = settingEntity?.useFixedAdhanTime ?: defaultUseFixedAdhan
            val fixedAdhanMin = settingEntity?.fixedAdhanTimeMinutes ?: defaultFixedAdhanMin
            val jamaahOffset = when (settingsKey) {
                "JUMUAH" -> jumuahOffsetSaved
                "DHUHR" -> dhuhrOffsetSaved
                else -> offsetMap[id] ?: when (id) {
                    "FAJR" -> 20
                    "MAGHRIB" -> 10
                    else -> 15
                }
            }
            val resolvedAdhanMin = if (useFixedAdhan) {
                fixedAdhanMin.coerceIn(0, 1439).coerceAtLeast(pstMin)
            } else {
                (pstMin + adhanOffset).coerceAtLeast(pstMin)
            }
            val useFixedJamaah = settingEntity?.useFixedTime ?: false
            val fixedJamaahMin = settingEntity?.fixedTimeMinutes ?: (resolvedAdhanMin + jamaahOffset)

            val rec = todayPrayerMap[id]
            val isPrayed = rec?.isPrayed == true
            val isMissedQadaStatus = rec?.completionStatus == PrayerCompletionStatus.MISSED_QADA.name
            val strictEndMin = strictEndMinutesMap[id] ?: islamicMidnightMin
            val windowEndEpochMs = sheetStartEpochMs + (strictEndMin * 60_000L)

            val isWindowExpiredUnprayed = !isPrayed && (
                (effectiveNowMinutes >= strictEndMin && windowEndEpochMs > firstLaunchEpochMs) ||
                    (effectiveNowMinutes >= pstMin && isMissedQadaStatus)
                )

            if (isWindowExpiredUnprayed && !isMissedQadaStatus) {
                newlyExpiredQazaIds.add(id)
            }

            val canMarkPrayedNow = effectiveNowMinutes >= pstMin || isWindowExpiredUnprayed || isMissedQadaStatus
            val status = when {
                isPrayed && rec?.completionStatus == PrayerCompletionStatus.PRAYED_LATE.name -> PrayerCompletionStatus.PRAYED_LATE
                isPrayed -> PrayerCompletionStatus.PRAYED_ON_TIME
                isWindowExpiredUnprayed -> PrayerCompletionStatus.MISSED_QADA
                else -> PrayerCompletionStatus.PENDING
            }

            PrayerItemUiModel(
                id = id,
                nameEnglish = meta.second,
                nameArabic = meta.third,
                pstMinutes = pstMin,
                adhanOffsetMinutes = adhanOffset,
                useFixedAdhanTime = useFixedAdhan,
                fixedAdhanTimeMinutes = fixedAdhanMin,
                jamaahOffsetMinutes = jamaahOffset,
                useFixedTime = useFixedJamaah,
                fixedTimeMinutes = fixedJamaahMin,
                isPrayed = isPrayed,
                isInJamaah = rec?.isInJamaah ?: true,
                isCurrent = isActiveWindowUnprayed && id == activeWindowId,
                isNext = !isActiveWindowUnprayed && id == nextUpcomingId,
                canMarkPrayed = canMarkPrayedNow,
                completionStatus = status,
                nagCountTriggered = rec?.nagCountTriggered ?: 0,
                settingsKey = settingsKey,
                isJumuah = (settingsKey == "JUMUAH"),
                endMinutes = strictEndMin,
                displayEndMinutes = displayEndMinutesMap[id] ?: strictEndMin,
                targetDateIso = effectiveDateIso
            )
        }

        // Between that night's calculated Islamic Midnight and Fajr, if that night's Isha is unprayed,
        // keep that night's Isha active on the Hero Card until Fajr (or until marked prayed).
        val previousNightCal = (activeSheetCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val previousNightIso = dateFormatter.format(previousNightCal.time)
        val previousNightCalc = PrayerTimeCalculator.calculateDailyPrayers(city, previousNightCal, calcConfig)
        val previousNightIshaRec = allPrayerRecords.firstOrNull {
            it.dateIso == previousNightIso && it.prayerId == "ISHA"
        }
        val isPostIslamicMidnightBeforeFajr = effectiveNowMinutes < fajrMin
        val isIshaMissedPastMidnight = isPostIslamicMidnightBeforeFajr &&
            previousNightIshaRec != null &&
            !previousNightIshaRec.isPrayed

        val ishaSetting = settingsMap["ISHA"]
        val prevIshaPst = previousNightCalc.ishaMinutes
        val prevIshaAdhanOffset = ishaSetting?.adhanOffsetMinutes ?: 0
        val prevIshaUseFixedAdhan = ishaSetting?.useFixedAdhanTime ?: true
        val prevIshaFixedAdhan = ishaSetting?.fixedAdhanTimeMinutes ?: (20 * 60 + 15)
        val prevIshaJamaahOffset = offsetMap["ISHA"] ?: 15
        val prevIshaUseFixedJamaah = ishaSetting?.useFixedTime ?: false
        val prevIshaResolvedAdhan = if (prevIshaUseFixedAdhan) {
            prevIshaFixedAdhan.coerceIn(0, 1439).coerceAtLeast(prevIshaPst)
        } else {
            (prevIshaPst + prevIshaAdhanOffset).coerceAtLeast(prevIshaPst)
        }
        val prevIshaFixedJamaah = ishaSetting?.fixedTimeMinutes ?: (prevIshaResolvedAdhan + prevIshaJamaahOffset)

        val unprayedNightIshaFeatured = if (isIshaMissedPastMidnight) {
            PrayerItemUiModel(
                id = "ISHA",
                nameEnglish = "Isha",
                nameArabic = "العشاء",
                pstMinutes = prevIshaPst,
                adhanOffsetMinutes = prevIshaAdhanOffset,
                useFixedAdhanTime = prevIshaUseFixedAdhan,
                fixedAdhanTimeMinutes = prevIshaFixedAdhan,
                jamaahOffsetMinutes = prevIshaJamaahOffset,
                useFixedTime = prevIshaUseFixedJamaah,
                fixedTimeMinutes = prevIshaFixedJamaah,
                isPrayed = false,
                isInJamaah = false,
                canMarkPrayed = true,
                isCurrent = true,
                isNext = false,
                completionStatus = PrayerCompletionStatus.MISSED_QADA,
                nagCountTriggered = previousNightIshaRec?.nagCountTriggered ?: 1,
                settingsKey = "ISHA",
                isJumuah = false,
                endMinutes = previousNightCalc.islamicMidnightMinutes,
                displayEndMinutes = previousNightCalc.islamicMidnightMinutes,
                targetDateIso = previousNightIso
            )
        } else {
            null
        }

        val featured = unprayedNightIshaFeatured
            ?: prayerItems.firstOrNull { it.id == featuredId }
            ?: prayerItems.first()
        val todayPrayersDone = prayerItems.count { it.isPrayed }
        val todayQadaCount = prayerItems.count { it.completionStatus == PrayerCompletionStatus.MISSED_QADA }
        val allTodayPrayed = todayPrayersDone == 5

        val strictWindowEndMin = strictEndMinutesMap[featured.id] ?: islamicMidnightMin
        val featuredPstFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(featured.pstMinutes)
        val featuredAdhanFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(featured.adhanMinutes)
        val featuredJamaahFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(featured.jamaahMinutes)
        val featuredDisplayEndFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(featured.displayEndMinutes)
        val isFeaturedJumuah = featured.settingsKey == "JUMUAH"
        val jamaahLabelPrefix = terms.congregationLabel(isFeaturedJumuah)

        val lockScreenStageTime = "Starts $featuredPstFormatted • ${terms.adhan} $featuredAdhanFormatted • Ends $featuredDisplayEndFormatted"
        val heroHeaderLabel: String
        val heroJamaahPill: String
        val windowEndFormatted: String
        val adhanCheckpointFrac: Float
        val jamaahCheckpointFrac: Float

        if (isActiveWindowUnprayed) {
            heroHeaderLabel = "CURRENT PRAYER"
            heroJamaahPill = "$jamaahLabelPrefix $featuredJamaahFormatted"
            windowEndFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(strictWindowEndMin)
            val totalWindowSec = ((strictWindowEndMin - featured.pstMinutes) * 60).coerceAtLeast(60)
            val rawAdhanFrac = (((featured.adhanMinutes - featured.pstMinutes) * 60).toFloat() / totalWindowSec.toFloat()).coerceIn(0.14f, 0.70f)
            val rawJamaahFrac = (((featured.jamaahMinutes - featured.pstMinutes) * 60).toFloat() / totalWindowSec.toFloat())
                .coerceIn((rawAdhanFrac + 0.16f).coerceAtMost(0.86f), 0.86f)
            adhanCheckpointFrac = rawAdhanFrac
            jamaahCheckpointFrac = rawJamaahFrac
        } else {
            val nextPstMin = if (featured.id == "FAJR" && effectiveNowMinutes >= ishaMin) featured.pstMinutes + 1440 else featured.pstMinutes
            val nextAdhanMin = if (featured.id == "FAJR" && effectiveNowMinutes >= ishaMin) featured.adhanMinutes + 1440 else featured.adhanMinutes
            val nextJamaahMin = if (featured.id == "FAJR" && effectiveNowMinutes >= ishaMin) featured.jamaahMinutes + 1440 else featured.jamaahMinutes
            val nextWindowEndMin = if (featured.id == "FAJR" && effectiveNowMinutes >= ishaMin) strictWindowEndMin + 1440 else strictWindowEndMin
            val fullSpanSec = ((nextWindowEndMin - nextPstMin) * 60).coerceAtLeast(60)
            val rawAdhanFrac = (((nextAdhanMin - nextPstMin) * 60).toFloat() / fullSpanSec.toFloat()).coerceIn(0.24f, 0.66f)
            val rawJamaahFrac = (((nextJamaahMin - nextPstMin) * 60).toFloat() / fullSpanSec.toFloat())
                .coerceIn((rawAdhanFrac + 0.18f).coerceAtMost(0.84f), 0.84f)
            adhanCheckpointFrac = rawAdhanFrac
            jamaahCheckpointFrac = rawJamaahFrac
            windowEndFormatted = featuredAdhanFormatted

            if (isIshaMissedPastMidnight) {
                val prevNightMidnightStr = PrayerTimeCalculator.formatMinutesTo12Hour(previousNightCalc.islamicMidnightMinutes)
                heroHeaderLabel = "LATE NIGHT ISHA • BEFORE FAJR"
                heroJamaahPill = "Islamic Midnight $prevNightMidnightStr"
            } else {
                heroHeaderLabel = "UPCOMING PRAYER"
                heroJamaahPill = "$jamaahLabelPrefix $featuredJamaahFormatted"
            }
        }

        val tomorrowSheetCal = (activeSheetCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val combinedSchedules: List<PrayerWindowSchedule> = ExactPrayerAlarmScheduler.buildSchedulesForDate(
            city = city,
            sheetCal = activeSheetCal,
            calcConfig = calcConfig,
            settingsMap = settingsMap,
            allRecords = allPrayerRecords
        ) + ExactPrayerAlarmScheduler.buildSchedulesForDate(
            city = city,
            sheetCal = tomorrowSheetCal,
            calcConfig = calcConfig,
            settingsMap = settingsMap,
            allRecords = allPrayerRecords
        )
        val nextPrayerEventSnapshot = NextPrayerEventResolver.resolve(
            nowMs = nowEpochMs,
            schedules = combinedSchedules,
            terms = terms,
            afterPrayedMode = afterPrayedMode,
            dismissedEventKey = dismissedEventKey,
            snoozeUntilEpochMs = snoozeUntilEpochMs,
            timeZone = cityTz
        )

        val liveContext = LiveCountdownContext(
            cityTimeZoneId = cityTz.id,
            sheetStartEpochMs = sheetStartEpochMs,
            featuredPrayer = featured,
            isFeaturedPrayerActiveWindow = isActiveWindowUnprayed,
            isIshaMissedAfterMidnight = isIshaMissedPastMidnight,
            fajrMinutes = fajrMin,
            ishaMinutes = ishaMin,
            islamicMidnightMinutes = islamicMidnightMin,
            previousNightIslamicMidnightMinutes = previousNightCalc.islamicMidnightMinutes,
            strictWindowEndMinutes = strictWindowEndMin,
            urgentEndWindowMinutes = urgentEndWindowMinutes,
            preJamaahAlertMinutes = preJamaahAlertMinutes,
            terms = terms,
            nextPrayerEvent = nextPrayerEventSnapshot
        )
        val initialLive = computeLiveCountdown(liveContext, nowEpochMs)

        val nextBoundaryEpochMs = computeNextBoundaryEpochMs(
            nowEpochMs = nowEpochMs,
            sheetStartEpochMs = sheetStartEpochMs,
            prayers = prayerItems,
            solarWarnings = solarWarningItems,
            calcTimes = calcTimes,
            nextPrayerEvent = nextPrayerEventSnapshot,
            snoozeUntilEpochMs = snoozeUntilEpochMs,
            urgentEndWindowMinutes = urgentEndWindowMinutes
        )

        return ActivePrayerWindowResolution(
            activeSheetCal = activeSheetCal,
            cityTimeZone = cityTz,
            effectiveDateIso = effectiveDateIso,
            effectiveNowMinutes = effectiveNowMinutes,
            isFridayActiveSheet = isFridaySheet,
            calcTimes = calcTimes,
            dynamicDayBadgeText = dynamicDayBadgeText,
            hijriDateText = PrayerTimeCalculator.getApproximateHijriDateString(
                calendar = nowCal,
                dayOffset = hijriDayOffset
            ),
            gregorianDateText = displayDateFormatter.format(nowCal.time),
            sunriseTimeFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(sunriseMin),
            islamicMidnightFormatted = islamicMidnightFormatted,
            heroSolarBadgeText = dynamicHeroSolarBadge,
            prayers = prayerItems,
            newlyExpiredQazaPrayerIds = newlyExpiredQazaIds,
            solarWarnings = solarWarningItems,
            featuredPrayer = featured,
            isFeaturedPrayerActiveWindow = isActiveWindowUnprayed,
            isIshaMissedAfterMidnight = isIshaMissedPastMidnight,
            isAllTodayPrayersCompleted = allTodayPrayed,
            todayPrayersCompleted = todayPrayersDone,
            todayQadaCount = todayQadaCount,
            heroHeaderStatusLabel = heroHeaderLabel,
            heroJamaahPillText = heroJamaahPill,
            lockScreenStageTimeText = lockScreenStageTime,
            prayerWindowEndTimeFormatted = windowEndFormatted,
            adhanCheckpointFraction = adhanCheckpointFrac,
            jamaahCheckpointFraction = jamaahCheckpointFrac,
            activeIconPrayerSlot = LauncherIconManager.resolvePrayerIconSlot(nowTotalMinutes, initialCalc),
            nextPrayerEvent = nextPrayerEventSnapshot,
            liveCountdownContext = liveContext,
            initialLiveCountdown = initialLive,
            nextBoundaryEpochMs = nextBoundaryEpochMs
        )
    }

    /**
     * Lightweight 1 Hz computation that derives ONLY ticking countdown text, clock seconds,
     * blink phrases, and progress fractions from [context] and [nowEpochMs].
     * Never touches Room records, analytics, or solar tables.
     */
    fun computeLiveCountdown(
        context: LiveCountdownContext,
        nowEpochMs: Long
    ): LiveCountdownUiState {
        val cityTz = TimeZone.getTimeZone(context.cityTimeZoneId)
        val nowCal = Calendar.getInstance(cityTz).apply { timeInMillis = nowEpochMs }
        val clockFormatter = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = cityTz }
        val currentTimeFormatted = clockFormatter.format(Date(nowEpochMs))
        val currentClockSeconds = nowCal.get(Calendar.SECOND)

        val featured = context.featuredPrayer
            ?: return LiveCountdownUiState(
                currentTimeFormatted = currentTimeFormatted,
                currentClockSeconds = currentClockSeconds
            )

        val effectiveNowSeconds = ((nowEpochMs - context.sheetStartEpochMs) / 1_000L).toInt()
        val effectiveNowMinutes = effectiveNowSeconds / 60

        val terms = context.terms
        val isFeaturedJumuah = featured.settingsKey == "JUMUAH"
        val jamaahLabelPrefix = terms.congregationLabel(isFeaturedJumuah)
        val jamaahUpperLabel = terms.congregationUpper(isFeaturedJumuah)
        val featuredPstFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(featured.pstMinutes)
        val featuredAdhanFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(featured.adhanMinutes)
        val featuredJamaahFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(featured.jamaahMinutes)

        val isJamaahPassed: Boolean
        val isUrgentEnd: Boolean
        val heroLeftLabel: String
        val heroLeftValue: String
        val heroCountdownSubtitleText: String
        val heroCountdownBlinkPhrases: List<String>
        val jamaahBadgeText: String
        val primaryRightTimer: String
        val progressLeftLabel: String
        val progressRightLabel: String
        val elapsedJamaahFormatted: String
        val elapsedSinceJamaahMin: Int
        val remainingUntilEndMin: Int
        val minutesToNextPrayer: Int
        val minutesToJamaah: Int
        val isSnoozeAllowedNow: Boolean
        val progressFraction: Float
        val lockScreenBlinkPhrases: List<String>

        if (context.isFeaturedPrayerActiveWindow) {
            heroCountdownBlinkPhrases = emptyList()
            val windowStartSec = featured.pstMinutes * 60
            val adhanSec = featured.adhanMinutes * 60
            val jamaahSec = featured.jamaahMinutes * 60
            val windowEndSec = context.strictWindowEndMinutes * 60
            val postJamaah10mSec = jamaahSec + (10 * 60)

            val totalWindowSec = (windowEndSec - windowStartSec).coerceAtLeast(60)
            val elapsedSincePstSec = (effectiveNowSeconds - windowStartSec).coerceAtLeast(0)
            val remainingWindowSec = (windowEndSec - effectiveNowSeconds).coerceAtLeast(0)
            val remainingWindowFormatted = formatHoursMinutesSeconds(remainingWindowSec)

            progressFraction = (elapsedSincePstSec.toFloat() / totalWindowSec.toFloat()).coerceIn(0f, 1f)
            val pctElapsed = (progressFraction * 100).toInt()
            progressRightLabel = "$pctElapsed% elapsed"

            remainingUntilEndMin = (remainingWindowSec + 59) / 60
            minutesToNextPrayer = remainingUntilEndMin
            isUrgentEnd = remainingUntilEndMin <= context.urgentEndWindowMinutes

            val postJamaahTotalSec = (windowEndSec - jamaahSec).coerceAtLeast(60)
            val halfwayPostJamaahSec = jamaahSec + (postJamaahTotalSec / 2)

            if (effectiveNowSeconds >= postJamaah10mSec) {
                isJamaahPassed = true
                val elapsedJamaahSec = (effectiveNowSeconds - jamaahSec).coerceAtLeast(0)
                elapsedSinceJamaahMin = (elapsedJamaahSec / 60).coerceAtLeast(10)
                elapsedJamaahFormatted = formatHoursMinutesSeconds(elapsedJamaahSec)
                minutesToJamaah = 0
                isSnoozeAllowedNow = true

                val isPastHalfway = effectiveNowSeconds >= halfwayPostJamaahSec
                val screen2PostJamaahText = if (isPastHalfway) {
                    "$remainingWindowFormatted until ${featured.nameEnglish} ends"
                } else {
                    "$elapsedJamaahFormatted passed"
                }
                val screen1PostJamaahPrimary = if (isPastHalfway) {
                    "$remainingWindowFormatted remaining until ${featured.nameEnglish} end"
                } else {
                    "$elapsedJamaahFormatted passed since $jamaahLabelPrefix"
                }

                jamaahBadgeText = screen2PostJamaahText
                heroLeftLabel = "$jamaahUpperLabel TIME"
                heroLeftValue = featuredJamaahFormatted
                heroCountdownSubtitleText = screen2PostJamaahText
                primaryRightTimer = screen2PostJamaahText
                progressLeftLabel = if (isUrgentEnd) {
                    "URGENT: $remainingWindowFormatted remaining until ${featured.nameEnglish} end"
                } else {
                    screen1PostJamaahPrimary
                }
                lockScreenBlinkPhrases = listOf(
                    screen1PostJamaahPrimary,
                    "${terms.adhan} was $featuredAdhanFormatted",
                    "$jamaahLabelPrefix was $featuredJamaahFormatted"
                )
            } else if (effectiveNowSeconds >= jamaahSec) {
                isJamaahPassed = true
                val elapsedJamaahSec = (effectiveNowSeconds - jamaahSec).coerceAtLeast(0)
                elapsedSinceJamaahMin = (elapsedJamaahSec / 60).coerceAtLeast(1)
                elapsedJamaahFormatted = formatHoursMinutesSeconds(elapsedJamaahSec)
                minutesToJamaah = 0
                isSnoozeAllowedNow = true

                val isPastHalfway = effectiveNowSeconds >= halfwayPostJamaahSec
                val screen2PostJamaahText = if (isPastHalfway) {
                    "$remainingWindowFormatted until ${featured.nameEnglish} ends"
                } else {
                    "$elapsedJamaahFormatted passed"
                }
                val screen1PostJamaahPrimary = if (isPastHalfway) {
                    "$remainingWindowFormatted remaining until ${featured.nameEnglish} end"
                } else {
                    "$elapsedJamaahFormatted passed since $jamaahLabelPrefix"
                }

                jamaahBadgeText = screen2PostJamaahText
                heroLeftLabel = "$jamaahUpperLabel TIME"
                heroLeftValue = featuredJamaahFormatted
                heroCountdownSubtitleText = screen2PostJamaahText
                primaryRightTimer = screen2PostJamaahText
                progressLeftLabel = screen1PostJamaahPrimary
                lockScreenBlinkPhrases = listOf(
                    screen1PostJamaahPrimary,
                    "${terms.adhan} was $featuredAdhanFormatted",
                    "$jamaahLabelPrefix was $featuredJamaahFormatted"
                )
            } else if (effectiveNowSeconds < adhanSec) {
                isJamaahPassed = false
                elapsedSinceJamaahMin = 0
                elapsedJamaahFormatted = "0m 00s"
                val untilAdhanSec = (adhanSec - effectiveNowSeconds).coerceAtLeast(0)
                val untilJamaahSec = (jamaahSec - effectiveNowSeconds).coerceAtLeast(0)
                minutesToJamaah = (untilJamaahSec + 59) / 60
                isSnoozeAllowedNow = minutesToJamaah <= context.preJamaahAlertMinutes
                val untilAdhanTimer = formatHoursMinutesSeconds(untilAdhanSec)
                val untilJamaahTimer = formatHoursMinutesSeconds(untilJamaahSec)
                val elapsedPstTimer = formatHoursMinutesSeconds(elapsedSincePstSec)

                jamaahBadgeText = "${terms.adhan} in $untilAdhanTimer"
                heroLeftLabel = "${terms.adhanUpper} TIME"
                heroLeftValue = featuredAdhanFormatted
                heroCountdownSubtitleText = "${terms.adhan} in $untilAdhanTimer"
                primaryRightTimer = "${terms.adhan} in $untilAdhanTimer"
                progressLeftLabel = "$untilAdhanTimer remaining before ${terms.adhan}"
                lockScreenBlinkPhrases = listOf(
                    "${featured.nameEnglish} started ($elapsedPstTimer passed)",
                    "${terms.adhan} in $untilAdhanTimer",
                    "$jamaahLabelPrefix in $untilJamaahTimer"
                )
            } else {
                isJamaahPassed = false
                elapsedSinceJamaahMin = 0
                elapsedJamaahFormatted = "0m 00s"
                val untilJamaahSec = (jamaahSec - effectiveNowSeconds).coerceAtLeast(0)
                minutesToJamaah = (untilJamaahSec + 59) / 60
                isSnoozeAllowedNow = minutesToJamaah <= context.preJamaahAlertMinutes
                val untilJamaahTimer = formatHoursMinutesSeconds(untilJamaahSec)
                val postAdhanSwitchSec = adhanSec + (3 * 60)
                val showJamaahOnLeft = effectiveNowSeconds >= postAdhanSwitchSec

                jamaahBadgeText = "${minutesToJamaah}m until $jamaahLabelPrefix"
                heroLeftLabel = if (showJamaahOnLeft) "$jamaahUpperLabel TIME" else "${terms.adhanUpper} TIME"
                heroLeftValue = if (showJamaahOnLeft) featuredJamaahFormatted else featuredAdhanFormatted
                heroCountdownSubtitleText = "$jamaahLabelPrefix in $untilJamaahTimer"
                primaryRightTimer = "$jamaahLabelPrefix in $untilJamaahTimer"
                progressLeftLabel = "$untilJamaahTimer remaining before $jamaahLabelPrefix"
                lockScreenBlinkPhrases = listOf("$jamaahLabelPrefix in $untilJamaahTimer")
            }
        } else {
            isJamaahPassed = false
            isUrgentEnd = false
            elapsedSinceJamaahMin = 0
            elapsedJamaahFormatted = "0m 00s"
            isSnoozeAllowedNow = false
            progressFraction = 0f
            progressRightLabel = "0% loaded"

            val nextPstMin = if (featured.id == "FAJR" && effectiveNowMinutes >= context.ishaMinutes) {
                featured.pstMinutes + 1440
            } else {
                featured.pstMinutes
            }
            val nextAdhanMin = if (featured.id == "FAJR" && effectiveNowMinutes >= context.ishaMinutes) {
                featured.adhanMinutes + 1440
            } else {
                featured.adhanMinutes
            }
            val nextJamaahMin = if (featured.id == "FAJR" && effectiveNowMinutes >= context.ishaMinutes) {
                featured.jamaahMinutes + 1440
            } else {
                featured.jamaahMinutes
            }

            val untilNextPstSec = (nextPstMin * 60 - effectiveNowSeconds).coerceAtLeast(0)
            val untilAdhanSec = (nextAdhanMin * 60 - effectiveNowSeconds).coerceAtLeast(0)
            val untilJamaahSec = (nextJamaahMin * 60 - effectiveNowSeconds).coerceAtLeast(0)

            minutesToNextPrayer = (untilNextPstSec + 59) / 60
            minutesToJamaah = (untilJamaahSec + 59) / 60
            remainingUntilEndMin = minutesToNextPrayer

            val untilNextPstWithSec = formatHoursMinutesSeconds(untilNextPstSec)
            val untilAdhanWithSec = formatHoursMinutesSeconds(untilAdhanSec)
            val untilJamaahWithSec = formatHoursMinutesSeconds(untilJamaahSec)

            if (context.isIshaMissedAfterMidnight) {
                val prevNightMidnightStr = PrayerTimeCalculator.formatMinutesTo12Hour(
                    context.previousNightIslamicMidnightMinutes
                )
                val untilFajrSec = (context.fajrMinutes * 60 - effectiveNowSeconds).coerceAtLeast(0)
                val untilFajrTimer = formatHoursMinutesSeconds(untilFajrSec)
                jamaahBadgeText = "Fajr in $untilFajrTimer"
                heroLeftLabel = "ISLAMIC MIDNIGHT"
                heroLeftValue = prevNightMidnightStr
                heroCountdownSubtitleText = "Fajr in $untilFajrTimer"
                primaryRightTimer = "Fajr in $untilFajrTimer"
                progressLeftLabel = "Islamic Midnight was $prevNightMidnightStr • Fajr in $untilFajrTimer"
                heroCountdownBlinkPhrases = emptyList()
                lockScreenBlinkPhrases = listOf(
                    "Isha unprayed • Fajr in $untilFajrTimer",
                    "Islamic Midnight was $prevNightMidnightStr",
                    "Mark Isha prayed before Fajr"
                )
            } else {
                jamaahBadgeText = "Next prayer in $untilNextPstWithSec"
                heroLeftLabel = "STARTS AT"
                heroLeftValue = featuredPstFormatted
                heroCountdownSubtitleText = "Next prayer in $untilNextPstWithSec"
                primaryRightTimer = "Next prayer in $untilNextPstWithSec"
                progressLeftLabel = "$untilNextPstWithSec remaining until ${featured.nameEnglish}"
                heroCountdownBlinkPhrases = buildUpcomingHeroBlinkItems(
                    untilPrayerText = untilNextPstWithSec,
                    untilAdhanText = untilAdhanWithSec,
                    untilJamaahText = untilJamaahWithSec,
                    terms = terms,
                    isJumuah = isFeaturedJumuah
                )
                lockScreenBlinkPhrases = listOf(
                    "Prayer in $untilNextPstWithSec",
                    "${terms.adhan} in $untilAdhanWithSec",
                    "$jamaahLabelPrefix in $untilJamaahWithSec"
                )
            }
        }

        val nextEvent = context.nextPrayerEvent
        val lockPreviewCountdown: String
        val lockPreviewFrac: Float
        val lockPreviewPct: Int
        if (nextEvent != null) {
            val (pct, frac, remSec) = NextPrayerEventResolver.computeSegmentProgress(
                nowMs = nowEpochMs,
                segmentStartEpochMs = nextEvent.segmentStartEpochMs,
                targetEpochMs = nextEvent.targetEpochMs
            )
            lockPreviewPct = pct
            lockPreviewFrac = frac
            lockPreviewCountdown = "In ${formatHoursMinutesSeconds(remSec)}"
        } else {
            lockPreviewPct = 0
            lockPreviewFrac = 0f
            lockPreviewCountdown = heroCountdownSubtitleText
        }

        val heroProgressFraction = when {
            context.isFeaturedPrayerActiveWindow -> progressFraction.coerceIn(0.03f, 1f)
            !context.isIshaMissedAfterMidnight && nextEvent != null -> lockPreviewFrac.coerceIn(0f, 1f)
            else -> 0f
        }
        val resolvedProgressRightLabel = when {
            context.isFeaturedPrayerActiveWindow -> progressRightLabel
            !context.isIshaMissedAfterMidnight && nextEvent != null -> "$lockPreviewPct% loaded"
            else -> progressRightLabel
        }

        return LiveCountdownUiState(
            currentTimeFormatted = currentTimeFormatted,
            currentClockSeconds = currentClockSeconds,
            heroCountdownSubtitleText = heroCountdownSubtitleText,
            heroCountdownBlinkItems = heroCountdownBlinkPhrases,
            heroProgressFraction = heroProgressFraction,
            isJamaahTimePassed = isJamaahPassed,
            isUrgentEndOfWindow = isUrgentEnd,
            heroLeftTimeLabel = heroLeftLabel,
            heroLeftTimeValue = heroLeftValue,
            jamaahStatusBadgeText = jamaahBadgeText,
            primaryRightTimerText = primaryRightTimer,
            progressLeftLabelText = progressLeftLabel,
            progressRightLabelText = resolvedProgressRightLabel,
            elapsedSinceJamaahFormatted = elapsedJamaahFormatted,
            minutesElapsedSinceJamaah = elapsedSinceJamaahMin,
            minutesRemainingUntilPrayerEnds = remainingUntilEndMin,
            minutesUntilNextPrayer = minutesToNextPrayer,
            minutesUntilJamaah = minutesToJamaah,
            isSnoozeEnabled = isSnoozeAllowedNow,
            notificationProgressFraction = progressFraction,
            lockScreenBlinkItems = lockScreenBlinkPhrases,
            lockPreviewCountdownText = lockPreviewCountdown,
            lockPreviewProgressFraction = lockPreviewFrac,
            lockPreviewProgressPercent = lockPreviewPct
        )
    }

    /**
     * Computes the earliest future timestamp where `dashboardState` needs a structural refresh
     * (prayer stage transitions, Makruh windows, Islamic/civil midnight, or snooze expiry).
     */
    private fun computeNextBoundaryEpochMs(
        nowEpochMs: Long,
        sheetStartEpochMs: Long,
        prayers: List<PrayerItemUiModel>,
        solarWarnings: List<SolarWarningItemUiModel>,
        calcTimes: CalculatedPrayerTimes,
        nextPrayerEvent: NextPrayerEventSnapshot?,
        snoozeUntilEpochMs: Long,
        urgentEndWindowMinutes: Int
    ): Long {
        val candidates = mutableListOf<Long>()
        fun addMin(minutesFromSheetStart: Int) {
            val epoch = sheetStartEpochMs + minutesFromSheetStart * 60_000L
            if (epoch > nowEpochMs) candidates.add(epoch)
        }

        prayers.forEach { p ->
            addMin(p.pstMinutes)
            addMin(p.adhanMinutes)
            addMin(p.adhanMinutes + 3)
            addMin(p.jamaahMinutes)
            addMin(p.jamaahMinutes + 10)
            addMin(p.endMinutes)
            if (urgentEndWindowMinutes > 0) {
                addMin(p.endMinutes - urgentEndWindowMinutes)
            }
        }
        solarWarnings.forEach { sw ->
            addMin(sw.startMinutes)
            addMin(sw.endMinutes)
        }
        addMin(calcTimes.sunriseMinutes)
        addMin(calcTimes.dhuhrMinutes - 30)
        addMin(calcTimes.ishaMinutes + 30)
        addMin(calcTimes.islamicMidnightMinutes)
        addMin(1440) // Civil midnight

        if (nextPrayerEvent != null && nextPrayerEvent.targetEpochMs > nowEpochMs) {
            candidates.add(nextPrayerEvent.targetEpochMs)
        }
        if (snoozeUntilEpochMs > nowEpochMs) {
            candidates.add(snoozeUntilEpochMs)
        }

        val earliest = candidates.minOrNull() ?: (nowEpochMs + 15 * 60_000L)
        return earliest.coerceAtLeast(nowEpochMs + 1_000L)
    }

    companion object {
        private val ARABIC_DAYS = mapOf(
            Calendar.SUNDAY to "الأحد",
            Calendar.MONDAY to "الإثنين",
            Calendar.TUESDAY to "الثلاثاء",
            Calendar.WEDNESDAY to "الأربعاء",
            Calendar.THURSDAY to "الخميس",
            Calendar.FRIDAY to "الجمعة",
            Calendar.SATURDAY to "السبت"
        )

        fun formatHoursMinutesSeconds(totalSeconds: Int): String {
            val clamped = totalSeconds.coerceAtLeast(0)
            val hours = clamped / 3600
            val mins = (clamped % 3600) / 60
            val secs = clamped % 60
            return if (hours > 0) {
                String.format(Locale.US, "%dh %02dm %02ds", hours, mins, secs)
            } else {
                String.format(Locale.US, "%dm %02ds", mins, secs)
            }
        }

        fun buildUpcomingHeroBlinkItems(
            untilPrayerText: String,
            untilAdhanText: String,
            untilJamaahText: String,
            terms: IslamicTerms,
            isJumuah: Boolean = false
        ): List<String> {
            val congregation = terms.congregationLabel(isJumuah)
            return listOf(
                "Next prayer in $untilPrayerText",
                "Next ${terms.adhan} in $untilAdhanText",
                "Next $congregation in $untilJamaahText"
            )
        }
    }
}

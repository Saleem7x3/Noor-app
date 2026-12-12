package com.creationers.noorprayer

import com.creationers.noorprayer.data.AthkaarLogEntity
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.data.PrayerRecordEntity
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.domain.usecase.AthkaarUseCase
import com.creationers.noorprayer.domain.usecase.ComputeAnalyticsUseCase
import com.creationers.noorprayer.domain.usecase.OnboardingCatchUpChoice
import com.creationers.noorprayer.domain.usecase.PrayerCatchUpUseCase
import com.creationers.noorprayer.domain.usecase.ResolveActivePrayerWindowUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class PrayerUseCasesTest {

    private val resolveWindowUseCase = ResolveActivePrayerWindowUseCase()
    private val computeAnalyticsUseCase = ComputeAnalyticsUseCase()
    private val catchUpUseCase = PrayerCatchUpUseCase()
    private val athkaarUseCase = AthkaarUseCase()

    private val london = CityLocation("london", "London", "United Kingdom", 51.5072, -0.1276, 0.0)
    private val defaultConfig = PrayerCalculationConfig()

    private fun calendarAt(city: CityLocation, year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Calendar {
        return PrayerTimeCalculator.getCalendarForCity(city).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, 0)
        }
    }

    @Test
    fun `midnight to Fajr late-night Isha rollover keeps unprayed previous Isha active until marked prayed`() {
        // 02:30 AM in London on 2026-01-15 (past Islamic midnight ~11:55 PM, well before winter Fajr ~06:05 AM)
        val nowCal = calendarAt(london, 2026, Calendar.JANUARY, 15, 2, 30, 15)
        val yesterdayIso = "2026-01-14"
        val unprayedIsha = PrayerRecordEntity(
            dateIso = yesterdayIso,
            prayerId = "ISHA",
            isPrayed = false,
            isInJamaah = false,
            completedAtMillis = 0L,
            completionStatus = PrayerCompletionStatus.MISSED_QADA.name
        )

        val resolution = resolveWindowUseCase.resolve(
            city = london,
            calcConfig = defaultConfig,
            nowCal = nowCal,
            settingsList = emptyList(),
            allPrayerRecords = listOf(unprayedIsha),
            terms = IslamicTerms.International,
            firstLaunchEpochMs = nowCal.timeInMillis - 24 * 3600_000L,
            hijriDayOffset = 0,
            urgentEndWindowMinutes = 15,
            preJamaahAlertMinutes = 15,
            afterPrayedMode = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST,
            dismissedEventKey = null,
            snoozeUntilEpochMs = 0L
        )

        assertTrue("Expected late-night unprayed Isha rollover", resolution.isIshaMissedAfterMidnight)
        assertEquals("ISHA", resolution.featuredPrayer.id)
        assertEquals(yesterdayIso, resolution.featuredPrayer.targetDateIso)
        assertEquals("LATE NIGHT ISHA • BEFORE FAJR", resolution.heroHeaderStatusLabel)
        assertTrue(resolution.featuredPrayer.canMarkPrayed)

        // Once yesterday's Isha is marked prayed, hero must advance to upcoming Fajr
        val prayedIsha = unprayedIsha.copy(isPrayed = true, completionStatus = PrayerCompletionStatus.PRAYED_LATE.name)
        val resolvedAfterPrayed = resolveWindowUseCase.resolve(
            city = london,
            calcConfig = defaultConfig,
            nowCal = nowCal,
            settingsList = emptyList(),
            allPrayerRecords = listOf(prayedIsha),
            terms = IslamicTerms.International,
            firstLaunchEpochMs = nowCal.timeInMillis - 24 * 3600_000L,
            hijriDayOffset = 0,
            urgentEndWindowMinutes = 15,
            preJamaahAlertMinutes = 15,
            afterPrayedMode = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST,
            dismissedEventKey = null,
            snoozeUntilEpochMs = 0L
        )

        assertFalse(resolvedAfterPrayed.isIshaMissedAfterMidnight)
        assertEquals("FAJR", resolvedAfterPrayed.featuredPrayer.id)
        assertEquals("UPCOMING PRAYER", resolvedAfterPrayed.heroHeaderStatusLabel)
    }

    @Test
    fun `auto Qaza detection respects firstLaunchEpochMs guard and detects newly expired windows`() {
        // 16:30 PM on 2026-03-15 in London -> Fajr & Dhuhr have already ended, Asr is open
        val nowCal = calendarAt(london, 2026, Calendar.MARCH, 15, 16, 30, 0)

        // Case 1: User just installed/launched the app right now -> prior prayers stay PENDING
        val freshInstallResolution = resolveWindowUseCase.resolve(
            city = london,
            calcConfig = defaultConfig,
            nowCal = nowCal,
            settingsList = emptyList(),
            allPrayerRecords = emptyList(),
            terms = IslamicTerms.International,
            firstLaunchEpochMs = nowCal.timeInMillis,
            hijriDayOffset = 0,
            urgentEndWindowMinutes = 15,
            preJamaahAlertMinutes = 15,
            afterPrayedMode = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST,
            dismissedEventKey = null,
            snoozeUntilEpochMs = 0L
        )

        val freshFajr = freshInstallResolution.prayers.first { it.id == "FAJR" }
        assertEquals(PrayerCompletionStatus.PENDING, freshFajr.completionStatus)
        assertTrue(freshInstallResolution.newlyExpiredQazaPrayerIds.isEmpty())

        // Case 2: App was already installed yesterday -> expired unprayed Fajr & Dhuhr auto-detect as MISSED_QADA
        val returningUserResolution = resolveWindowUseCase.resolve(
            city = london,
            calcConfig = defaultConfig,
            nowCal = nowCal,
            settingsList = emptyList(),
            allPrayerRecords = emptyList(),
            terms = IslamicTerms.International,
            firstLaunchEpochMs = nowCal.timeInMillis - 24 * 3600_000L,
            hijriDayOffset = 0,
            urgentEndWindowMinutes = 15,
            preJamaahAlertMinutes = 15,
            afterPrayedMode = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST,
            dismissedEventKey = null,
            snoozeUntilEpochMs = 0L
        )

        val returningFajr = returningUserResolution.prayers.first { it.id == "FAJR" }
        val returningDhuhr = returningUserResolution.prayers.first { it.id == "DHUHR" }
        assertEquals(PrayerCompletionStatus.MISSED_QADA, returningFajr.completionStatus)
        assertEquals(PrayerCompletionStatus.MISSED_QADA, returningDhuhr.completionStatus)
        assertTrue("FAJR" in returningUserResolution.newlyExpiredQazaPrayerIds)
        assertTrue("DHUHR" in returningUserResolution.newlyExpiredQazaPrayerIds)
    }

    @Test
    fun `live countdown ticks seconds cleanly without altering heavy dashboard context`() {
        val nowCal = calendarAt(london, 2026, Calendar.MARCH, 15, 16, 30, 10)
        val resolution = resolveWindowUseCase.resolve(
            city = london,
            calcConfig = defaultConfig,
            nowCal = nowCal,
            settingsList = emptyList(),
            allPrayerRecords = emptyList(),
            terms = IslamicTerms.International,
            firstLaunchEpochMs = nowCal.timeInMillis - 24 * 3600_000L,
            hijriDayOffset = 0,
            urgentEndWindowMinutes = 15,
            preJamaahAlertMinutes = 15,
            afterPrayedMode = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST,
            dismissedEventKey = null,
            snoozeUntilEpochMs = 0L
        )

        val tick0 = resolveWindowUseCase.computeLiveCountdown(resolution.liveCountdownContext, nowCal.timeInMillis)
        val tick5 = resolveWindowUseCase.computeLiveCountdown(resolution.liveCountdownContext, nowCal.timeInMillis + 5_000L)

        assertEquals(10, tick0.currentClockSeconds)
        assertEquals(15, tick5.currentClockSeconds)
        assertTrue(tick0.heroCountdownSubtitleText != tick5.heroCountdownSubtitleText)
    }

    @Test
    fun `analytics Ignore Prior Days mutes unlogged earlier cells and computes streak jamaah and consistency accurately`() {
        val tz = PrayerTimeCalculator.getTimeZoneForCity(london)
        val sheetCal = calendarAt(london, 2026, Calendar.MARCH, 15, 16, 0, 0)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val todayIso = fmt.format(sheetCal.time) // 2026-03-15
        val yesterdayIso = "2026-03-14"
        val twoDaysAgoIso = "2026-03-13"

        // Yesterday: 5/5 prayed (4 Jama'ah, 1 Solo)
        val yesterdayRecords = listOf("FAJR", "DHUHR", "ASR", "MAGHRIB", "ISHA").mapIndexed { idx, id ->
            PrayerRecordEntity(
                dateIso = yesterdayIso,
                prayerId = id,
                isPrayed = true,
                isInJamaah = idx < 4,
                completedAtMillis = sheetCal.timeInMillis - 86_400_000L,
                completionStatus = PrayerCompletionStatus.PRAYED_ON_TIME.name
            )
        }
        // Today: 2 prayed in Jama'ah, 1 missed Qaza, 2 upcoming
        val todayPrayers = listOf(
            PrayerItemUiModel("FAJR", "Fajr", "الفجر", 300, isPrayed = true, isInJamaah = true, canMarkPrayed = true, completionStatus = PrayerCompletionStatus.PRAYED_ON_TIME),
            PrayerItemUiModel("DHUHR", "Dhuhr", "الظهر", 740, isPrayed = true, isInJamaah = true, canMarkPrayed = true, completionStatus = PrayerCompletionStatus.PRAYED_ON_TIME),
            PrayerItemUiModel("ASR", "Asr", "العصر", 930, isPrayed = false, isInJamaah = false, canMarkPrayed = true, completionStatus = PrayerCompletionStatus.MISSED_QADA),
            PrayerItemUiModel("MAGHRIB", "Maghrib", "المغرب", 1090, isPrayed = false, isInJamaah = false, canMarkPrayed = false, completionStatus = PrayerCompletionStatus.PENDING),
            PrayerItemUiModel("ISHA", "Isha", "العشاء", 1200, isPrayed = false, isInJamaah = false, canMarkPrayed = false, completionStatus = PrayerCompletionStatus.PENDING)
        )
        val todayRecords = listOf(
            PrayerRecordEntity(todayIso, "FAJR", true, true, sheetCal.timeInMillis, PrayerCompletionStatus.PRAYED_ON_TIME.name),
            PrayerRecordEntity(todayIso, "DHUHR", true, true, sheetCal.timeInMillis, PrayerCompletionStatus.PRAYED_ON_TIME.name),
            PrayerRecordEntity(todayIso, "ASR", false, false, 0L, PrayerCompletionStatus.MISSED_QADA.name)
        )

        val result = computeAnalyticsUseCase.execute(
            activeSheetCal = sheetCal,
            cityTimeZone = tz,
            effectiveDateIso = todayIso,
            todayPrayers = todayPrayers,
            todayAthkaarDone = 2,
            allPrayerRecords = yesterdayRecords + todayRecords,
            allAthkaar = emptyList(),
            terms = IslamicTerms.International,
            ignorePriorDays = true,
            analyticsStartDateIso = yesterdayIso,
            manualQazaBacklogCount = 2,
            isIshaMissedAfterMidnight = false
        )

        assertEquals(49, result.weeklyGrid.size)
        val twoDaysAgoCell = result.weeklyGrid.first { it.dateIso == twoDaysAgoIso }
        val yesterdayCell = result.weeklyGrid.first { it.dateIso == yesterdayIso }
        val todayCell = result.weeklyGrid.first { it.dateIso == todayIso }

        assertTrue("Unlogged day before startDateIso must be muted", twoDaysAgoCell.isIgnoredPriorDay)
        assertFalse(yesterdayCell.isIgnoredPriorDay)
        assertFalse(todayCell.isIgnoredPriorDay)

        assertEquals(2, result.currentStreakDays) // Today (>=1) + Yesterday (5/5)
        // 6 Jama'ah out of 7 prayed -> 85%
        assertEquals(85, result.jamaahRatePercent)
        // 7 completed out of (5 yesterday + 3 eligible today = 8) -> 87%
        assertEquals(87, result.consistencyPercent)
        assertEquals(1, result.autoDetectedQazaCount)
        assertEquals(3, result.totalQazaBacklogCount) // 1 auto + 2 manual
        assertEquals(listOf("Asr"), result.pendingQazaPrayerNames)
    }

    @Test
    fun `onboarding catch-up switches between yesterday 5 prayers past midnight and today passed prayers during day`() {
        // Saturday 01:30 AM (past midnight before Fajr) -> yesterday was Friday (Jumu'ah!)
        val pastMidnightCal = calendarAt(london, 2026, Calendar.MARCH, 14, 1, 30)
        val yesterdayContext = catchUpUseCase.computeCatchUpContext(
            city = london,
            config = defaultConfig,
            terms = IslamicTerms.International,
            nowCal = pastMidnightCal
        )
        assertTrue(yesterdayContext.isPastMidnightYesterdayMode)
        assertEquals("2026-03-13", yesterdayContext.targetDateIso)
        assertEquals(5, yesterdayContext.prayers.size)
        assertEquals("Jumu'ah", yesterdayContext.prayers[1].nameEnglish)

        // Daytime 14:00 PM on Saturday -> only Fajr & Dhuhr have passed
        val afternoonCal = calendarAt(london, 2026, Calendar.MARCH, 14, 14, 0)
        val todayContext = catchUpUseCase.computeCatchUpContext(
            city = london,
            config = defaultConfig,
            terms = IslamicTerms.International,
            nowCal = afternoonCal
        )
        assertFalse(todayContext.isPastMidnightYesterdayMode)
        assertEquals("2026-03-14", todayContext.targetDateIso)
        assertEquals(listOf("FAJR", "DHUHR"), todayContext.prayers.map { it.prayerId })

        // Verify catch-up record mapping & start date resolution
        val choices = mapOf(
            "FAJR" to OnboardingCatchUpChoice.JAMAAH,
            "DHUHR" to OnboardingCatchUpChoice.SOLO,
            "ASR" to OnboardingCatchUpChoice.QAZA_DONE,
            "MAGHRIB" to OnboardingCatchUpChoice.MISSED,
            "ISHA" to OnboardingCatchUpChoice.UNMARKED
        )
        val records = catchUpUseCase.buildCatchUpRecords("2026-03-13", choices, 123456L)
        assertEquals(4, records.size)
        assertTrue(records.first { it.prayerId == "FAJR" }.isInJamaah)
        assertEquals(PrayerCompletionStatus.PRAYED_LATE.name, records.first { it.prayerId == "ASR" }.completionStatus)
        assertEquals(PrayerCompletionStatus.MISSED_QADA.name, records.first { it.prayerId == "MAGHRIB" }.completionStatus)
        assertEquals(
            "2026-03-13",
            catchUpUseCase.resolveAnalyticsStartDateIso("2026-03-14", "2026-03-13", choices)
        )
    }

    @Test
    fun `athkaar use-case builds regional models handles step completion toggle and daily reset`() {
        assertTrue(athkaarUseCase.needsDailyReset("2026-03-14", "2026-03-15"))
        assertFalse(athkaarUseCase.needsDailyReset("2026-03-15", "2026-03-15"))

        val logs = listOf(
            AthkaarLogEntity("2026-03-15", AthkaarUseCase.ID_BEDTIME, 22, 33, false, null)
        )
        val models = athkaarUseCase.buildDailyAthkaarModels("2026-03-15", logs, IslamicTerms.SouthAsian)
        assertEquals(3, models.size)
        assertEquals("Morning Azkar", models[0].title)
        val bedtime = models[2]
        assertTrue(bedtime.isBedtimeTracker)

        val stepped = athkaarUseCase.computeSteppedProgress(bedtime, step = 11, nowTimeFormatted = "10:45 PM")
        assertEquals(33, stepped.nextCount)
        assertTrue(stepped.isNowCompleted)
        assertNotNull(stepped.bedtimeBannerMessage)

        val uncompleted = athkaarUseCase.computeToggledProgress(bedtime.copy(isCompleted = true, currentCount = 33), "10:46 PM")
        assertFalse(uncompleted.nextCompleted)
        assertEquals(0, uncompleted.nextCount)
        assertNull(uncompleted.bedtimeBannerMessage)
    }
}

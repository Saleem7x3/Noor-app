package com.creationers.noorprayer.domain.usecase

import androidx.compose.runtime.Immutable
import com.creationers.noorprayer.data.AthkaarLogEntity
import com.creationers.noorprayer.data.DayContributionCell
import com.creationers.noorprayer.data.HistoricalDayPrayerUiModel
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.data.PrayerRecordEntity
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@Immutable
data class PrayerAnalyticsResult(
    val weeklyGrid: List<DayContributionCell>,
    val currentStreakDays: Int,
    val jamaahRatePercent: Int,
    val consistencyPercent: Int,
    val autoDetectedQazaCount: Int,
    val manualQazaBacklogCount: Int,
    val totalQazaBacklogCount: Int,
    val pendingQazaPrayerNames: List<String>,
    val todayGoalFraction: Float
)

/**
 * Pure domain use-case that builds the 7-week (49-day) consistency grid,
 * applies muted "Ignore Prior Days" boundary filtering, and computes KPI strip metrics
 * (streak, Jama'ah rate, on-time consistency) plus auto/manual Qaza backlog counts.
 */
class ComputeAnalyticsUseCase {

    fun execute(
        activeSheetCal: Calendar,
        cityTimeZone: TimeZone,
        effectiveDateIso: String,
        todayPrayers: List<PrayerItemUiModel>,
        todayAthkaarDone: Int,
        allPrayerRecords: List<PrayerRecordEntity>,
        allAthkaar: List<AthkaarLogEntity>,
        terms: IslamicTerms,
        ignorePriorDays: Boolean,
        analyticsStartDateIso: String?,
        manualQazaBacklogCount: Int,
        isIshaMissedAfterMidnight: Boolean
    ): PrayerAnalyticsResult {
        val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = cityTimeZone }
        val dayNameFormat = SimpleDateFormat("EEE", Locale.US).apply { timeZone = cityTimeZone }

        val recordsByDate = allPrayerRecords.groupBy { it.dateIso }
        val athkaarByDate = allAthkaar.groupBy { it.dateIso }

        val standardPrayerMeta = listOf(
            Triple("FAJR", "Fajr", "الفجر"),
            Triple("DHUHR", terms.dhuhr, "الظهر"),
            Triple("ASR", "Asr", "العصر"),
            Triple("MAGHRIB", "Maghrib", "المغرب"),
            Triple("ISHA", "Isha", "العشاء")
        )

        val gridCells = (48 downTo 0).map { daysAgo ->
            val c = activeSheetCal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -daysAgo)
            val iso = dateFormatter.format(c.time)
            val isDayFriday = c.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
            val dayRecMap = recordsByDate[iso]?.associateBy { it.prayerId }.orEmpty()
            val hasLoggedRecords = dayRecMap.isNotEmpty()
            val isIgnoredPrior = (iso != effectiveDateIso) &&
                ignorePriorDays &&
                analyticsStartDateIso != null &&
                iso < analyticsStartDateIso &&
                !hasLoggedRecords

            val dayPrayerStatuses: List<HistoricalDayPrayerUiModel> = if (iso == effectiveDateIso) {
                todayPrayers.map { p ->
                    HistoricalDayPrayerUiModel(
                        prayerId = p.id,
                        nameEnglish = p.nameEnglish,
                        nameArabic = p.nameArabic,
                        isPrayed = p.isPrayed,
                        isInJamaah = p.isInJamaah,
                        completionStatus = p.completionStatus,
                        canMarkPrayed = p.canMarkPrayed,
                        pstFormatted = PrayerTimeCalculator.formatMinutesTo12Hour(p.pstMinutes)
                    )
                }
            } else {
                standardPrayerMeta.map { (pId, eng, arab) ->
                    val rec = dayRecMap[pId]
                    val resolvedEng = if (pId == "DHUHR" && isDayFriday) terms.jumuah else eng
                    val resolvedArab = if (pId == "DHUHR" && isDayFriday) "الجمعة" else arab
                    val isPrayed = rec?.isPrayed ?: false
                    val status = when (rec?.completionStatus) {
                        PrayerCompletionStatus.MISSED_QADA.name -> PrayerCompletionStatus.MISSED_QADA
                        PrayerCompletionStatus.PRAYED_LATE.name -> PrayerCompletionStatus.PRAYED_LATE
                        PrayerCompletionStatus.PRAYED_ON_TIME.name -> PrayerCompletionStatus.PRAYED_ON_TIME
                        PrayerCompletionStatus.PENDING.name -> PrayerCompletionStatus.PENDING
                        else -> if (isPrayed) PrayerCompletionStatus.PRAYED_ON_TIME else PrayerCompletionStatus.PENDING
                    }
                    HistoricalDayPrayerUiModel(
                        prayerId = pId,
                        nameEnglish = resolvedEng,
                        nameArabic = resolvedArab,
                        isPrayed = isPrayed,
                        isInJamaah = rec?.isInJamaah ?: false,
                        completionStatus = status
                    )
                }
            }

            val pDone = if (isIgnoredPrior) 0 else dayPrayerStatuses.count { it.isPrayed }
            val aDone = when {
                isIgnoredPrior -> 0
                iso == effectiveDateIso -> todayAthkaarDone
                else -> athkaarByDate[iso]?.count { it.isCompleted } ?: 0
            }
            val qada = if (isIgnoredPrior) {
                0
            } else {
                dayPrayerStatuses.count {
                    !it.isPrayed && it.completionStatus == PrayerCompletionStatus.MISSED_QADA
                }
            }

            DayContributionCell(
                dateIso = iso,
                dayOfWeekShort = dayNameFormat.format(c.time).take(1),
                dayOfMonth = c.get(Calendar.DAY_OF_MONTH),
                prayersCompleted = pDone,
                athkaarCompleted = aDone,
                qadaCount = qada,
                isToday = iso == effectiveDateIso,
                isIgnoredPriorDay = isIgnoredPrior,
                prayerStatuses = dayPrayerStatuses
            )
        }

        val trackedCells = gridCells.filter { !it.isIgnoredPriorDay }
        val autoDetectedQaza = trackedCells.sumOf { it.qadaCount }
        val totalQazaBacklog = (autoDetectedQaza + manualQazaBacklogCount).coerceAtLeast(0)
        val pendingQazaNames = buildList {
            if (isIshaMissedAfterMidnight) {
                add("Isha (Last Night)")
            }
            todayPrayers
                .filter { !it.isPrayed && it.completionStatus == PrayerCompletionStatus.MISSED_QADA }
                .forEach { add(it.nameEnglish) }
        }

        var streak = 0
        for (cell in trackedCells.reversed()) {
            if (cell.isToday) {
                if (cell.prayersCompleted >= 1) {
                    streak++
                }
            } else if (cell.prayersCompleted == 5) {
                streak++
            } else {
                break
            }
        }

        val trackedDateSet = trackedCells.map { it.dateIso }.toSet()
        val trackedRecords = allPrayerRecords.filter { it.dateIso in trackedDateSet }
        val totalPrayedAll = trackedRecords.count { it.isPrayed }
        val jamaahCountAll = trackedRecords.count { it.isPrayed && it.isInJamaah }
        val jamaahPct = if (totalPrayedAll > 0) {
            ((jamaahCountAll * 100f) / totalPrayedAll).toInt().coerceIn(0, 100)
        } else {
            0
        }

        val activeTrackedCells = trackedCells.filter { cell ->
            cell.isToday ||
                recordsByDate[cell.dateIso]?.isNotEmpty() == true ||
                (analyticsStartDateIso != null && cell.dateIso >= analyticsStartDateIso)
        }
        var totalCompletedForConsistency = 0
        var totalExpectedForConsistency = 0
        activeTrackedCells.forEach { cell ->
            if (cell.isToday) {
                val todayEligibleCount = todayPrayers.count { it.isPrayed || it.canMarkPrayed }
                if (todayEligibleCount > 0) {
                    totalCompletedForConsistency += cell.prayersCompleted
                    totalExpectedForConsistency += todayEligibleCount
                }
            } else {
                totalCompletedForConsistency += cell.prayersCompleted
                totalExpectedForConsistency += 5
            }
        }
        val consistencyPct = if (totalExpectedForConsistency > 0) {
            ((totalCompletedForConsistency * 100f) / totalExpectedForConsistency).toInt().coerceIn(0, 100)
        } else {
            0
        }

        val todayPrayersDone = todayPrayers.count { it.isPrayed }
        val todayGoalFraction = ((todayPrayersDone + todayAthkaarDone) / 8f).coerceIn(0f, 1f)

        return PrayerAnalyticsResult(
            weeklyGrid = gridCells,
            currentStreakDays = streak,
            jamaahRatePercent = jamaahPct,
            consistencyPercent = consistencyPct,
            autoDetectedQazaCount = autoDetectedQaza,
            manualQazaBacklogCount = manualQazaBacklogCount,
            totalQazaBacklogCount = totalQazaBacklog,
            pendingQazaPrayerNames = pendingQazaNames,
            todayGoalFraction = todayGoalFraction
        )
    }
}

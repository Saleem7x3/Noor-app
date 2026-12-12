package com.creationers.noorprayer.domain.usecase

import androidx.compose.runtime.Immutable
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerRecordEntity
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class OnboardingCatchUpChoice {
    UNMARKED,
    JAMAAH,
    SOLO,
    QAZA_DONE,
    MISSED
}

@Immutable
data class OnboardingCatchUpPrayerRow(
    val prayerId: String,
    val nameEnglish: String,
    val nameArabic: String,
    val pstMinutes: Int
)

@Immutable
data class OnboardingCatchUpContext(
    val targetDateIso: String,
    val isPastMidnightYesterdayMode: Boolean,
    val heading: String,
    val subtitle: String,
    val prayers: List<OnboardingCatchUpPrayerRow>
)

/**
 * Pure domain use-case for time-aware onboarding catch-up:
 * - Between civil midnight (00:00) and today's Fajr: prompts for yesterday's 5 prayers (Fajr..Isha).
 * - After today's Fajr: prompts only for today's prayers whose PST has already passed.
 */
class PrayerCatchUpUseCase {

    fun computeCatchUpContext(
        city: CityLocation,
        config: PrayerCalculationConfig,
        terms: IslamicTerms,
        nowCal: Calendar = Calendar.getInstance(PrayerTimeCalculator.getTimeZoneForCity(city))
    ): OnboardingCatchUpContext {
        val cityTz = nowCal.timeZone
        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val todayCalc = PrayerTimeCalculator.calculateDailyPrayers(city, nowCal, config)
        val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = cityTz }
        val friendlyFormatter = SimpleDateFormat("EEEE, d MMM", Locale.US).apply { timeZone = cityTz }

        val isPastMidnightBeforeFajr = nowMinutes < todayCalc.fajrMinutes
        if (isPastMidnightBeforeFajr) {
            val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
            val yesterdayCalc = PrayerTimeCalculator.calculateDailyPrayers(city, yesterdayCal, config)
            val isYesterdayFriday = yesterdayCal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
            val yesterdayIso = dateFormatter.format(yesterdayCal.time)
            val friendlyDate = friendlyFormatter.format(yesterdayCal.time)

            return OnboardingCatchUpContext(
                targetDateIso = yesterdayIso,
                isPastMidnightYesterdayMode = true,
                heading = "Log Yesterday's Prayers",
                subtitle = "It's past midnight before Fajr — record Fajr through Isha for $friendlyDate before the new day begins.",
                prayers = listOf(
                    OnboardingCatchUpPrayerRow("FAJR", "Fajr", "الفجر", yesterdayCalc.fajrMinutes),
                    OnboardingCatchUpPrayerRow(
                        "DHUHR",
                        if (isYesterdayFriday) terms.jumuah else terms.dhuhr,
                        if (isYesterdayFriday) "الجمعة" else "الظهر",
                        yesterdayCalc.dhuhrMinutes
                    ),
                    OnboardingCatchUpPrayerRow("ASR", "Asr", "العصر", yesterdayCalc.asrMinutes),
                    OnboardingCatchUpPrayerRow("MAGHRIB", "Maghrib", "المغرب", yesterdayCalc.maghribMinutes),
                    OnboardingCatchUpPrayerRow("ISHA", "Isha", "العشاء", yesterdayCalc.ishaMinutes)
                )
            )
        }

        val isTodayFriday = nowCal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        val todayIso = dateFormatter.format(nowCal.time)
        val friendlyDate = friendlyFormatter.format(nowCal.time)
        val allToday = listOf(
            OnboardingCatchUpPrayerRow("FAJR", "Fajr", "الفجر", todayCalc.fajrMinutes),
            OnboardingCatchUpPrayerRow(
                "DHUHR",
                if (isTodayFriday) terms.jumuah else terms.dhuhr,
                if (isTodayFriday) "الجمعة" else "الظهر",
                todayCalc.dhuhrMinutes
            ),
            OnboardingCatchUpPrayerRow("ASR", "Asr", "العصر", todayCalc.asrMinutes),
            OnboardingCatchUpPrayerRow("MAGHRIB", "Maghrib", "المغرب", todayCalc.maghribMinutes),
            OnboardingCatchUpPrayerRow("ISHA", "Isha", "العشاء", todayCalc.ishaMinutes)
        )
        val passedToday = allToday.filter { it.pstMinutes <= nowMinutes }

        return OnboardingCatchUpContext(
            targetDateIso = todayIso,
            isPastMidnightYesterdayMode = false,
            heading = "Today's Prayers So Far",
            subtitle = "Mark any prayers that have already started on $friendlyDate as ${terms.jamaah}, Solo, Qaza, or Missed.",
            prayers = passedToday
        )
    }

    fun buildCatchUpRecords(
        catchUpDateIso: String?,
        choices: Map<String, OnboardingCatchUpChoice>,
        completedAtMillis: Long
    ): List<PrayerRecordEntity> {
        if (catchUpDateIso.isNullOrBlank() || choices.isEmpty()) return emptyList()
        return choices.mapNotNull { (prayerId, choice) ->
            when (choice) {
                OnboardingCatchUpChoice.UNMARKED -> null
                OnboardingCatchUpChoice.JAMAAH -> PrayerRecordEntity(
                    dateIso = catchUpDateIso,
                    prayerId = prayerId,
                    isPrayed = true,
                    isInJamaah = true,
                    completedAtMillis = completedAtMillis,
                    completionStatus = PrayerCompletionStatus.PRAYED_ON_TIME.name
                )
                OnboardingCatchUpChoice.SOLO -> PrayerRecordEntity(
                    dateIso = catchUpDateIso,
                    prayerId = prayerId,
                    isPrayed = true,
                    isInJamaah = false,
                    completedAtMillis = completedAtMillis,
                    completionStatus = PrayerCompletionStatus.PRAYED_ON_TIME.name
                )
                OnboardingCatchUpChoice.QAZA_DONE -> PrayerRecordEntity(
                    dateIso = catchUpDateIso,
                    prayerId = prayerId,
                    isPrayed = true,
                    isInJamaah = false,
                    completedAtMillis = completedAtMillis,
                    completionStatus = PrayerCompletionStatus.PRAYED_LATE.name
                )
                OnboardingCatchUpChoice.MISSED -> PrayerRecordEntity(
                    dateIso = catchUpDateIso,
                    prayerId = prayerId,
                    isPrayed = false,
                    isInJamaah = false,
                    completedAtMillis = 0L,
                    completionStatus = PrayerCompletionStatus.MISSED_QADA.name
                )
            }
        }
    }

    fun resolveAnalyticsStartDateIso(
        activeEffectiveDateIso: String,
        catchUpDateIso: String?,
        choices: Map<String, OnboardingCatchUpChoice>
    ): String {
        return if (!catchUpDateIso.isNullOrBlank() &&
            catchUpDateIso < activeEffectiveDateIso &&
            choices.values.any { it != OnboardingCatchUpChoice.UNMARKED }
        ) {
            catchUpDateIso
        } else {
            activeEffectiveDateIso
        }
    }
}

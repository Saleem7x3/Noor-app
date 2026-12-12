package com.creationers.noorprayer.domain.usecase

import androidx.compose.runtime.Immutable
import com.creationers.noorprayer.data.AthkaarHabitUiModel
import com.creationers.noorprayer.data.AthkaarLogEntity
import com.creationers.noorprayer.domain.IslamicTerms

@Immutable
data class AthkaarStepOutcome(
    val nextCount: Int,
    val isNowCompleted: Boolean,
    val completedTimeFormatted: String?,
    val bedtimeBannerMessage: String?
)

@Immutable
data class AthkaarToggleOutcome(
    val nextCount: Int,
    val nextCompleted: Boolean,
    val completedTimeFormatted: String?,
    val bedtimeBannerMessage: String?
)

/**
 * Pure domain use-case encapsulating Morning, Evening, and Bedtime Athkaar
 * daily models, progression stepping, completion toggling, and daily reset checks.
 */
class AthkaarUseCase {

    fun needsDailyReset(
        lastAthkaarDateIso: String?,
        effectiveDateIso: String
    ): Boolean = effectiveDateIso.isNotBlank() && lastAthkaarDateIso != effectiveDateIso

    fun buildDailyAthkaarModels(
        effectiveDateIso: String,
        allAthkaar: List<AthkaarLogEntity>,
        terms: IslamicTerms
    ): List<AthkaarHabitUiModel> {
        val todayAthkaarMap = allAthkaar
            .filter { it.dateIso == effectiveDateIso }
            .associateBy { it.athkaarId }

        val morningLog = todayAthkaarMap[ID_MORNING]
        val eveningLog = todayAthkaarMap[ID_EVENING]
        val bedtimeLog = todayAthkaarMap[ID_BEDTIME]

        return listOf(
            AthkaarHabitUiModel(
                id = ID_MORNING,
                title = "Morning ${terms.athkaar}",
                arabicSubtitle = "أذكار الصباح",
                description = "Post-Fajr protection & gratitude remembrances",
                currentCount = morningLog?.currentCount ?: 0,
                targetCount = morningLog?.targetCount ?: DEFAULT_TARGET_COUNT,
                isCompleted = morningLog?.isCompleted ?: false,
                completedTimeFormatted = morningLog?.completedTimeFormatted
            ),
            AthkaarHabitUiModel(
                id = ID_EVENING,
                title = "Evening ${terms.athkaar}",
                arabicSubtitle = "أذكار المساء",
                description = "Post-Asr serenity & mindfulness tasbih",
                currentCount = eveningLog?.currentCount ?: 0,
                targetCount = eveningLog?.targetCount ?: DEFAULT_TARGET_COUNT,
                isCompleted = eveningLog?.isCompleted ?: false,
                completedTimeFormatted = eveningLog?.completedTimeFormatted
            ),
            AthkaarHabitUiModel(
                id = ID_BEDTIME,
                title = "Bedtime ${terms.athkaar}",
                arabicSubtitle = "أذكار النوم",
                description = "Surah Al-Mulk, Ayat al-Kursi & sleep readiness tracker",
                currentCount = bedtimeLog?.currentCount ?: 0,
                targetCount = bedtimeLog?.targetCount ?: DEFAULT_TARGET_COUNT,
                isCompleted = bedtimeLog?.isCompleted ?: false,
                completedTimeFormatted = bedtimeLog?.completedTimeFormatted,
                isBedtimeTracker = true
            )
        )
    }

    fun computeSteppedProgress(
        habit: AthkaarHabitUiModel,
        step: Int = DEFAULT_STEP_INCREMENT,
        nowTimeFormatted: String
    ): AthkaarStepOutcome {
        val nextCount = (habit.currentCount + step).coerceAtMost(habit.targetCount)
        val completed = nextCount >= habit.targetCount
        val banner = if (habit.id == ID_BEDTIME && completed) {
            "Bedtime Athkaar complete • Sleep time logged at $nowTimeFormatted"
        } else {
            null
        }
        return AthkaarStepOutcome(
            nextCount = nextCount,
            isNowCompleted = completed,
            completedTimeFormatted = if (completed) nowTimeFormatted else habit.completedTimeFormatted,
            bedtimeBannerMessage = banner
        )
    }

    fun computeToggledProgress(
        habit: AthkaarHabitUiModel,
        nowTimeFormatted: String
    ): AthkaarToggleOutcome {
        val nextCompleted = !habit.isCompleted
        val nextCount = if (nextCompleted) habit.targetCount else 0
        val banner = if (nextCompleted && habit.isBedtimeTracker) {
            "Bedtime Athkaar complete • Bedtime logged at $nowTimeFormatted"
        } else {
            null
        }
        return AthkaarToggleOutcome(
            nextCount = nextCount,
            nextCompleted = nextCompleted,
            completedTimeFormatted = if (nextCompleted) nowTimeFormatted else null,
            bedtimeBannerMessage = banner
        )
    }

    companion object {
        const val ID_MORNING = "MORNING"
        const val ID_EVENING = "EVENING"
        const val ID_BEDTIME = "BEDTIME"
        const val DEFAULT_TARGET_COUNT = 33
        const val DEFAULT_STEP_INCREMENT = 11
    }
}

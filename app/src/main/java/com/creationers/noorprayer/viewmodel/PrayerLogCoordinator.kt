package com.creationers.noorprayer.viewmodel

import com.creationers.noorprayer.data.AthkaarHabitUiModel
import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.data.PrayerRepository
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.domain.usecase.AthkaarUseCase
import com.creationers.noorprayer.notification.ExactPrayerAlarmScheduler
import com.creationers.noorprayer.notification.PrayerNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Encapsulates prayer completion logging, Qaza adjustments, snooze/dismiss actions,
 * per-prayer Adhan/Jama'ah offsets, and Athkaar mutations.
 */
internal class PrayerLogCoordinator(
    private val scope: CoroutineScope,
    private val repository: PrayerRepository,
    private val alarmDataStore: PrayerAlarmDataStore,
    private val alarmScheduler: ExactPrayerAlarmScheduler,
    private val athkaarUseCase: AthkaarUseCase,
    private val getDashboardState: () -> PrayerDashboardUiState,
    private val getSelectedCity: () -> CityLocation,
    private val getEffectiveDateIso: () -> String,
    private val onClearLocalSnooze: () -> Unit,
    private val onDismissEditor: () -> Unit,
    private val onArmAlarms: (CityLocation, Boolean) -> Unit,
    private val onBannerMessage: (String) -> Unit
) {
    fun adjustQazaBacklogCount(delta: Int) {
        scope.launch {
            val state = getDashboardState()
            if (delta < 0) {
                val featuredLateIsha = state.featuredPrayer?.takeIf { state.isIshaMissedAfterMidnight && !it.isPrayed }
                val todayUnprayedQaza = featuredLateIsha ?: state.prayers.firstOrNull {
                    !it.isPrayed && it.completionStatus == PrayerCompletionStatus.MISSED_QADA
                }
                if (todayUnprayedQaza != null) {
                    repository.markPrayerCompleted(
                        todayUnprayedQaza.targetDateIso.ifBlank { getEffectiveDateIso() },
                        todayUnprayedQaza.id,
                        isInJamaah = false
                    )
                    onBannerMessage("${todayUnprayedQaza.nameEnglish} Qaza make-up logged ✓")
                    return@launch
                }
            }
            alarmDataStore.adjustManualQazaBacklog(delta, -state.autoDetectedQazaCount)
            onBannerMessage(if (delta < 0) "1 Qaza make-up prayer logged ✓" else "Added +$delta to Qaza Backlog")
        }
    }

    fun updateHistoricalPrayerRecord(
        dateIso: String,
        prayerId: String,
        prayerName: String,
        isPrayed: Boolean,
        isInJamaah: Boolean,
        completionStatus: PrayerCompletionStatus
    ) {
        val activeIso = getEffectiveDateIso()
        if (dateIso == activeIso) {
            val today = getDashboardState().prayers.firstOrNull { it.id == prayerId }
            if (today != null && !today.canMarkPrayed && !today.isPrayed) {
                onBannerMessage("${today.nameEnglish} unlocks at Prayer Start Time (${PrayerTimeCalculator.formatMinutesTo12Hour(today.pstMinutes)})")
                return
            }
        }
        scope.launch {
            repository.updateHistoricalPrayerStatus(dateIso, prayerId, isPrayed, isInJamaah, completionStatus)
            if (dateIso == activeIso) {
                alarmDataStore.clearSnooze()
                onArmAlarms(getSelectedCity(), true)
            }
            val label = when {
                isPrayed && completionStatus == PrayerCompletionStatus.PRAYED_LATE -> "Prayed (Qaza Make-Up)"
                isPrayed && isInJamaah -> "Prayed in Jama'ah"
                isPrayed -> "Prayed Individually"
                else -> "Missed (Qaza)"
            }
            onBannerMessage("$dateIso • $prayerName updated: $label")
        }
    }

    fun setPrayerJamaahStatus(prayer: PrayerItemUiModel, isInJamaah: Boolean) {
        scope.launch {
            repository.updatePrayerJamaahStatus(
                prayer.targetDateIso.ifBlank { getEffectiveDateIso() },
                prayer.id,
                isInJamaah
            )
            onBannerMessage("${prayer.nameEnglish} updated: ${if (isInJamaah) "Prayed in Jama'ah 🕌" else "Prayed Individually 👤"}")
        }
    }

    fun togglePrayerCompletion(prayer: PrayerItemUiModel, isInJamaahOverride: Boolean? = null) {
        if (!prayer.isPrayed && !prayer.canMarkPrayed) {
            onBannerMessage("${prayer.nameEnglish} can only be marked after prayer starts (${PrayerTimeCalculator.formatMinutesTo12Hour(prayer.pstMinutes)})")
            return
        }
        scope.launch {
            val state = getDashboardState()
            val willBePrayed = !prayer.isPrayed
            val resolvedJamaah = isInJamaahOverride ?: resolveAutoJamaah(state, prayer.jamaahMinutes)
            repository.togglePrayerCompletion(
                prayer.targetDateIso.ifBlank { getEffectiveDateIso() },
                prayer.id,
                prayer.isPrayed,
                resolvedJamaah
            )
            alarmDataStore.clearDismissedPrayerKey()
            alarmDataStore.clearSnooze()
            if (willBePrayed) alarmDataStore.clearNaggingLoop("${prayer.nameEnglish} marked Prayed", "PRAYED_ON_TIME")
            onArmAlarms(getSelectedCity(), true)
            onBannerMessage(
                when {
                    !willBePrayed -> "${prayer.nameEnglish} unmarked (Pending · Alerts re-armed)"
                    prayer.completionStatus == PrayerCompletionStatus.MISSED_QADA -> "${prayer.nameEnglish} Qaza make-up logged ✓"
                    else -> "${prayer.nameEnglish} marked as prayed (${if (resolvedJamaah) "in ${state.terms.jamaah}" else "Individually"}) ✓"
                }
            )
        }
    }

    fun markFeaturedPrayerAsPrayed(isInJamaahOverride: Boolean? = null) {
        val state = getDashboardState()
        val target = state.featuredPrayer ?: return
        if (!target.isPrayed && !target.canMarkPrayed) {
            onBannerMessage("${target.nameEnglish} can only be marked after prayer starts (${PrayerTimeCalculator.formatMinutesTo12Hour(target.pstMinutes)})")
            return
        }
        scope.launch {
            val resolvedJamaah = isInJamaahOverride ?: resolveAutoJamaah(state, target.jamaahMinutes)
            repository.markPrayerCompleted(
                target.targetDateIso.ifBlank { getEffectiveDateIso() },
                target.id,
                resolvedJamaah
            )
            onClearLocalSnooze()
            alarmDataStore.clearDismissedPrayerKey()
            alarmDataStore.clearSnooze()
            alarmDataStore.clearNaggingLoop("${target.nameEnglish} marked as Prayed", "PRAYED_ON_TIME")
            onArmAlarms(getSelectedCity(), true)
            onBannerMessage("${target.nameEnglish} marked as prayed (${if (resolvedJamaah) "in ${state.terms.jamaah}" else "Individually"}) ✓")
        }
    }

    fun simulateNextPrayerAutoQadaRollover() {
        val featured = getDashboardState().featuredPrayer ?: return
        scope.launch {
            repository.markPrayerAsMissedQada(
                featured.targetDateIso.ifBlank { getEffectiveDateIso() },
                featured.id
            )
            alarmDataStore.clearDismissedPrayerKey()
            alarmDataStore.clearSnooze()
            alarmDataStore.clearNaggingLoop(
                "Next prayer started: ${featured.nameEnglish} auto-marked as MISSED_QADA",
                "AUTO_QADA_ROLLOVER"
            )
            onArmAlarms(getSelectedCity(), true)
            onBannerMessage("${featured.nameEnglish} auto-marked as Qaza • Notification updated")
        }
    }

    fun snoozeFeaturedPrayerFiveMinutes() {
        val state = getDashboardState()
        val nextEvent = state.nextPrayerEvent
        val targetId = nextEvent?.prayerId ?: state.featuredPrayer?.id ?: return
        val targetName = nextEvent?.prayerNameLocalized ?: state.featuredPrayer?.nameEnglish ?: "Prayer"
        val targetDate = nextEvent?.dateIso ?: getEffectiveDateIso()
        scope.launch {
            val snoozeUntilMs = System.currentTimeMillis() + (5 * 60_000L)
            alarmDataStore.clearDismissedPrayerKey()
            alarmDataStore.recordSnoozeFiveMinutes(targetId, snoozeUntilMs)
            PrayerNotificationHelper.cancelNotification(alarmScheduler.appContext)
            alarmScheduler.scheduleFiveMinuteSnooze(targetId, targetName, targetDate, snoozeUntilMs)
            onBannerMessage("${nextEvent?.titleText ?: targetName} snoozed for 5m")
        }
    }

    fun dismissActiveNotification() {
        val state = getDashboardState()
        val nextEvent = state.nextPrayerEvent ?: return
        scope.launch {
            PrayerNotificationHelper.cancelNotification(alarmScheduler.appContext)
            alarmDataStore.recordDismissedPrayerKey(nextEvent.eventKey)
            alarmDataStore.clearSnooze()
            alarmScheduler.syncAndArmAllDailyAlarms(
                state.selectedCity,
                postActiveWindowNotificationIfNeeded = false,
                chimeOnPost = false
            )
            onBannerMessage("Notification dismissed until next event")
        }
    }

    fun savePrayerTimeSettings(
        prayerId: String,
        adhanOffsetMinutes: Int,
        useFixedAdhanTime: Boolean,
        fixedAdhanTimeMinutes: Int,
        jamaahOffsetMinutes: Int,
        useFixedJamaahTime: Boolean,
        fixedJamaahTimeMinutes: Int
    ) {
        scope.launch {
            repository.updatePrayerTimeSettings(
                prayerId, adhanOffsetMinutes, useFixedAdhanTime, fixedAdhanTimeMinutes,
                jamaahOffsetMinutes, useFixedJamaahTime, fixedJamaahTimeMinutes
            )
            onDismissEditor()
            onArmAlarms(getSelectedCity(), false)
            val adhanTxt = if (useFixedAdhanTime) "Adhan ${PrayerTimeCalculator.formatMinutesTo12Hour(fixedAdhanTimeMinutes)}"
            else "Adhan ${if (adhanOffsetMinutes >= 0) "+$adhanOffsetMinutes" else "$adhanOffsetMinutes"}m from Start"
            val jamaahTxt = if (useFixedJamaahTime) "Jama'ah ${PrayerTimeCalculator.formatMinutesTo12Hour(fixedJamaahTimeMinutes)}"
            else "Jama'ah ${if (jamaahOffsetMinutes >= 0) "+$jamaahOffsetMinutes" else "$jamaahOffsetMinutes"}m from Adhan"
            onBannerMessage("$prayerId updated: $adhanTxt • $jamaahTxt")
        }
    }

    fun saveJamaahOffset(
        prayerId: String,
        newOffsetMinutes: Int,
        useFixedTime: Boolean,
        fixedTimeMinutes: Int
    ) {
        scope.launch {
            repository.updateJamaahOffset(prayerId, newOffsetMinutes, useFixedTime, fixedTimeMinutes)
            onDismissEditor()
            onArmAlarms(getSelectedCity(), false)
            val signPrefix = if (newOffsetMinutes >= 0) "+$newOffsetMinutes" else "$newOffsetMinutes"
            onBannerMessage(
                if (useFixedTime) "$prayerId Jama'ah time set to ${PrayerTimeCalculator.formatMinutesTo12Hour(fixedTimeMinutes)}"
                else "$prayerId Jama'ah offset updated to ${signPrefix}m from Adhan"
            )
        }
    }

    fun stepAthkaarCounter(habit: AthkaarHabitUiModel) {
        scope.launch {
            val nowFormatted = formatCurrentCityClock()
            val outcome = athkaarUseCase.computeSteppedProgress(habit, AthkaarUseCase.DEFAULT_STEP_INCREMENT, nowFormatted)
            repository.incrementAthkaar(
                getEffectiveDateIso(),
                habit.id,
                habit.currentCount,
                habit.targetCount,
                AthkaarUseCase.DEFAULT_STEP_INCREMENT,
                nowFormatted
            )
            outcome.bedtimeBannerMessage?.let(onBannerMessage)
        }
    }

    fun toggleAthkaarCompletion(habit: AthkaarHabitUiModel) {
        scope.launch {
            val nowFormatted = formatCurrentCityClock()
            val outcome = athkaarUseCase.computeToggledProgress(habit, nowFormatted)
            repository.toggleAthkaarComplete(
                getEffectiveDateIso(),
                habit.id,
                habit.isCompleted,
                habit.targetCount,
                nowFormatted
            )
            outcome.bedtimeBannerMessage?.let(onBannerMessage)
        }
    }

    private fun resolveAutoJamaah(state: PrayerDashboardUiState, jamaahMinutes: Int): Boolean =
        if (state.autoJamaahWindowMinutes > 0) {
            abs(state.currentClockMinutesNow - jamaahMinutes) <= state.autoJamaahWindowMinutes
        } else {
            true
        }

    private fun formatCurrentCityClock(): String {
        val cityTz = PrayerTimeCalculator.getTimeZoneForCity(getSelectedCity())
        return SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = cityTz }.format(Calendar.getInstance(cityTz).time)
    }
}

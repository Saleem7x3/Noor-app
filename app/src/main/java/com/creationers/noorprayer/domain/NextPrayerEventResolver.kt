package com.creationers.noorprayer.domain

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The four discrete daily prayer milestones tracked by the simplified next-event notification.
 */
enum class PrayerEventType {
    PST,
    ADHAN,
    JAMAAH,
    PET
}

/**
 * Controls what the live notification does immediately after the user marks the current prayer as prayed.
 * - [ADVANCE_TO_NEXT_PST] (Default): Immediately advances the notification & loading bar to the next prayer's PST.
 * - [HIDE_UNTIL_NEXT_PST]: Dismisses/hides the notification until the next prayer's PST begins.
 */
enum class AfterPrayedNotificationMode(val displayName: String) {
    ADVANCE_TO_NEXT_PST("Next Prayer"),
    HIDE_UNTIL_NEXT_PST("Hide Until Next");

    companion object {
        fun fromStoredName(raw: String?): AfterPrayedNotificationMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ADVANCE_TO_NEXT_PST
    }
}

/**
 * Epoch-millisecond timeline for one prayer window on a specific date sheet.
 */
@Immutable
data class PrayerWindowSchedule(
    val prayerId: String,
    val dateIso: String,
    val isFriday: Boolean,
    val pstEpochMs: Long,
    val adhanEpochMs: Long,
    val jamaahEpochMs: Long,
    val petEpochMs: Long,
    val isPrayed: Boolean,
    val prayedAtEpochMs: Long = 0L
)

/**
 * Pure snapshot representing the single immediate next prayer event to display in the
 * Android system notification and Screen 1 lock-screen card.
 */
@Immutable
data class NextPrayerEventSnapshot(
    val prayerId: String,
    val prayerNameLocalized: String,
    val dateIso: String,
    val isJumuah: Boolean,
    val eventType: PrayerEventType,
    val eventLabel: String,
    val segmentStartEpochMs: Long,
    val targetEpochMs: Long,
    val targetTimeFormatted: String,
    val progressPercent: Int,
    val progressFraction: Float,
    val remainingSeconds: Int,
    val activeUnprayedPrayerId: String?,
    val activeUnprayedPrayerName: String?,
    val activeUnprayedDateIso: String?,
    val isInsideMasjidSilentWindow: Boolean,
    val shouldShowNotification: Boolean,
    val hiddenReason: String? = null
) {
    val eventKey: String
        get() = "${dateIso}_${prayerId}_${eventType.name}"

    val titleText: String
        get() = "$prayerNameLocalized $eventLabel · $targetTimeFormatted"

    val canMarkCurrentPrayer: Boolean
        get() = activeUnprayedPrayerId != null
}

/**
 * Pure, deterministic resolver that picks the single immediate next milestone
 * (PST, Adhan/Azan, Jama'ah/Jamaat, or PET) and calculates its exact 0..100% segment loading bar.
 */
object NextPrayerEventResolver {

    const val MASJID_SILENT_WINDOW_MS = 15 * 60_000L

    fun resolve(
        nowMs: Long,
        schedules: List<PrayerWindowSchedule>,
        terms: IslamicTerms,
        afterPrayedMode: AfterPrayedNotificationMode = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST,
        dismissedEventKey: String? = null,
        snoozeUntilEpochMs: Long = 0L,
        timeZone: TimeZone = TimeZone.getDefault()
    ): NextPrayerEventSnapshot? {
        if (schedules.isEmpty()) return null
        val sorted = schedules.sortedBy { it.pstEpochMs }
        val isSnoozed = snoozeUntilEpochMs > nowMs + 1_000L

        // 1. Check if we are currently inside a prayer window [PST, PET)
        val currentWindow = sorted.firstOrNull { nowMs >= it.pstEpochMs && nowMs < it.petEpochMs }

        if (currentWindow != null && !currentWindow.isPrayed) {
            val isJumuah = currentWindow.prayerId.equals("DHUHR", ignoreCase = true) && currentWindow.isFriday
            val prayerName = terms.prayerDisplayName(currentWindow.prayerId, currentWindow.isFriday)
            val safeAdhan = currentWindow.adhanEpochMs.coerceAtLeast(currentWindow.pstEpochMs)
            val safeJamaah = currentWindow.jamaahEpochMs.coerceAtLeast(safeAdhan)
            val safePet = currentWindow.petEpochMs.coerceAtLeast(safeJamaah + 1_000L)

            val (eventType, segStart, targetMs) = when {
                safeAdhan > currentWindow.pstEpochMs && nowMs < safeAdhan ->
                    Triple(PrayerEventType.ADHAN, currentWindow.pstEpochMs, safeAdhan)
                safeJamaah > safeAdhan && nowMs < safeJamaah ->
                    Triple(PrayerEventType.JAMAAH, safeAdhan, safeJamaah)
                else ->
                    Triple(PrayerEventType.PET, safeJamaah.coerceAtMost(safePet - 1_000L), safePet)
            }

            val eventLabel = labelForEvent(eventType, terms, isJumuah)
            val eventKey = "${currentWindow.dateIso}_${currentWindow.prayerId}_${eventType.name}"
            val isDismissed = !dismissedEventKey.isNullOrBlank() && dismissedEventKey == eventKey
            val isInsideSilentWindow = nowMs >= safeJamaah && nowMs < (safeJamaah + MASJID_SILENT_WINDOW_MS)
            val (pct, frac, remSec) = computeSegmentProgress(nowMs, segStart, targetMs)

            return NextPrayerEventSnapshot(
                prayerId = currentWindow.prayerId,
                prayerNameLocalized = prayerName,
                dateIso = currentWindow.dateIso,
                isJumuah = isJumuah,
                eventType = eventType,
                eventLabel = eventLabel,
                segmentStartEpochMs = segStart,
                targetEpochMs = targetMs,
                targetTimeFormatted = formatEpochTo12Hour(targetMs, timeZone),
                progressPercent = pct,
                progressFraction = frac,
                remainingSeconds = remSec,
                activeUnprayedPrayerId = currentWindow.prayerId,
                activeUnprayedPrayerName = prayerName,
                activeUnprayedDateIso = currentWindow.dateIso,
                isInsideMasjidSilentWindow = isInsideSilentWindow,
                shouldShowNotification = !isDismissed && !isSnoozed,
                hiddenReason = when {
                    isSnoozed -> "Snoozed for 5m"
                    isDismissed -> "Dismissed until next event"
                    else -> null
                }
            )
        }

        // 2. Otherwise we are either in a current window already marked prayed, or in a gap between prayers.
        // Target the next upcoming prayer's PST.
        val nextPrayer = sorted.firstOrNull { it.pstEpochMs > nowMs } ?: return null
        val isNextJumuah = nextPrayer.prayerId.equals("DHUHR", ignoreCase = true) && nextPrayer.isFriday
        val nextPrayerName = terms.prayerDisplayName(nextPrayer.prayerId, nextPrayer.isFriday)
        val eventType = PrayerEventType.PST
        val eventLabel = labelForEvent(eventType, terms, isNextJumuah)
        val eventKey = "${nextPrayer.dateIso}_${nextPrayer.prayerId}_${eventType.name}"

        val segmentStartMs = if (currentWindow != null && currentWindow.isPrayed) {
            val prayedAt = currentWindow.prayedAtEpochMs
            if (prayedAt in currentWindow.pstEpochMs until nextPrayer.pstEpochMs) {
                prayedAt
            } else {
                currentWindow.pstEpochMs
            }
        } else {
            val previousWindow = sorted.lastOrNull { it.petEpochMs <= nowMs }
            previousWindow?.petEpochMs?.takeIf { it < nextPrayer.pstEpochMs }
                ?: (nextPrayer.pstEpochMs - 60 * 60_000L)
        }

        val (pct, frac, remSec) = computeSegmentProgress(nowMs, segmentStartMs, nextPrayer.pstEpochMs)
        val hiddenByAfterPrayedMode = currentWindow != null &&
            currentWindow.isPrayed &&
            afterPrayedMode == AfterPrayedNotificationMode.HIDE_UNTIL_NEXT_PST
        val isDismissed = !dismissedEventKey.isNullOrBlank() && dismissedEventKey == eventKey

        return NextPrayerEventSnapshot(
            prayerId = nextPrayer.prayerId,
            prayerNameLocalized = nextPrayerName,
            dateIso = nextPrayer.dateIso,
            isJumuah = isNextJumuah,
            eventType = eventType,
            eventLabel = eventLabel,
            segmentStartEpochMs = segmentStartMs,
            targetEpochMs = nextPrayer.pstEpochMs,
            targetTimeFormatted = formatEpochTo12Hour(nextPrayer.pstEpochMs, timeZone),
            progressPercent = pct,
            progressFraction = frac,
            remainingSeconds = remSec,
            activeUnprayedPrayerId = null,
            activeUnprayedPrayerName = null,
            activeUnprayedDateIso = null,
            isInsideMasjidSilentWindow = false,
            shouldShowNotification = !hiddenByAfterPrayedMode && !isDismissed && !isSnoozed,
            hiddenReason = when {
                hiddenByAfterPrayedMode -> "Hidden until $nextPrayerName starts"
                isSnoozed -> "Snoozed for 5m"
                isDismissed -> "Dismissed until next event"
                else -> null
            }
        )
    }

    fun labelForEvent(
        eventType: PrayerEventType,
        terms: IslamicTerms,
        isJumuah: Boolean = false
    ): String = when (eventType) {
        PrayerEventType.PST -> "Starts"
        PrayerEventType.ADHAN -> terms.adhan
        PrayerEventType.JAMAAH -> terms.congregationLabel(isJumuah)
        PrayerEventType.PET -> "Ends"
    }

    fun computeSegmentProgress(
        nowMs: Long,
        segmentStartEpochMs: Long,
        targetEpochMs: Long
    ): Triple<Int, Float, Int> {
        val totalMs = (targetEpochMs - segmentStartEpochMs).coerceAtLeast(1_000L)
        val elapsedMs = (nowMs - segmentStartEpochMs).coerceIn(0L, totalMs)
        val fraction = (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        val pct = (fraction * 100f).toInt().coerceIn(0, 100)
        val remainingSec = ((targetEpochMs - nowMs).coerceAtLeast(0L) + 999L).div(1_000L).toInt()
        return Triple(pct, fraction, remainingSec)
    }

    fun formatEpochTo12Hour(epochMs: Long, timeZone: TimeZone): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.US).apply {
            this.timeZone = timeZone
        }
        return sdf.format(Date(epochMs))
    }
}

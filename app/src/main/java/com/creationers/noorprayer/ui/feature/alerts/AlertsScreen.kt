package com.creationers.noorprayer.ui.feature.alerts

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.notification.PrayerNotificationHelper
import com.creationers.noorprayer.ui.feature.home.PrayerTimeConfigDialog
import com.creationers.noorprayer.viewmodel.LiveCountdownUiState
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

@Composable
fun NotificationLockScreenContent(
    uiState: PrayerDashboardUiState,
    liveCountdownFlow: StateFlow<LiveCountdownUiState>? = null,
    onMarkAsPrayed: () -> Unit,
    onSnoozeFiveMinutes: () -> Unit,
    onDismissNotification: () -> Unit = {},
    onNotificationTriggered: (String) -> Unit,
    onEditJamaahClicked: (PrayerItemUiModel) -> Unit = {},
    onSavePrayerTimeSettings: (String, Int, Boolean, Int, Int, Boolean, Int) -> Unit = { _, _, _, _, _, _, _ -> },
    onDismissJamaahDialog: () -> Unit = {},
    onToggleCountdownMode: () -> Unit = {},
    onUpdateRepeatInterval: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onMarkAsPrayedWithMode: (Boolean?) -> Unit = { _ -> onMarkAsPrayed() },
    onUpdateHijriOffset: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    isCompactShowcase: Boolean = false
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val terms = uiState.terms
    val featuredPrayer = uiState.featuredPrayer
    val nextEvent = uiState.nextPrayerEvent

    val prayerNameEnglish = featuredPrayer?.nameEnglish ?: nextEvent?.prayerNameLocalized ?: "Asr"
    val prayerNameArabic = featuredPrayer?.nameArabic ?: "العصر"
    val isFeaturedJumuah = featuredPrayer?.settingsKey == "JUMUAH"
    val startsTimeFormatted = remember(featuredPrayer?.pstMinutes, nextEvent?.targetTimeFormatted) {
        featuredPrayer?.let { PrayerTimeCalculator.formatMinutesTo12Hour(it.pstMinutes) }
            ?: nextEvent?.targetTimeFormatted
            ?: "12:15 PM"
    }
    val adhanTimeFormatted = remember(featuredPrayer?.adhanMinutes) {
        featuredPrayer?.let { PrayerTimeCalculator.formatMinutesTo12Hour(it.adhanMinutes) }
            ?: "01:00 PM"
    }
    val endsTimeFormatted = remember(featuredPrayer?.displayEndMinutes, uiState.prayerWindowEndTimeFormatted) {
        featuredPrayer?.let { PrayerTimeCalculator.formatMinutesTo12Hour(it.displayEndMinutes) }
            ?: uiState.prayerWindowEndTimeFormatted
    }

    val jamaahPillText = remember(uiState.heroJamaahPillText, featuredPrayer?.jamaahMinutes, terms, isFeaturedJumuah) {
        if (uiState.heroJamaahPillText.isNotBlank()) {
            uiState.heroJamaahPillText
        } else {
            val jamaahStr = featuredPrayer?.let { PrayerTimeCalculator.formatMinutesTo12Hour(it.jamaahMinutes) } ?: "01:30 PM"
            "${terms.congregationLabel(isFeaturedJumuah)} $jamaahStr"
        }
    }

    val canMarkPrayedNow = (featuredPrayer?.canMarkPrayed == true) ||
        uiState.isFeaturedPrayerActiveWindow ||
        uiState.isIshaMissedAfterMidnight

    val isWithinAutoJamaahWindow = remember(
        featuredPrayer?.jamaahMinutes,
        uiState.autoJamaahWindowMinutes,
        uiState.currentClockMinutesNow
    ) {
        featuredPrayer != null &&
            uiState.autoJamaahWindowMinutes > 0 &&
            abs(uiState.currentClockMinutesNow - featuredPrayer.jamaahMinutes) <= uiState.autoJamaahWindowMinutes
    }

    val armedSummary = "$prayerNameEnglish $startsTimeFormatted"
    val eventTitle = nextEvent?.titleText ?: armedSummary
    val isAlertArmed = nextEvent?.hiddenReason.isNullOrBlank()

    var showHijriStepper by remember { mutableStateOf(false) }
    var isAlertPillExpanded by remember { mutableStateOf(false) }
    var pendingTestNotificationRequest by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val wasTestRequest = pendingTestNotificationRequest
        pendingTestNotificationRequest = false
        if (granted && wasTestRequest) {
            PrayerNotificationHelper.showTestNotification(
                context = context,
                nextEventTitle = eventTitle,
                canScheduleExactAlarms = uiState.canScheduleExactAlarms
            )
            onNotificationTriggered("Test notification sent ✓")
        } else if (granted && nextEvent != null) {
            val forcedSnapshot = nextEvent.copy(shouldShowNotification = true)
            PrayerNotificationHelper.showNextEventNotification(
                context = context,
                snapshot = forcedSnapshot,
                chimeOnPost = true
            )
            onNotificationTriggered("Live notification posted: ${forcedSnapshot.titleText}")
        } else if (!granted) {
            onNotificationTriggered("Notification permission denied — allow in Android Settings")
        }
    }

    val sendRealTestNotification = remember(context, eventTitle, uiState.canScheduleExactAlarms, onNotificationTriggered) {
        {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val sent = PrayerNotificationHelper.showTestNotification(
                context = context,
                nextEventTitle = eventTitle,
                canScheduleExactAlarms = uiState.canScheduleExactAlarms
            )
            if (!sent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pendingTestNotificationRequest = true
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (sent) {
                onNotificationTriggered("Test notification sent ✓")
            } else {
                onNotificationTriggered("Notifications are disabled for this app in system settings")
            }
        }
    }

    val postLiveEventNotification = remember(context, nextEvent, onNotificationTriggered) {
        {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (nextEvent == null) {
                onNotificationTriggered("Waiting for prayer schedule")
            } else {
                val forcedSnapshot = nextEvent.copy(shouldShowNotification = true)
                val sent = PrayerNotificationHelper.showNextEventNotification(
                    context = context,
                    snapshot = forcedSnapshot,
                    chimeOnPost = true
                )
                if (!sent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pendingTestNotificationRequest = false
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (sent) {
                    onNotificationTriggered("Live notification posted: ${forcedSnapshot.titleText}")
                } else {
                    onNotificationTriggered("Notifications are disabled in system settings")
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("screen_1_notification_lock")
    ) {
        val isTightDisplay = isCompactShowcase || maxWidth < 375.dp || LocalDensity.current.fontScale > 1.05f

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isTightDisplay) 18.dp else 24.dp)
        ) {
            LockScreenClockHeader(
                hijriDateText = uiState.hijriDateText,
                hijriDayOffset = uiState.hijriDayOffset,
                showHijriStepper = showHijriStepper,
                onToggleHijriStepper = { showHijriStepper = !showHijriStepper },
                onUpdateHijriOffset = onUpdateHijriOffset,
                fallbackTimeFormatted = uiState.currentTimeFormatted,
                fallbackClockSeconds = uiState.currentClockSeconds,
                liveCountdownFlow = liveCountdownFlow,
                dayAndDateBadgeText = uiState.dayAndDateBadgeText,
                selectedCityName = uiState.selectedCity.name,
                isTightDisplay = isTightDisplay
            )

            LockPreviewCard(
                featuredPrayerId = featuredPrayer?.id ?: prayerNameEnglish,
                headerStatusLabel = uiState.heroHeaderStatusLabel,
                jamaahPillText = jamaahPillText,
                prayerNameEnglish = prayerNameEnglish,
                prayerNameArabic = prayerNameArabic,
                startsTimeFormatted = startsTimeFormatted,
                adhanLabelUpper = terms.adhanUpper,
                adhanTimeFormatted = adhanTimeFormatted,
                endsTimeFormatted = endsTimeFormatted,
                adhanCheckpointLabel = terms.adhan,
                jamaahCheckpointLabel = terms.congregationLabel(isFeaturedJumuah),
                adhanCheckpointFraction = uiState.adhanCheckpointFraction,
                jamaahCheckpointFraction = uiState.jamaahCheckpointFraction,
                isFeaturedPrayerActiveWindow = uiState.isFeaturedPrayerActiveWindow,
                isIshaMissedAfterMidnight = uiState.isIshaMissedAfterMidnight,
                fallbackUrgentEndOfWindow = uiState.isUrgentEndOfWindow,
                fallbackSnoozeEnabled = uiState.isSnoozeEnabled,
                fallbackBlinkItems = uiState.lockScreenBlinkItems,
                fallbackCountdownText = uiState.heroCountdownSubtitleText,
                fallbackProgressLeftLabel = uiState.progressLeftLabelText,
                fallbackProgressFraction = uiState.notificationProgressFraction,
                liveCountdownFlow = liveCountdownFlow,
                isTightDisplay = isTightDisplay,
                onEditPrayerTimes = { featuredPrayer?.let { onEditJamaahClicked(it) } },
                onToggleCountdownMode = onToggleCountdownMode
            ) { isSnoozeEnabledNow ->
                AlertConfigControls(
                    canMarkPrayedNow = canMarkPrayedNow,
                    unlockTimeFormatted = startsTimeFormatted,
                    isSnoozeEnabledNow = isSnoozeEnabledNow,
                    isIshaMissedAfterMidnight = uiState.isIshaMissedAfterMidnight,
                    isWithinAutoJamaahWindow = isWithinAutoJamaahWindow,
                    activePrayerLabel = prayerNameEnglish,
                    terms = terms,
                    isTightDisplay = isTightDisplay,
                    onMarkAsPrayedWithMode = onMarkAsPrayedWithMode,
                    onSnoozeFiveMinutes = onSnoozeFiveMinutes
                )
            }

            TestNotificationPanel(
                isAlertArmed = isAlertArmed,
                armedSummary = armedSummary,
                hiddenReason = nextEvent?.hiddenReason,
                isExpanded = isAlertPillExpanded,
                onToggleExpanded = { isAlertPillExpanded = !isAlertPillExpanded },
                onSendTestNotification = sendRealTestNotification,
                onPostLiveEventNotification = postLiveEventNotification
            )
        }
    }

    PrayerTimeConfigDialog(
        uiState = uiState,
        onSavePrayerTimeSettings = onSavePrayerTimeSettings,
        onDismissJamaahDialog = onDismissJamaahDialog
    )
}

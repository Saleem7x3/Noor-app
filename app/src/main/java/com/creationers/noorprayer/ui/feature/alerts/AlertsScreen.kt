package com.creationers.noorprayer.ui.feature.alerts

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import com.creationers.noorprayer.domain.PrayerEventType
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.notification.PrayerNotificationHelper
import com.creationers.noorprayer.ui.feature.home.PrayerTimeConfigDialog
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import kotlin.math.abs

@Composable
fun NotificationLockScreenContent(
    uiState: PrayerDashboardUiState,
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
    val colors = NoorTheme.colors
    val terms = uiState.terms
    val featuredPrayer = uiState.featuredPrayer
    val nextEvent = uiState.nextPrayerEvent

    val matchingPrayerItem = remember(uiState.prayers, nextEvent?.prayerId, featuredPrayer) {
        uiState.prayers.firstOrNull { it.id == nextEvent?.prayerId } ?: featuredPrayer
    }
    val displayPrayerName = nextEvent?.prayerNameLocalized ?: featuredPrayer?.nameEnglish ?: "Asr"
    val prayerArabic = matchingPrayerItem?.nameArabic ?: featuredPrayer?.nameArabic ?: "العصر"
    val eventLabel = nextEvent?.eventLabel ?: "Starts"
    val eventTargetTime = remember(nextEvent?.targetTimeFormatted, featuredPrayer?.pstMinutes) {
        nextEvent?.targetTimeFormatted
            ?: featuredPrayer?.let { PrayerTimeCalculator.formatMinutesTo12Hour(it.pstMinutes) }
            ?: "04:30 PM"
    }
    val eventTitle = nextEvent?.titleText ?: "$displayPrayerName $eventLabel · $eventTargetTime"

    val canMarkPrayedNow = (nextEvent?.canMarkCurrentPrayer == true) ||
        (uiState.isFeaturedPrayerActiveWindow && featuredPrayer?.canMarkPrayed == true) ||
        uiState.isIshaMissedAfterMidnight

    val activePrayerLabel = nextEvent?.activeUnprayedPrayerName ?: featuredPrayer?.nameEnglish ?: displayPrayerName
    val isWithinAutoJamaahWindow = remember(
        featuredPrayer?.jamaahMinutes,
        uiState.autoJamaahWindowMinutes,
        uiState.currentClockMinutesNow
    ) {
        featuredPrayer != null &&
            uiState.autoJamaahWindowMinutes > 0 &&
            abs(uiState.currentClockMinutesNow - featuredPrayer.jamaahMinutes) <= uiState.autoJamaahWindowMinutes
    }

    var showHijriStepper by remember { mutableStateOf(false) }
    var isAlertPillExpanded by remember { mutableStateOf(false) }

    val targetFraction = (nextEvent?.progressFraction ?: 0f).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 450),
        label = "next_event_loading_bar"
    )
    val displayPct = (animatedProgress * 100f).toInt().coerceIn(0, 100)
    val countdownText = remember(nextEvent?.remainingSeconds, uiState.heroCountdownSubtitleText) {
        if (nextEvent != null) {
            "In ${PrayerNotificationHelper.formatElapsedSecondsOrHours(nextEvent.remainingSeconds)}"
        } else {
            uiState.heroCountdownSubtitleText
        }
    }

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

    val accentForEvent = when (nextEvent?.eventType) {
        PrayerEventType.JAMAAH -> colors.accentEmerald
        PrayerEventType.PET -> colors.accentGold
        PrayerEventType.ADHAN -> colors.accentGold
        else -> colors.accentGold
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
                currentTimeFormatted = uiState.currentTimeFormatted,
                currentClockSeconds = uiState.currentClockSeconds,
                dayAndDateBadgeText = uiState.dayAndDateBadgeText,
                selectedCityName = uiState.selectedCity.name,
                isTightDisplay = isTightDisplay
            )

            LockPreviewCard(
                displayPrayerName = displayPrayerName,
                prayerArabic = prayerArabic,
                eventLabel = eventLabel,
                eventTargetTime = eventTargetTime,
                hiddenNotice = nextEvent?.hiddenReason,
                countdownText = countdownText,
                animatedProgress = animatedProgress,
                displayPct = displayPct,
                accentForEvent = accentForEvent,
                isTightDisplay = isTightDisplay,
                onEditPrayerTimes = { matchingPrayerItem?.let { onEditJamaahClicked(it) } }
            ) {
                AlertConfigControls(
                    canMarkPrayedNow = canMarkPrayedNow,
                    isIshaMissedAfterMidnight = uiState.isIshaMissedAfterMidnight,
                    isWithinAutoJamaahWindow = isWithinAutoJamaahWindow,
                    activePrayerLabel = activePrayerLabel,
                    terms = terms,
                    isTightDisplay = isTightDisplay,
                    onMarkAsPrayedWithMode = onMarkAsPrayedWithMode,
                    onSnoozeFiveMinutes = onSnoozeFiveMinutes,
                    onDismissNotification = onDismissNotification
                )
            }

            TestNotificationPanel(
                shouldShowNotification = nextEvent?.shouldShowNotification == true,
                eventTitle = eventTitle,
                hiddenReason = nextEvent?.hiddenReason,
                accentForEvent = accentForEvent,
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

package com.creationers.noorprayer.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.domain.PrayerEventType
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.notification.PrayerNotificationHelper
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.appleSpringClickable
import com.creationers.noorprayer.ui.theme.AmiriFontFamily
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.arabicCalligraphyStyle
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.ui.theme.withTabularDigits
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import java.util.Locale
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

    val displayPrayerName = nextEvent?.prayerNameLocalized ?: featuredPrayer?.nameEnglish ?: "Asr"
    val matchingPrayerItem = uiState.prayers.firstOrNull { it.id == nextEvent?.prayerId } ?: featuredPrayer
    val prayerArabic = matchingPrayerItem?.nameArabic ?: featuredPrayer?.nameArabic ?: "العصر"
    val eventLabel = nextEvent?.eventLabel ?: "Starts"
    val eventTargetTime = nextEvent?.targetTimeFormatted
        ?: featuredPrayer?.let { PrayerTimeCalculator.formatMinutesTo12Hour(it.pstMinutes) }
        ?: "04:30 PM"
    val eventTitle = nextEvent?.titleText ?: "$displayPrayerName $eventLabel · $eventTargetTime"

    val canMarkPrayedNow = (nextEvent?.canMarkCurrentPrayer == true) ||
        (uiState.isFeaturedPrayerActiveWindow && featuredPrayer?.canMarkPrayed == true) ||
        uiState.isIshaMissedAfterMidnight

    val activePrayerLabel = nextEvent?.activeUnprayedPrayerName ?: featuredPrayer?.nameEnglish ?: displayPrayerName
    val isWithinAutoJamaahWindow = featuredPrayer != null &&
        uiState.autoJamaahWindowMinutes > 0 &&
        abs(uiState.currentClockMinutesNow - featuredPrayer.jamaahMinutes) <= uiState.autoJamaahWindowMinutes

    var showHijriStepper by remember { mutableStateOf(false) }
    var isAlertPillExpanded by remember { mutableStateOf(false) }

    val targetFraction = (nextEvent?.progressFraction ?: 0f).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 450),
        label = "next_event_loading_bar"
    )
    val displayPct = (animatedProgress * 100f).toInt().coerceIn(0, 100)
    val countdownText = if (nextEvent != null) {
        "In ${PrayerNotificationHelper.formatElapsedSecondsOrHours(nextEvent.remainingSeconds)}"
    } else {
        uiState.heroCountdownSubtitleText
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

    val sendRealTestNotification = {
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

    val postLiveEventNotification = {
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
            // 1. Open Swiss Typographic Lock Clock directly on canvas
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = if (isTightDisplay) 8.dp else 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showHijriStepper = !showHijriStepper
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("hijri_date_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Lock screen & Hijri date adjustment",
                        tint = if (uiState.hijriDayOffset != 0) colors.accentGold else colors.inkTertiary,
                        modifier = Modifier.size(12.dp)
                    )
                    val offsetBadge = when {
                        uiState.hijriDayOffset > 0 -> " (+${uiState.hijriDayOffset}d)"
                        uiState.hijriDayOffset < 0 -> " (${uiState.hijriDayOffset}d)"
                        else -> ""
                    }
                    Text(
                        text = (uiState.hijriDateText.ifEmpty { "26 Rabi' al-Thani 1448 AH" }) + offsetBadge,
                        style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                        color = if (uiState.hijriDayOffset != 0) colors.accentGold else colors.inkSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                AnimatedVisibility(
                    visible = showHijriStepper,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    SwissInsetGroup(
                        cornerRadius = 12.dp,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .testTag("hijri_offset_stepper_bar")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "HIJRI MOONSIGHTING OFFSET",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = IbmPlexMonoFontFamily,
                                    letterSpacing = 0.9.sp,
                                    fontSize = 9.5.sp
                                ),
                                color = colors.inkTertiary
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.segmentedTrack)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                listOf(-2, -1, 0, 1, 2).forEach { dayOff ->
                                    val isSelected = uiState.hijriDayOffset == dayOff
                                    val label = when {
                                        dayOff == 0 -> "0d"
                                        dayOff > 0 -> "+${dayOff}d"
                                        else -> "${dayOff}d"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isSelected) colors.segmentedThumb else Color.Transparent)
                                            .clickable { onUpdateHijriOffset(dayOff) }
                                            .padding(vertical = 6.dp)
                                            .testTag("hijri_offset_chip_$dayOff"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                            color = if (isSelected) colors.accentGold else colors.inkSecondary,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val clockMain = uiState.currentTimeFormatted.substringBefore(" ")
                val clockPeriod = uiState.currentTimeFormatted.substringAfter(" ", "PM")
                val secondsFormatted = String.format(Locale.US, ":%02d", uiState.currentClockSeconds)

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = clockMain,
                        style = MaterialTheme.typography.displayLarge.withTabularDigits(),
                        fontSize = if (isTightDisplay) 48.sp else 60.sp,
                        lineHeight = if (isTightDisplay) 52.sp else 64.sp,
                        letterSpacing = (-2.2).sp,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .testTag("clock_seconds_pill"),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = secondsFormatted,
                            style = MaterialTheme.typography.labelMedium.asMonoPrecision(),
                            fontSize = if (isTightDisplay) 12.sp else 13.sp,
                            color = colors.accentGold,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = clockPeriod,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = IbmPlexMonoFontFamily),
                            fontSize = 10.sp,
                            color = colors.inkTertiary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val dayParts = uiState.dayAndDateBadgeText.split(" • ")
                val englishDayPart = dayParts.firstOrNull().orEmpty()
                val arabicDayPart = dayParts.getOrNull(1).orEmpty()

                Text(
                    text = buildAnnotatedString {
                        append(englishDayPart)
                        if (arabicDayPart.isNotEmpty()) {
                            append(" · ")
                            withStyle(
                                SpanStyle(
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accentGold,
                                    fontSize = 14.5.sp,
                                    letterSpacing = 0.sp
                                )
                            ) {
                                append(arabicDayPart)
                            }
                        }
                        append(" · ${uiState.selectedCity.name}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            // 2. Simplified Immediate Next-Event Notification Card
            SwissInsetGroup(
                borderColor = colors.hairline,
                modifier = Modifier.testTag("dynamic_notification_banner")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (isTightDisplay) 16.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Header: Next Event Badge + Target Clock Time
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accentForEvent)
                            )
                            AutoSizeSingleLineText(
                                text = "NEXT EVENT · ${eventLabel.uppercase(Locale.US)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = IbmPlexMonoFontFamily,
                                    letterSpacing = 0.7.sp
                                ),
                                maxFontSize = 10.sp,
                                minFontSize = 8.sp,
                                color = colors.inkSecondary
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    matchingPrayerItem?.let { onEditJamaahClicked(it) }
                                }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .testTag("minutes_until_jamaah_badge")
                        ) {
                            AutoSizeSingleLineText(
                                text = eventTargetTime,
                                style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                maxFontSize = 11.sp,
                                minFontSize = 9.sp,
                                color = accentForEvent,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit prayer times",
                                tint = accentForEvent,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }

                    // Single Focused Event Headline
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "$displayPrayerName $eventLabel",
                                style = MaterialTheme.typography.headlineMedium,
                                fontSize = if (isTightDisplay) 23.sp else 26.sp,
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("next_event_headline")
                            )
                            Text(
                                text = prayerArabic,
                                style = arabicCalligraphyStyle(
                                    fontSize = if (isTightDisplay) 19.sp else 22.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = colors.accentGold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(bottom = 1.dp)
                            )
                        }

                        val hiddenNotice = nextEvent?.hiddenReason
                        if (!hiddenNotice.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.testTag("notification_hidden_reason_label")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = null,
                                    tint = colors.inkTertiary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = hiddenNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkTertiary
                                )
                            }
                        }
                    }

                    // Single Clean Loading Bar filling 0% -> 100% until this exact event's time
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AutoSizeSingleLineText(
                                text = countdownText,
                                style = MaterialTheme.typography.labelLarge.withTabularDigits(),
                                maxFontSize = if (isTightDisplay) 12.5.sp else 13.5.sp,
                                minFontSize = 10.sp,
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("lock_screen_countdown_above_bar")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$displayPct%",
                                style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                color = colors.inkTertiary,
                                modifier = Modifier.testTag("next_event_progress_percent")
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.hairline)
                                .testTag("notification_progress_bar")
                        ) {
                            val fillFrac = if (animatedProgress <= 0.001f) 0f else animatedProgress.coerceIn(0.02f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillFrac)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accentForEvent)
                            )
                        }
                    }

                    // Action Buttons matching the Android system notification (Mark as Prayed, Snooze 5m, Dismiss)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (canMarkPrayedNow) {
                            Button(
                                onClick = { onMarkAsPrayedWithMode(null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("notification_mark_as_prayed_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.inkPrimary,
                                    contentColor = colors.surfaceCard
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Mark as Prayed",
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                val buttonLabel = when {
                                    uiState.isIshaMissedAfterMidnight -> "Log Isha Make-Up (Qada)"
                                    isWithinAutoJamaahWindow ->
                                        "Mark $activePrayerLabel Prayed · ${terms.jamaah}"
                                    else -> "Mark $activePrayerLabel Prayed"
                                }
                                AutoSizeSingleLineText(
                                    text = buttonLabel,
                                    style = MaterialTheme.typography.labelLarge.withTabularDigits(),
                                    maxFontSize = if (isTightDisplay) 12.sp else 13.sp,
                                    minFontSize = 9.5.sp,
                                    color = colors.surfaceCard,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            if (!uiState.isIshaMissedAfterMidnight) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onMarkAsPrayedWithMode(true) }
                                            .padding(vertical = 7.dp)
                                            .testTag("lock_mark_in_jamaah_chip"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Mosque,
                                            contentDescription = null,
                                            tint = colors.accentEmerald,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = terms.jamaah,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontSize = 12.sp,
                                            color = colors.accentEmerald,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(0.5.dp)
                                            .height(16.dp)
                                            .background(colors.hairline)
                                    )

                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onMarkAsPrayedWithMode(false) }
                                            .padding(vertical = 7.dp)
                                            .testTag("lock_mark_individually_chip"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = colors.inkSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Individual",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontSize = 12.sp,
                                            color = colors.inkPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            AppleHairlineDivider()
                        }

                        // Snooze 5m & Dismiss row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSnoozeFiveMinutes()
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.5.dp, colors.hairlineStrong),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("notification_snooze_5m_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Snooze,
                                    contentDescription = "Snooze 5 minutes",
                                    tint = colors.inkPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                AutoSizeSingleLineText(
                                    text = "Snooze 5m",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxFontSize = 12.sp,
                                    minFontSize = 9.5.sp,
                                    color = colors.inkPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDismissNotification()
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.5.dp, colors.hairlineStrong),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("notification_dismiss_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss notification",
                                    tint = colors.inkSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                AutoSizeSingleLineText(
                                    text = "Dismiss",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxFontSize = 12.sp,
                                    minFontSize = 9.5.sp,
                                    color = colors.inkSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // 3. Quiet System Alert Status + Real Test / Post Live Alert Controls
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .appleSpringClickable(shape = RoundedCornerShape(8.dp)) {
                            isAlertPillExpanded = !isAlertPillExpanded
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("trigger_system_notification_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (nextEvent?.shouldShowNotification == true) accentForEvent else colors.inkTertiary
                            )
                    )
                    AutoSizeSingleLineText(
                        text = if (nextEvent?.shouldShowNotification == true) {
                            "Live Alert · $eventTitle"
                        } else {
                            "Alert Paused · ${nextEvent?.hiddenReason ?: eventTitle}"
                        },
                        style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                        maxFontSize = 10.5.sp,
                        minFontSize = 8.5.sp,
                        color = colors.inkSecondary
                    )
                    Icon(
                        imageVector = if (isAlertPillExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Expand alert test actions",
                        tint = colors.inkTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                }

                AnimatedVisibility(
                    visible = isAlertPillExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = sendRealTestNotification,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.5.dp, colors.hairlineStrong),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.inkPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("send_test_notification_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = colors.accentGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AutoSizeSingleLineText(
                                text = "Send Test",
                                style = MaterialTheme.typography.labelLarge,
                                maxFontSize = 12.sp,
                                minFontSize = 9.5.sp,
                                color = colors.inkPrimary
                            )
                        }

                        OutlinedButton(
                            onClick = postLiveEventNotification,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.5.dp, colors.accentGold.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accentGold),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("post_live_notification_button")
                        ) {
                            AutoSizeSingleLineText(
                                text = "Post Live Alert",
                                style = MaterialTheme.typography.labelLarge,
                                maxFontSize = 12.sp,
                                minFontSize = 9.5.sp,
                                color = colors.accentGold
                            )
                        }
                    }
                }
            }
        }
    }

    PrayerTimeConfigDialog(
        uiState = uiState,
        onSavePrayerTimeSettings = onSavePrayerTimeSettings,
        onDismissJamaahDialog = onDismissJamaahDialog
    )
}

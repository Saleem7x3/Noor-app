package com.creationers.noorprayer.ui.feature.alerts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.theme.AmiriFontFamily
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.arabicCalligraphyStyle
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.ui.theme.withTabularDigits
import com.creationers.noorprayer.viewmodel.LiveCountdownUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

private val HIJRI_OFFSETS = listOf(-2, -1, 0, 1, 2)

@Composable
internal fun LockScreenClockHeader(
    hijriDateText: String,
    hijriDayOffset: Int,
    showHijriStepper: Boolean,
    onToggleHijriStepper: () -> Unit,
    onUpdateHijriOffset: (Int) -> Unit,
    fallbackTimeFormatted: String,
    fallbackClockSeconds: Int,
    liveCountdownFlow: StateFlow<LiveCountdownUiState>? = null,
    dayAndDateBadgeText: String,
    selectedCityName: String,
    isTightDisplay: Boolean
) {
    val colors = NoorTheme.colors
    val haptics = LocalHapticFeedback.current
    val liveCountdown = liveCountdownFlow?.collectAsStateWithLifecycle()?.value
    val currentTimeFormatted = liveCountdown?.currentTimeFormatted ?: fallbackTimeFormatted
    val currentClockSeconds = liveCountdown?.currentClockSeconds ?: fallbackClockSeconds

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = if (isTightDisplay) 8.dp else 18.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleHijriStepper()
                }
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .testTag("hijri_date_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Lock screen & Hijri date adjustment",
                tint = if (hijriDayOffset != 0) colors.accentGold else colors.inkTertiary,
                modifier = Modifier.size(12.dp)
            )
            val offsetBadge = when {
                hijriDayOffset > 0 -> " (+${hijriDayOffset}d)"
                hijriDayOffset < 0 -> " (${hijriDayOffset}d)"
                else -> ""
            }
            Text(
                text = (hijriDateText.ifEmpty { "26 Rabi' al-Thani 1448 AH" }) + offsetBadge,
                style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                color = if (hijriDayOffset != 0) colors.accentGold else colors.inkSecondary,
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
                        HIJRI_OFFSETS.forEach { dayOff ->
                            val isSelected = hijriDayOffset == dayOff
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

        val clockMain = remember(currentTimeFormatted) { currentTimeFormatted.substringBefore(" ") }
        val clockPeriod = remember(currentTimeFormatted) { currentTimeFormatted.substringAfter(" ", "PM") }
        val secondsFormatted = remember(currentClockSeconds) {
            String.format(Locale.US, ":%02d", currentClockSeconds)
        }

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

        val daySubtitle = remember(dayAndDateBadgeText, selectedCityName, colors.accentGold) {
            val dayParts = dayAndDateBadgeText.split(" • ")
            val englishDayPart = dayParts.firstOrNull().orEmpty()
            val arabicDayPart = dayParts.getOrNull(1).orEmpty()
            buildAnnotatedString {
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
                append(" · $selectedCityName")
            }
        }

        Text(
            text = daySubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

@Composable
internal fun LockPreviewCard(
    featuredPrayerId: String = "",
    headerStatusLabel: String,
    jamaahPillText: String,
    prayerNameEnglish: String,
    prayerNameArabic: String,
    startsTimeFormatted: String,
    adhanLabelUpper: String,
    adhanTimeFormatted: String,
    endsTimeFormatted: String,
    adhanCheckpointLabel: String,
    jamaahCheckpointLabel: String,
    adhanCheckpointFraction: Float,
    jamaahCheckpointFraction: Float,
    isFeaturedPrayerActiveWindow: Boolean,
    isIshaMissedAfterMidnight: Boolean,
    fallbackUrgentEndOfWindow: Boolean,
    fallbackSnoozeEnabled: Boolean,
    fallbackBlinkItems: List<String>,
    fallbackCountdownText: String,
    fallbackProgressLeftLabel: String = "",
    fallbackProgressFraction: Float,
    liveCountdownFlow: StateFlow<LiveCountdownUiState>? = null,
    isTightDisplay: Boolean,
    onEditPrayerTimes: () -> Unit,
    onToggleCountdownMode: () -> Unit,
    actionsContent: @Composable (isSnoozeEnabledNow: Boolean) -> Unit
) {
    val colors = NoorTheme.colors
    val haptics = LocalHapticFeedback.current
    val liveCountdown = liveCountdownFlow?.collectAsStateWithLifecycle()?.value

    val isUrgentNow = (liveCountdown?.isUrgentEndOfWindow ?: fallbackUrgentEndOfWindow) || isIshaMissedAfterMidnight
    val isSnoozeEnabledNow = liveCountdown?.isSnoozeEnabled ?: fallbackSnoozeEnabled
    val accentColor = when {
        isUrgentNow -> colors.accentCoral
        isFeaturedPrayerActiveWindow -> colors.accentEmerald
        else -> colors.accentGold
    }

    val rawProgress = if (isFeaturedPrayerActiveWindow) {
        (liveCountdown?.notificationProgressFraction ?: fallbackProgressFraction).coerceIn(0f, 1f)
    } else {
        0f
    }

    // Discord-style sweep-and-settle intro animation: sweeps 0% -> 100% and settles smoothly to live X%
    // whenever Screen 1 opens or the active/featured prayer changes.
    val latestTargetProgress by rememberUpdatedState(rawProgress)
    val progressAnimatable = remember { Animatable(0f) }
    var introSweepCompleted by remember { mutableStateOf(false) }
    val sweepTriggerKey = remember(featuredPrayerId, prayerNameEnglish, isFeaturedPrayerActiveWindow) {
        "${featuredPrayerId.ifEmpty { prayerNameEnglish }}|$isFeaturedPrayerActiveWindow"
    }

    LaunchedEffect(sweepTriggerKey) {
        introSweepCompleted = false
        progressAnimatable.snapTo(0f)
        progressAnimatable.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
        progressAnimatable.animateTo(
            targetValue = latestTargetProgress,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )
        introSweepCompleted = true
    }

    LaunchedEffect(rawProgress, introSweepCompleted) {
        if (introSweepCompleted) {
            progressAnimatable.animateTo(
                targetValue = rawProgress,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }

    val animatedProgress = progressAnimatable.value.coerceIn(0f, 1f)
    val displayPct = (animatedProgress * 100f).toInt().coerceIn(0, 100)

    val liveStageHeaderText = remember(
        liveCountdown?.progressLeftLabelText,
        fallbackProgressLeftLabel,
        isFeaturedPrayerActiveWindow,
        isIshaMissedAfterMidnight,
        prayerNameEnglish
    ) {
        (liveCountdown?.progressLeftLabelText ?: fallbackProgressLeftLabel)
            .takeIf { it.isNotBlank() }
            ?: when {
                isIshaMissedAfterMidnight -> "Late night Isha • Mark before Fajr"
                isFeaturedPrayerActiveWindow -> "$prayerNameEnglish window in progress"
                else -> "Waiting for $prayerNameEnglish to start"
            }
    }

    val blinkItems = remember(
        liveCountdown?.lockScreenBlinkItems,
        fallbackBlinkItems,
        fallbackCountdownText,
        isFeaturedPrayerActiveWindow
    ) {
        val candidate = liveCountdown?.lockScreenBlinkItems?.takeIf { it.isNotEmpty() }
            ?: fallbackBlinkItems.takeIf { it.isNotEmpty() }
            ?: listOf(fallbackCountdownText)
        if (isFeaturedPrayerActiveWindow) {
            // Waiting-only phrases ("Next prayer in...", "Prayer in...", "Starts in...") must never
            // appear during an active unprayed prayer window.
            candidate.filterNot { phrase ->
                phrase.startsWith("Next prayer in", ignoreCase = true) ||
                    phrase.startsWith("Prayer in", ignoreCase = true) ||
                    phrase.startsWith("Starts in", ignoreCase = true)
            }.ifEmpty { listOf(fallbackCountdownText) }
        } else {
            candidate
        }
    }

    var blinkIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(blinkItems.size, sweepTriggerKey) {
        blinkIndex = 0
        if (blinkItems.size > 1) {
            while (true) {
                delay(3_000L)
                blinkIndex = (blinkIndex + 1) % blinkItems.size
            }
        }
    }
    val safeBlinkIndex = if (blinkItems.isEmpty()) 0 else blinkIndex % blinkItems.size

    SwissInsetGroup(
        borderColor = if (isUrgentNow) colors.accentCoral.copy(alpha = 0.45f) else colors.hairline,
        modifier = Modifier.testTag("dynamic_notification_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isTightDisplay) 16.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: Status Label + Editable Jama'ah/Jamaat Pill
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
                            .background(accentColor)
                    )
                    AutoSizeSingleLineText(
                        text = headerStatusLabel.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = IbmPlexMonoFontFamily,
                            letterSpacing = 0.7.sp
                        ),
                        maxFontSize = 10.sp,
                        minFontSize = 8.sp,
                        color = if (isUrgentNow) colors.accentCoral else colors.inkSecondary,
                        modifier = Modifier.testTag("lock_screen_status_label")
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
                            onEditPrayerTimes()
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                        .testTag("minutes_until_jamaah_badge")
                ) {
                    AutoSizeSingleLineText(
                        text = jamaahPillText,
                        style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                        maxFontSize = 11.sp,
                        minFontSize = 9.sp,
                        color = colors.accentGold,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit prayer times",
                        tint = colors.accentGold,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }

            // Prayer Name + Arabic Calligraphy
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = prayerNameEnglish,
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = if (isTightDisplay) 25.sp else 28.sp,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("next_event_headline")
                )
                Text(
                    text = prayerNameArabic,
                    style = arabicCalligraphyStyle(
                        fontSize = if (isTightDisplay) 20.sp else 23.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.accentGold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(bottom = 1.dp)
                )
            }

            // Classic 3-Column Time Breakdown: STARTS | ADHAN/AZAN | ENDS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lock_screen_times_breakdown"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LockTimeColumn(
                    label = "STARTS",
                    value = startsTimeFormatted,
                    alignment = Alignment.Start,
                    isTightDisplay = isTightDisplay,
                    modifier = Modifier.weight(1f)
                )
                LockTimeColumn(
                    label = adhanLabelUpper,
                    value = adhanTimeFormatted,
                    alignment = Alignment.CenterHorizontally,
                    isTightDisplay = isTightDisplay,
                    modifier = Modifier.weight(1f)
                )
                LockTimeColumn(
                    label = "ENDS",
                    value = endsTimeFormatted,
                    alignment = Alignment.End,
                    isTightDisplay = isTightDisplay,
                    modifier = Modifier.weight(1f)
                )
            }

            // Live Stage Label Header + Rotating Countdown + Dual-Checkpoint Progress Bar (Azan & Jamaat)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Live Stage Label Header directly above the countdown & checkpoint bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lock_screen_stage_header"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutoSizeSingleLineText(
                        text = liveStageHeaderText,
                        style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                        maxFontSize = if (isTightDisplay) 10.sp else 10.5.sp,
                        minFontSize = 8.5.sp,
                        color = if (isUrgentNow) colors.accentCoral else colors.inkSecondary,
                        fontWeight = if (isUrgentNow) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$displayPct%",
                        style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("next_event_progress_percent")
                    )
                }

                // Rotating / Blinking Countdown Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            if (blinkItems.size > 1) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                blinkIndex = (blinkIndex + 1) % blinkItems.size
                            }
                            onToggleCountdownMode()
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(
                        targetState = safeBlinkIndex,
                        transitionSpec = {
                            (slideInVertically(tween(240)) { it / 2 } + fadeIn(tween(220)))
                                .togetherWith(slideOutVertically(tween(200)) { -it / 2 } + fadeOut(tween(180)))
                        },
                        modifier = Modifier.weight(1f),
                        label = "lock_screen_blink_countdown"
                    ) { idx ->
                        val currentPhrase = blinkItems.getOrElse(idx) { blinkItems.firstOrNull().orEmpty() }
                        AutoSizeSingleLineText(
                            text = currentPhrase,
                            style = MaterialTheme.typography.labelLarge.withTabularDigits(),
                            maxFontSize = if (isTightDisplay) 12.5.sp else 13.5.sp,
                            minFontSize = 10.sp,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("lock_screen_countdown_above_bar")
                        )
                    }
                    if (blinkItems.size > 1) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("lock_screen_blink_dots")
                        ) {
                            repeat(blinkItems.size) { dotIdx ->
                                Box(
                                    modifier = Modifier
                                        .size(if (dotIdx == safeBlinkIndex) 5.5.dp else 3.5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (dotIdx == safeBlinkIndex) accentColor
                                            else colors.hairlineStrong
                                        )
                                )
                            }
                        }
                    }
                }

                DualCheckpointProgressBar(
                    progress = animatedProgress,
                    adhanFraction = adhanCheckpointFraction,
                    jamaahFraction = jamaahCheckpointFraction,
                    adhanLabel = adhanCheckpointLabel,
                    jamaahLabel = jamaahCheckpointLabel,
                    activeColor = accentColor,
                    isActiveWindow = isFeaturedPrayerActiveWindow
                )
            }

            actionsContent(isSnoozeEnabledNow)
        }
    }
}

@Composable
private fun LockTimeColumn(
    label: String,
    value: String,
    alignment: Alignment.Horizontal,
    isTightDisplay: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = NoorTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = IbmPlexMonoFontFamily,
                fontSize = 9.5.sp,
                letterSpacing = 0.8.sp
            ),
            color = colors.inkTertiary,
            maxLines = 1,
            softWrap = false
        )
        AutoSizeSingleLineText(
            text = value,
            style = MaterialTheme.typography.labelLarge.asMonoPrecision(),
            maxFontSize = if (isTightDisplay) 12.5.sp else 13.5.sp,
            minFontSize = 10.sp,
            color = colors.inkPrimary,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun DualCheckpointProgressBar(
    progress: Float,
    adhanFraction: Float,
    jamaahFraction: Float,
    adhanLabel: String,
    jamaahLabel: String,
    activeColor: Color,
    isActiveWindow: Boolean
) {
    val colors = NoorTheme.colors
    val adhanPos = adhanFraction.coerceIn(0.10f, 0.72f)
    val jamaahPos = jamaahFraction.coerceIn((adhanPos + 0.14f).coerceAtMost(0.88f), 0.90f)
    val dotSize = 11.dp
    val pulseContainerSize = 20.dp

    val infiniteTransition = rememberInfiniteTransition(label = "checkpoint_highlight_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "checkpoint_pulse_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.50f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "checkpoint_pulse_alpha"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notification_progress_bar")
    ) {
        val barWidth = maxWidth
        val adhanPassed = progress >= adhanPos && progress > 0f
        val jamaahPassed = progress >= jamaahPos && progress > 0f
        val isAdhanPulsing = isActiveWindow && !adhanPassed
        val isJamaahPulsing = isActiveWindow && adhanPassed && !jamaahPassed
        val isLiveHeadPulsing = isActiveWindow && jamaahPassed && progress > 0.02f

        val adhanCenterX = barWidth * adhanPos
        val jamaahCenterX = barWidth * jamaahPos
        val headCenterX = barWidth * progress.coerceIn(0.02f, 0.98f)

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pulseContainerSize),
                contentAlignment = Alignment.CenterStart
            ) {
                // Rounded recessed track + smooth gradient progress fill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.segmentedTrack)
                ) {
                    val fillFrac = if (progress <= 0.001f) 0f else progress.coerceIn(0.02f, 1f)
                    if (fillFrac > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fillFrac)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            activeColor.copy(alpha = 0.72f),
                                            activeColor
                                        )
                                    )
                                )
                        )
                    }
                }

                // Pulsing halo ring on active/next checkpoint
                if (isAdhanPulsing) {
                    Box(
                        modifier = Modifier
                            .offset(
                                x = (adhanCenterX - dotSize / 2)
                                    .coerceIn(0.dp, (barWidth - dotSize).coerceAtLeast(0.dp))
                            )
                            .size(dotSize)
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                                alpha = pulseAlpha
                            }
                            .clip(CircleShape)
                            .background(colors.accentGold)
                    )
                }

                if (isJamaahPulsing) {
                    Box(
                        modifier = Modifier
                            .offset(
                                x = (jamaahCenterX - dotSize / 2)
                                    .coerceIn(0.dp, (barWidth - dotSize).coerceAtLeast(0.dp))
                            )
                            .size(dotSize)
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                                alpha = pulseAlpha
                            }
                            .clip(CircleShape)
                            .background(colors.accentEmerald)
                    )
                }

                // Adhan / Azan Checkpoint Ring
                Box(
                    modifier = Modifier
                        .offset(
                            x = (adhanCenterX - dotSize / 2)
                                .coerceIn(0.dp, (barWidth - dotSize).coerceAtLeast(0.dp))
                        )
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(if (adhanPassed) colors.accentGold else colors.surfaceCard)
                        .border(2.dp, colors.accentGold, CircleShape)
                        .testTag("checkpoint_adhan_marker")
                )

                // Jama'ah / Jamaat Checkpoint Ring
                Box(
                    modifier = Modifier
                        .offset(
                            x = (jamaahCenterX - dotSize / 2)
                                .coerceIn(0.dp, (barWidth - dotSize).coerceAtLeast(0.dp))
                        )
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(if (jamaahPassed) colors.accentEmerald else colors.surfaceCard)
                        .border(2.dp, colors.accentEmerald, CircleShape)
                        .testTag("checkpoint_jamaah_marker")
                )

                // Live leading-edge indicator pulse once past Jama'ah
                if (isLiveHeadPulsing) {
                    val headDotSize = 8.dp
                    val headOffsetX = (headCenterX - headDotSize / 2)
                        .coerceIn(0.dp, (barWidth - headDotSize).coerceAtLeast(0.dp))
                    Box(
                        modifier = Modifier
                            .offset(x = headOffsetX)
                            .size(headDotSize)
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                                alpha = pulseAlpha
                            }
                            .clip(CircleShape)
                            .background(activeColor)
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = headOffsetX)
                            .size(headDotSize)
                            .clip(CircleShape)
                            .background(activeColor)
                            .border(1.5.dp, colors.surfaceCard, CircleShape)
                    )
                }
            }

            // Checkpoint Micro-Labels beneath dots
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            ) {
                val adhanLabelWidth = 44.dp
                val jamaahLabelWidth = 54.dp
                val rawAdhanLabelX = adhanCenterX - (adhanLabelWidth / 2)
                val rawJamaahLabelX = jamaahCenterX - (jamaahLabelWidth / 2)
                val clampedAdhanX = rawAdhanLabelX.coerceIn(
                    0.dp,
                    (barWidth - adhanLabelWidth - jamaahLabelWidth - 4.dp).coerceAtLeast(0.dp)
                )
                val clampedJamaahX = rawJamaahLabelX.coerceIn(
                    (clampedAdhanX + adhanLabelWidth + 4.dp)
                        .coerceAtMost((barWidth - jamaahLabelWidth).coerceAtLeast(0.dp)),
                    (barWidth - jamaahLabelWidth).coerceAtLeast(0.dp)
                )

                Text(
                    text = adhanLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = if (adhanPassed || isAdhanPulsing) colors.accentGold else colors.inkTertiary,
                    fontWeight = if (adhanPassed || isAdhanPulsing) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .width(adhanLabelWidth)
                        .offset(x = clampedAdhanX)
                )

                Text(
                    text = jamaahLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = if (jamaahPassed || isJamaahPulsing) colors.accentEmerald else colors.inkTertiary,
                    fontWeight = if (jamaahPassed || isJamaahPulsing) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .width(jamaahLabelWidth)
                        .offset(x = clampedJamaahX)
                )
            }
        }
    }
}

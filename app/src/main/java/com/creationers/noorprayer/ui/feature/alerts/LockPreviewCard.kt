package com.creationers.noorprayer.ui.feature.alerts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.theme.AmiriFontFamily
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.arabicCalligraphyStyle
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.ui.theme.withTabularDigits
import java.util.Locale

private val HIJRI_OFFSETS = listOf(-2, -1, 0, 1, 2)

@Composable
internal fun LockScreenClockHeader(
    hijriDateText: String,
    hijriDayOffset: Int,
    showHijriStepper: Boolean,
    onToggleHijriStepper: () -> Unit,
    onUpdateHijriOffset: (Int) -> Unit,
    currentTimeFormatted: String,
    currentClockSeconds: Int,
    dayAndDateBadgeText: String,
    selectedCityName: String,
    isTightDisplay: Boolean
) {
    val colors = NoorTheme.colors
    val haptics = LocalHapticFeedback.current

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
    displayPrayerName: String,
    prayerArabic: String,
    eventLabel: String,
    eventTargetTime: String,
    hiddenNotice: String?,
    countdownText: String,
    animatedProgress: Float,
    displayPct: Int,
    accentForEvent: Color,
    isTightDisplay: Boolean,
    onEditPrayerTimes: () -> Unit,
    actionsContent: @Composable () -> Unit
) {
    val colors = NoorTheme.colors
    val haptics = LocalHapticFeedback.current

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
                            onEditPrayerTimes()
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

                if (!hiddenNotice.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.testTag("notification_hidden_reason_label")
                    ) {
                        Icon(
                            imageVector = NoorIcons.NotificationsOff,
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

            actionsContent()
        }
    }
}

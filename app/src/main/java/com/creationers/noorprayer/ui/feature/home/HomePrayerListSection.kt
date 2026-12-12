package com.creationers.noorprayer.ui.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.R
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.SwissSectionLabel
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.arabicCalligraphyStyle
import com.creationers.noorprayer.ui.theme.asMonoPrecision

@Composable
internal fun HomePrayerListSection(
    prayers: List<PrayerItemUiModel>,
    currentClockMinutesNow: Int,
    terms: IslamicTerms,
    isTightDisplay: Boolean,
    onTogglePrayer: (PrayerItemUiModel) -> Unit,
    onEditAdhanClicked: (PrayerItemUiModel) -> Unit,
    onEditJamaahClicked: (PrayerItemUiModel) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SwissSectionLabel(
            title = if (isTightDisplay) "Daily Prayers" else stringResource(R.string.daily_prayers_title),
            trailingText = "${terms.adhanUpper} · ${terms.jamaahUpper}"
        )

        SwissInsetGroup {
            prayers.forEachIndexed { index, prayer ->
                key(prayer.id) {
                    val activeProgressFraction = remember(
                        prayer.isCurrent,
                        prayer.pstMinutes,
                        prayer.endMinutes,
                        currentClockMinutesNow
                    ) {
                        if (prayer.isCurrent) {
                            val totalSpan = (prayer.endMinutes - prayer.pstMinutes).coerceAtLeast(1)
                            val elapsed = (currentClockMinutesNow - prayer.pstMinutes).coerceIn(0, totalSpan)
                            (elapsed.toFloat() / totalSpan.toFloat()).coerceIn(0.04f, 1f)
                        } else {
                            null
                        }
                    }

                    SwissPrayerRowItem(
                        prayer = prayer,
                        activeProgressFraction = activeProgressFraction,
                        onToggleCompleted = { onTogglePrayer(prayer) },
                        onEditAdhan = { onEditAdhanClicked(prayer) },
                        onEditJamaah = { onEditJamaahClicked(prayer) },
                        isCompact = isTightDisplay
                    )

                    if (index < prayers.lastIndex) {
                        AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SwissPrayerRowItem(
    prayer: PrayerItemUiModel,
    activeProgressFraction: Float?,
    onToggleCompleted: () -> Unit,
    onEditAdhan: () -> Unit,
    onEditJamaah: () -> Unit,
    isCompact: Boolean
) {
    val colors = NoorTheme.colors
    val isMissedQada = prayer.completionStatus == PrayerCompletionStatus.MISSED_QADA
    val isHighlighted = prayer.isCurrent || prayer.isNext
    val isLockedBeforePst = !prayer.isPrayed && !prayer.canMarkPrayed

    val pstFormatted = remember(prayer.pstMinutes) { PrayerTimeCalculator.formatMinutesTo12Hour(prayer.pstMinutes) }
    val endFormatted = remember(prayer.displayEndMinutes) { PrayerTimeCalculator.formatMinutesTo12Hour(prayer.displayEndMinutes) }
    val adhanFormatted = remember(prayer.adhanMinutes) { PrayerTimeCalculator.formatMinutesTo12Hour(prayer.adhanMinutes) }
    val jamaahFormatted = remember(prayer.jamaahMinutes) { PrayerTimeCalculator.formatMinutesTo12Hour(prayer.jamaahMinutes) }

    val rowBg = if (prayer.isCurrent) colors.surfaceCardHighlight else Color.Transparent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .testTag("prayer_row_${prayer.id.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 8.dp,
                    top = if (isCompact) 11.dp else 13.dp,
                    bottom = if (isCompact) 11.dp else 13.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Minimal Status Dot + Bilingual Name + Quiet Solar Window Range
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                prayer.isCurrent -> colors.accentGold
                                prayer.isPrayed -> colors.accentEmerald
                                isMissedQada -> colors.accentCoral
                                else -> colors.hairlineStrong
                            }
                        )
                )

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            text = prayer.nameEnglish,
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = if (isCompact) 15.sp else 16.sp,
                            color = when {
                                prayer.isCurrent -> colors.inkPrimary
                                isMissedQada -> colors.accentCoral
                                else -> colors.inkPrimary
                            },
                            fontWeight = if (prayer.isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = prayer.nameArabic,
                            style = arabicCalligraphyStyle(
                                fontSize = if (isCompact) 14.5.sp else 15.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isHighlighted) colors.accentGold else colors.inkTertiary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    AutoSizeSingleLineText(
                        text = "$pstFormatted – $endFormatted",
                        style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                        maxFontSize = 10.sp,
                        minFontSize = 8.5.sp,
                        color = colors.inkTertiary
                    )
                }
            }

            // Middle-Right: Clean Tappable Adhan & Jama'ah Columns
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Text(
                    text = adhanFormatted,
                    style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                    fontSize = if (isCompact) 10.5.sp else 11.sp,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onEditAdhan)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .testTag("edit_adhan_${prayer.id.lowercase()}")
                )
                Text(
                    text = jamaahFormatted,
                    style = MaterialTheme.typography.labelMedium.asMonoPrecision(),
                    fontSize = if (isCompact) 12.sp else 12.5.sp,
                    color = if (isHighlighted) colors.accentGold else colors.inkPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onEditJamaah)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .testTag("edit_jamaah_${prayer.id.lowercase()}")
                )
            }

            // Far Right: Accessible Circular Completion Control
            IconButton(
                onClick = onToggleCompleted,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("toggle_prayer_${prayer.id.lowercase()}")
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                prayer.isPrayed -> colors.accentEmerald
                                isMissedQada -> colors.accentCoralWash
                                else -> Color.Transparent
                            }
                        )
                        .then(
                            when {
                                prayer.isPrayed && prayer.isInJamaah ->
                                    Modifier.border(1.5.dp, colors.accentGold, CircleShape)
                                prayer.isPrayed -> Modifier
                                isMissedQada ->
                                    Modifier.border(1.dp, colors.accentCoral, CircleShape)
                                isLockedBeforePst ->
                                    Modifier.border(0.75.dp, colors.hairline, CircleShape)
                                else ->
                                    Modifier.border(1.25.dp, colors.hairlineStrong, CircleShape)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isMissedQada && !prayer.isPrayed -> {
                            Text(
                                text = "Q",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = IbmPlexMonoFontFamily),
                                fontSize = 10.sp,
                                color = colors.accentCoral,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        prayer.isPrayed && prayer.isInJamaah -> {
                            Icon(
                                imageVector = NoorIcons.Mosque,
                                contentDescription = "${prayer.nameEnglish} completed in Jama'ah",
                                tint = colors.onAccentEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        prayer.isPrayed -> {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "${prayer.nameEnglish} completed individually",
                                tint = colors.onAccentEmerald,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        isLockedBeforePst -> {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "${prayer.nameEnglish} unlocks at Start Time ($pstFormatted)",
                                tint = colors.inkTertiary.copy(alpha = 0.55f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }

        // Ultra-thin 1.5dp flush hairline progress along bottom edge of active prayer row
        if (activeProgressFraction != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(colors.hairline)
                    .testTag("active_prayer_row_mini_progress_${prayer.id.lowercase()}")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(activeProgressFraction.coerceIn(0.04f, 1f))
                        .background(if (prayer.isPrayed) colors.accentEmerald else colors.accentGold)
                )
            }
        }
    }
}

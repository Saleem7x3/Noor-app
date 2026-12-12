package com.creationers.noorprayer.ui.feature.home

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.data.SolarWarningItemUiModel
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision

@Composable
internal fun HomeMakruhCard(
    solarWarnings: List<SolarWarningItemUiModel>,
    isExpanded: Boolean,
    isTightDisplay: Boolean,
    onToggleExpanded: () -> Unit
) {
    val colors = NoorTheme.colors
    val activeSolarWarning = remember(solarWarnings) {
        solarWarnings.firstOrNull { it.isActiveNow }
    }
    val anyActiveSolarWarning = activeSolarWarning != null
    val activeSolarTitle = activeSolarWarning?.title

    SwissInsetGroup(
        borderColor = if (anyActiveSolarWarning) colors.accentCoral.copy(alpha = 0.5f) else colors.hairline,
        containerColor = if (anyActiveSolarWarning) colors.accentCoralWash else colors.surfaceCard,
        modifier = Modifier.testTag("collapsible_solar_warning_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpanded)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (anyActiveSolarWarning) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(colors.accentCoral)
                        )
                    }
                    Text(
                        text = if (anyActiveSolarWarning) {
                            "Prohibited Window Active · $activeSolarTitle"
                        } else {
                            "Prohibited Solar Windows"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (anyActiveSolarWarning) colors.accentCoral else colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse prohibited solar times" else "Expand prohibited solar times",
                    tint = colors.inkTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (!isExpanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    solarWarnings.forEachIndexed { idx, warning ->
                        key(warning.id) {
                            val shortLabel = remember(warning.id, warning.title) {
                                when {
                                    warning.id.contains("SUNRISE", ignoreCase = true) ||
                                        warning.title.contains("Rising", ignoreCase = true) -> "SUNRISE"
                                    warning.id.contains("ZENITH", ignoreCase = true) ||
                                        warning.id.contains("ZAWAL", ignoreCase = true) ||
                                        warning.title.contains("Head", ignoreCase = true) -> "ZAWAL"
                                    else -> "SUNSET"
                                }
                            }
                            val startFormatted = remember(warning.startMinutes) {
                                PrayerTimeCalculator.formatMinutesTo12Hour(warning.startMinutes)
                            }
                            val align = when (idx) {
                                0 -> Alignment.Start
                                solarWarnings.lastIndex -> Alignment.End
                                else -> Alignment.CenterHorizontally
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = align,
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                AutoSizeSingleLineText(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = IbmPlexMonoFontFamily,
                                        letterSpacing = 0.6.sp
                                    ),
                                    maxFontSize = 9.sp,
                                    minFontSize = 7.5.sp,
                                    color = if (warning.isActiveNow) colors.accentCoral else colors.inkTertiary
                                )
                                AutoSizeSingleLineText(
                                    text = startFormatted,
                                    style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                    maxFontSize = 10.5.sp,
                                    minFontSize = 8.5.sp,
                                    color = if (warning.isActiveNow) colors.accentCoral else colors.inkSecondary,
                                    fontWeight = if (warning.isActiveNow) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                solarWarnings.forEach { warningItem ->
                    key(warningItem.id) {
                        AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SolarWarningRowItem(
                            item = warningItem,
                            isCompact = isTightDisplay
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SolarWarningRowItem(
    item: SolarWarningItemUiModel,
    isCompact: Boolean
) {
    val colors = NoorTheme.colors
    val startFormatted = remember(item.startMinutes) { PrayerTimeCalculator.formatMinutesTo12Hour(item.startMinutes) }
    val endFormatted = remember(item.endMinutes) { PrayerTimeCalculator.formatMinutesTo12Hour(item.endMinutes) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (item.isActiveNow) colors.accentCoralWash else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = if (isCompact) 10.dp else 11.dp)
            .testTag("solar_warning_row_${item.id.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodySmall,
            color = if (item.isActiveNow) colors.accentCoral else colors.inkSecondary,
            fontWeight = if (item.isActiveNow) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        AutoSizeSingleLineText(
            text = "$startFormatted – $endFormatted",
            style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
            maxFontSize = 10.5.sp,
            minFontSize = 8.5.sp,
            color = if (item.isActiveNow) colors.accentCoral else colors.inkPrimary,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End
        )
    }
}

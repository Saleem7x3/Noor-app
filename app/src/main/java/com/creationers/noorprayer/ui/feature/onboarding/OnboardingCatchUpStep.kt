package com.creationers.noorprayer.ui.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.domain.usecase.OnboardingCatchUpContext
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.arabicCalligraphyStyle
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.viewmodel.OnboardingCatchUpChoice

@Composable
internal fun OnboardingCatchUpStep(
    catchUpContext: OnboardingCatchUpContext,
    terms: IslamicTerms,
    selections: MutableMap<String, OnboardingCatchUpChoice>
) {
    val colors = NoorTheme.colors

    OnboardingStepHeader(
        title = catchUpContext.heading,
        arabicLabel = "الصلوات",
        subtitle = catchUpContext.subtitle
    )

    if (catchUpContext.prayers.isEmpty()) {
        SwissInsetGroup(borderColor = colors.accentEmerald.copy(alpha = 0.4f)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Fresh Start Ahead",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accentEmerald,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "No prayers have passed yet for today. Continue to pick how you'd like Analytics to track your history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
        }
        return
    }

    // Quick Batch Actions
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickBatchPill(
            label = "All ${terms.jamaah}",
            accentColor = colors.accentEmerald,
            onClick = {
                catchUpContext.prayers.forEach { p ->
                    selections[p.prayerId] = OnboardingCatchUpChoice.JAMAAH
                }
            },
            modifier = Modifier
                .weight(1f)
                .testTag("onboarding_catchup_all_jamaah")
        )
        QuickBatchPill(
            label = "All Solo",
            accentColor = colors.accentGold,
            onClick = {
                catchUpContext.prayers.forEach { p ->
                    selections[p.prayerId] = OnboardingCatchUpChoice.SOLO
                }
            },
            modifier = Modifier
                .weight(1f)
                .testTag("onboarding_catchup_all_solo")
        )
        QuickBatchPill(
            label = "Clear",
            accentColor = colors.inkSecondary,
            onClick = { selections.clear() },
            modifier = Modifier
                .weight(0.7f)
                .testTag("onboarding_catchup_clear")
        )
    }

    SwissInsetGroup(modifier = Modifier.testTag("onboarding_catchup_prayers_card")) {
        Column(modifier = Modifier.fillMaxWidth()) {
            catchUpContext.prayers.forEachIndexed { idx, row ->
                key(row.prayerId) {
                    val current = selections[row.prayerId] ?: OnboardingCatchUpChoice.UNMARKED
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("onboarding_catchup_row_${row.prayerId.lowercase()}"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = row.nameEnglish,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = row.nameArabic,
                                    style = arabicCalligraphyStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                    color = colors.accentGold
                                )
                            }

                            Text(
                                text = PrayerTimeCalculator.formatMinutesTo12Hour(row.pstMinutes),
                                style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                color = colors.inkTertiary
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.segmentedTrack)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            CatchUpOptionChip(
                                label = terms.jamaah,
                                selected = current == OnboardingCatchUpChoice.JAMAAH,
                                activeColor = colors.accentEmerald,
                                onClick = {
                                    selections[row.prayerId] = if (current == OnboardingCatchUpChoice.JAMAAH) {
                                        OnboardingCatchUpChoice.UNMARKED
                                    } else {
                                        OnboardingCatchUpChoice.JAMAAH
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_chip_jamaah_${row.prayerId.lowercase()}")
                            )
                            CatchUpOptionChip(
                                label = "Solo",
                                selected = current == OnboardingCatchUpChoice.SOLO,
                                activeColor = colors.accentGold,
                                onClick = {
                                    selections[row.prayerId] = if (current == OnboardingCatchUpChoice.SOLO) {
                                        OnboardingCatchUpChoice.UNMARKED
                                    } else {
                                        OnboardingCatchUpChoice.SOLO
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_chip_solo_${row.prayerId.lowercase()}")
                            )
                            CatchUpOptionChip(
                                label = "Qaza",
                                selected = current == OnboardingCatchUpChoice.QAZA_DONE,
                                activeColor = colors.accentGoldBright,
                                onClick = {
                                    selections[row.prayerId] = if (current == OnboardingCatchUpChoice.QAZA_DONE) {
                                        OnboardingCatchUpChoice.UNMARKED
                                    } else {
                                        OnboardingCatchUpChoice.QAZA_DONE
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_chip_qaza_${row.prayerId.lowercase()}")
                            )
                            CatchUpOptionChip(
                                label = "Missed",
                                selected = current == OnboardingCatchUpChoice.MISSED,
                                activeColor = colors.accentCoral,
                                onClick = {
                                    selections[row.prayerId] = if (current == OnboardingCatchUpChoice.MISSED) {
                                        OnboardingCatchUpChoice.UNMARKED
                                    } else {
                                        OnboardingCatchUpChoice.MISSED
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_chip_missed_${row.prayerId.lowercase()}")
                            )
                        }
                    }

                    if (idx < catchUpContext.prayers.lastIndex) {
                        AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickBatchPill(
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorTheme.colors
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(colors.surfaceCard)
            .border(0.5.dp, colors.hairlineStrong, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        AutoSizeSingleLineText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxFontSize = 11.5.sp,
            minFontSize = 9.sp,
            color = accentColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CatchUpOptionChip(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) colors.segmentedThumb else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        AutoSizeSingleLineText(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxFontSize = 11.sp,
            minFontSize = 8.5.sp,
            color = if (selected) activeColor else colors.inkSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

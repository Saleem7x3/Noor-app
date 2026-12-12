package com.creationers.noorprayer.ui.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.domain.usecase.OnboardingCatchUpContext
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.SwissSectionLabel
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.withTabularDigits
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState

@Composable
internal fun OnboardingAnalyticsStartStep(
    uiState: PrayerDashboardUiState,
    catchUpContext: OnboardingCatchUpContext,
    loggedCatchUpCount: Int,
    ignorePriorDays: Boolean,
    onSelectIgnorePriorDays: (Boolean) -> Unit
) {
    OnboardingStepHeader(
        title = "Analytics Starting Point",
        arabicLabel = "الإحصائيات",
        subtitle = "Choose how earlier days and weeks in your 7-week Analytics grid should be handled."
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AnalyticsChoiceCard(
            title = "Start Fresh from Today",
            badge = "RECOMMENDED",
            description = "Ignore prior days and weeks in your streak, Qaza, and consistency stats. Earlier squares appear in a muted color and remain tappable if you ever want to log a past day.",
            selected = ignorePriorDays,
            onClick = { onSelectIgnorePriorDays(true) },
            testTag = "onboarding_analytics_start_fresh_card"
        )

        AnalyticsChoiceCard(
            title = "Mark Prior Days Manually",
            badge = "FULL 7-WEEK GRID",
            description = "Keep all prior days in the 7-week Analytics grid open so you can manually fill in earlier prayers at your own pace.",
            selected = !ignorePriorDays,
            onClick = { onSelectIgnorePriorDays(false) },
            testTag = "onboarding_analytics_manual_prior_card"
        )
    }

    // Concise Setup Summary
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwissSectionLabel(title = "Ready Summary")
        SwissInsetGroup {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryKeyValueRow("Location", "${uiState.selectedCity.name}, ${uiState.selectedCity.country}")
                AppleHairlineDivider()
                SummaryKeyValueRow("Calculation", uiState.calculationConfig.shortSummaryBadge)
                AppleHairlineDivider()
                SummaryKeyValueRow(
                    label = if (catchUpContext.isPastMidnightYesterdayMode) "Yesterday's Catch-Up" else "Today's Catch-Up",
                    value = if (loggedCatchUpCount > 0) "$loggedCatchUpCount prayers marked" else "Starting fresh"
                )
                AppleHairlineDivider()
                SummaryKeyValueRow(
                    label = "Analytics History",
                    value = if (ignorePriorDays) "Ignore prior days (muted)" else "Manual prior days"
                )
            }
        }
    }
}

@Composable
private fun AnalyticsChoiceCard(
    title: String,
    badge: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = NoorTheme.colors
    SwissInsetGroup(
        borderColor = if (selected) colors.accentGold else colors.hairline,
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.accentGold else Color.Transparent)
                    .then(
                        if (!selected) {
                            Modifier.border(1.25.dp, colors.hairlineStrong, CircleShape)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.onAccentGold,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 9.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = if (selected) colors.accentGold else colors.inkTertiary
                    )
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
        }
    }
}

@Composable
private fun SummaryKeyValueRow(
    label: String,
    value: String
) {
    val colors = NoorTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.withTabularDigits(),
            color = colors.inkPrimary,
            fontWeight = FontWeight.Medium
        )
    }
}

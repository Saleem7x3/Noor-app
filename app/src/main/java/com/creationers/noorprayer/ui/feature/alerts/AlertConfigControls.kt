package com.creationers.noorprayer.ui.feature.alerts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.withTabularDigits

@Composable
internal fun AlertConfigControls(
    canMarkPrayedNow: Boolean,
    unlockTimeFormatted: String,
    isSnoozeEnabledNow: Boolean,
    isIshaMissedAfterMidnight: Boolean,
    isWithinAutoJamaahWindow: Boolean,
    activePrayerLabel: String,
    terms: IslamicTerms,
    isTightDisplay: Boolean,
    onMarkAsPrayedWithMode: (Boolean?) -> Unit,
    onSnoozeFiveMinutes: () -> Unit
) {
    val colors = NoorTheme.colors
    val haptics = LocalHapticFeedback.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!canMarkPrayedNow) {
            // Classic muted locked button before prayer starts ("Unlocks at 12:15 PM")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.segmentedTrack)
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMarkAsPrayedWithMode(null)
                    }
                    .testTag("notification_mark_as_prayed_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Locked until prayer starts",
                        tint = colors.inkTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    AutoSizeSingleLineText(
                        text = "Unlocks at $unlockTimeFormatted",
                        style = MaterialTheme.typography.labelLarge.withTabularDigits(),
                        maxFontSize = if (isTightDisplay) 12.sp else 13.sp,
                        minFontSize = 10.sp,
                        color = colors.inkTertiary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else {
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
                    isIshaMissedAfterMidnight -> "Log Isha Make-Up (Qada)"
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

            if (!isIshaMissedAfterMidnight) {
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
                            imageVector = NoorIcons.Mosque,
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

            if (isSnoozeEnabledNow) {
                AppleHairlineDivider()
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSnoozeFiveMinutes()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.5.dp, colors.hairlineStrong),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .testTag("notification_snooze_5m_button")
                ) {
                    Icon(
                        imageVector = NoorIcons.Snooze,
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
            }
        }
    }
}

package com.creationers.noorprayer.ui.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.arabicCalligraphyStyle
import com.creationers.noorprayer.ui.theme.withTabularDigits

@Composable
internal fun PrayerCompletionChoiceDialog(
    prayer: PrayerItemUiModel,
    isWithinJamaahWindow: Boolean,
    autoJamaahWindowMinutes: Int,
    onChooseMode: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    terms: IslamicTerms = IslamicTerms.International
) {
    val colors = NoorTheme.colors
    val jamaahFormatted = remember(prayer.jamaahMinutes) {
        PrayerTimeCalculator.formatMinutesTo12Hour(prayer.jamaahMinutes)
    }
    val isQaza = prayer.completionStatus == PrayerCompletionStatus.MISSED_QADA
    val congregationWord = terms.congregationLabel(prayer.settingsKey == "JUMUAH")

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("prayer_completion_choice_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceCard,
            border = BorderStroke(0.5.dp, colors.hairline),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Log ${prayer.nameEnglish}",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = prayer.nameArabic,
                                style = arabicCalligraphyStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                                color = colors.accentGold
                            )
                        }
                        Text(
                            text = if (isQaza) {
                                "Record Qaza make-up or congregation"
                            } else {
                                "Select how you performed ${prayer.nameEnglish}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("dismiss_completion_choice_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = colors.inkTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AppleHairlineDivider()

                // Option 1: Prayed in Jama'ah
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isWithinJamaahWindow) colors.accentEmeraldWash.copy(alpha = 0.55f) else Color.Transparent)
                        .clickable { onChooseMode(true) }
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .testTag("popup_choose_in_jamaah"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = NoorIcons.Mosque,
                            contentDescription = "Prayed in $congregationWord",
                            tint = colors.accentEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Prayed in $congregationWord",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.inkPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                if (isWithinJamaahWindow) {
                                    Text(
                                        text = "AUTO",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = IbmPlexMonoFontFamily,
                                            fontSize = 9.sp,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = colors.accentEmerald,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Text(
                                text = if (isWithinJamaahWindow) {
                                    "Within ±${autoJamaahWindowMinutes}m of $congregationWord ($jamaahFormatted)"
                                } else {
                                    "Congregation · $congregationWord $jamaahFormatted"
                                },
                                style = MaterialTheme.typography.bodySmall.withTabularDigits(),
                                color = colors.inkSecondary
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.accentEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AppleHairlineDivider(modifier = Modifier.padding(horizontal = 20.dp))

                // Option 2: Prayed Individually
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChooseMode(false) }
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .testTag("popup_choose_individually"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Prayed Individually",
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Prayed Individually",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (isQaza) {
                                    "Log as Qaza make-up prayer"
                                } else {
                                    "Munfarid · Prayed on time"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.inkTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

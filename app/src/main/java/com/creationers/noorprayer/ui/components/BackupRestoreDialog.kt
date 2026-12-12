package com.creationers.noorprayer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.creationers.noorprayer.domain.BackupRestorePreview
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision

/**
 * Swiss-minimal confirmation dialog showing a validated summary of an offline JSON backup
 * before atomically restoring Room tables, DataStore preferences, and exact prayer alarms.
 */
@Composable
fun BackupRestorePreviewDialog(
    preview: BackupRestorePreview,
    isBusy: Boolean,
    onConfirmRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NoorTheme.colors
    Dialog(onDismissRequest = { if (!isBusy) onDismiss() }) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("backup_restore_preview_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceCard,
            border = BorderStroke(0.5.dp, colors.hairlineStrong),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = NoorIcons.RestartAlt,
                        contentDescription = null,
                        tint = colors.accentGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Restore Noor Backup",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Saved ${preview.exportedDateFormatted}",
                            style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                            color = colors.accentGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                AppleHairlineDivider()

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BackupPreviewStatRow(
                        label = "Prayer History",
                        value = "${preview.prayerRecordCount} logs (${preview.prayedRecordCount} prayed)"
                    )
                    BackupPreviewStatRow(
                        label = "Mosque Schedules",
                        value = "${preview.prayerSettingCount} saved schedules"
                    )
                    BackupPreviewStatRow(
                        label = "Athkaar & Qaza",
                        value = "${preview.athkaarLogCount} Athkaar · ${preview.manualQazaBacklog} Qaza"
                    )
                    BackupPreviewStatRow(
                        label = "Location & Method",
                        value = "${preview.cityDisplayName} · ${preview.calculationSummary}"
                    )
                }

                Text(
                    text = "Restoring replaces local records in one atomic transaction and immediately reschedules your daily prayer reminders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    lineHeight = 18.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(0.5.dp, colors.hairlineStrong),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("restore_backup_cancel_button")
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkPrimary
                        )
                    }

                    Button(
                        onClick = onConfirmRestore,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentGold,
                            contentColor = colors.onAccentGold
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("restore_backup_confirm_button")
                    ) {
                        if (isBusy) {
                            NoorPillarLoader(
                                activePrayerIndex = null,
                                isDarkTheme = !NoorTheme.isDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AutoSizeSingleLineText(
                                text = "Restoring…",
                                style = MaterialTheme.typography.labelLarge,
                                maxFontSize = 13.sp,
                                minFontSize = 10.5.sp,
                                color = colors.onAccentGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            AutoSizeSingleLineText(
                                text = "Restore Now",
                                style = MaterialTheme.typography.labelLarge,
                                maxFontSize = 13.5.sp,
                                minFontSize = 11.sp,
                                color = colors.onAccentGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupPreviewStatRow(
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
            style = MaterialTheme.typography.labelMedium.asMonoPrecision(),
            color = colors.inkPrimary,
            fontWeight = FontWeight.Medium
        )
    }
}

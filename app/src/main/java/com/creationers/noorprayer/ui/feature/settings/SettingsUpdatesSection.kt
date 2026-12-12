package com.creationers.noorprayer.ui.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.BuildConfig
import com.creationers.noorprayer.domain.AppUpdateChecker
import com.creationers.noorprayer.domain.AppUpdateDownloadState
import com.creationers.noorprayer.domain.AppUpdateDownloader
import com.creationers.noorprayer.domain.AppUpdateInfo
import com.creationers.noorprayer.domain.UpdateCheckUiState
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.NoorPillarLoader
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.SwissSectionLabel
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsUpdatesSection(
    uiState: PrayerDashboardUiState,
    onUpdateAutoUpdateCheckEnabled: (Boolean) -> Unit,
    onCheckForUpdatesNow: () -> Unit,
    onDownloadUpdate: (AppUpdateInfo) -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = NoorTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwissSectionLabel(
            title = "App Updates",
            trailingText = "v${BuildConfig.VERSION_NAME}"
        )
        SwissInsetGroup(modifier = Modifier.testTag("settings_app_updates_card")) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Automatic Weekly Checks",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Checks GitHub Releases on app open and notifies once every 7 days",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Switch(
                    checked = uiState.autoUpdateCheckEnabled,
                    onCheckedChange = onUpdateAutoUpdateCheckEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.accentGold,
                        uncheckedThumbColor = colors.inkTertiary,
                        uncheckedTrackColor = colors.segmentedTrack,
                        uncheckedBorderColor = colors.hairlineStrong
                    ),
                    modifier = Modifier.testTag("settings_auto_update_toggle")
                )
            }

            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        runCatching {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(AppUpdateChecker.RELEASES_PAGE_URL)
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }.onFailure {
                            onBannerMessage("Could not open GitHub Releases in browser")
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("settings_release_source_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Release Channel",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${AppUpdateChecker.OFFICIAL_REPO_SLUG} · Stable",
                        style = MaterialTheme.typography.bodySmall.asMonoPrecision(),
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "Follows latest stable GitHub Releases",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkTertiary
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Icon(
                    imageVector = NoorIcons.OpenInNew,
                    contentDescription = "Open GitHub Releases",
                    tint = colors.inkTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }

            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val lastCheckedLabel = remember(uiState.lastUpdateCheckEpochMs) {
                    if (uiState.lastUpdateCheckEpochMs <= 0L) {
                        "Not checked yet"
                    } else {
                        val fmt = SimpleDateFormat("MMM d · h:mm a", Locale.US)
                        "Last checked ${fmt.format(Date(uiState.lastUpdateCheckEpochMs))}"
                    }
                }

                val (statusText, statusColor) = when (val state = uiState.updateCheckState) {
                    UpdateCheckUiState.Idle -> lastCheckedLabel to colors.inkSecondary
                    UpdateCheckUiState.Checking -> "Checking Saleem7x3/Noor-app releases…" to colors.accentGold
                    is UpdateCheckUiState.UpToDate -> "Up to date (${state.latestTag}) · $lastCheckedLabel" to colors.accentEmerald
                    UpdateCheckUiState.NoReleasesPublished -> "No stable releases published yet · $lastCheckedLabel" to colors.inkSecondary
                    is UpdateCheckUiState.UpdateAvailable -> "Update ${state.info.latestVersionTag} available · ${state.info.releaseTitle}" to colors.accentGold
                    is UpdateCheckUiState.Error -> state.message to colors.accentCoral
                }

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    modifier = Modifier.testTag("settings_update_status_text")
                )

                when (val dlState = uiState.appUpdateDownloadState) {
                    is AppUpdateDownloadState.Downloading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_download_progress_block"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (dlState.progressPercent >= 0) {
                                        "Downloading ${dlState.progressPercent}%"
                                    } else {
                                        "Downloading APK…"
                                    },
                                    style = MaterialTheme.typography.labelMedium.asMonoPrecision(),
                                    color = colors.inkPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = AppUpdateDownloader.formatBytesProgress(
                                        dlState.downloadedBytes,
                                        dlState.totalBytes
                                    ),
                                    style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                    color = colors.inkSecondary
                                )
                            }
                            if (dlState.progressPercent >= 0) {
                                LinearProgressIndicator(
                                    progress = { dlState.progressPercent / 100f },
                                    color = colors.accentGold,
                                    trackColor = colors.segmentedTrack,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = colors.accentGold,
                                    trackColor = colors.segmentedTrack,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }

                    is AppUpdateDownloadState.Completed -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_download_completed_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.accentEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Saved ${dlState.fileName} to ${dlState.savedLocationLabel} · Tap Android notification to install",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.accentEmerald
                            )
                        }
                    }

                    is AppUpdateDownloadState.Failed -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = dlState.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.accentCoral
                            )
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse(dlState.fallbackUrl)
                                        ).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }.onFailure {
                                        onBannerMessage("Could not open browser for release link")
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.5.dp, colors.hairlineStrong),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .testTag("settings_open_release_fallback_button")
                            ) {
                                Icon(
                                    imageVector = NoorIcons.OpenInNew,
                                    contentDescription = null,
                                    tint = colors.inkPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Open Release Page",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.inkPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    AppUpdateDownloadState.Idle -> Unit
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isChecking = uiState.updateCheckState is UpdateCheckUiState.Checking
                    val isDownloading = uiState.appUpdateDownloadState is AppUpdateDownloadState.Downloading
                    OutlinedButton(
                        onClick = onCheckForUpdatesNow,
                        enabled = !isChecking && !isDownloading,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.5.dp, colors.hairlineStrong),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("settings_check_updates_button")
                    ) {
                        if (isChecking) {
                            NoorPillarLoader(
                                activePrayerIndex = null,
                                isDarkTheme = NoorTheme.isDark,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoSizeSingleLineText(
                                text = "Checking…",
                                style = MaterialTheme.typography.labelLarge,
                                maxFontSize = 12.5.sp,
                                minFontSize = 10.sp,
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            Icon(
                                imageVector = NoorIcons.SystemUpdate,
                                contentDescription = null,
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AutoSizeSingleLineText(
                                text = "Check Now",
                                style = MaterialTheme.typography.labelLarge,
                                maxFontSize = 12.5.sp,
                                minFontSize = 10.sp,
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    val availableInfo = (uiState.updateCheckState as? UpdateCheckUiState.UpdateAvailable)?.info
                    if (isDownloading) {
                        OutlinedButton(
                            onClick = onCancelUpdateDownload,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.5.dp, colors.accentCoral.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("settings_cancel_download_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = colors.accentCoral,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AutoSizeSingleLineText(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                maxFontSize = 12.5.sp,
                                minFontSize = 10.sp,
                                color = colors.accentCoral,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else if (availableInfo != null) {
                        Button(
                            onClick = { onDownloadUpdate(availableInfo) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.inkPrimary,
                                contentColor = colors.surfaceCard
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("settings_download_update_button")
                        ) {
                            Icon(
                                imageVector = NoorIcons.Download,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AutoSizeSingleLineText(
                                text = "Download",
                                style = MaterialTheme.typography.labelLarge,
                                maxFontSize = 12.5.sp,
                                minFontSize = 10.sp,
                                color = colors.surfaceCard,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

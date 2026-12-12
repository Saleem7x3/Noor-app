package com.creationers.noorprayer.ui.feature.settings

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.AppUpdateInfo
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.TerminologyMode
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.theme.AppThemeMode
import com.creationers.noorprayer.ui.theme.DisplayScaleMode
import com.creationers.noorprayer.ui.theme.HeroCardStyle
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState

/**
 * Editorial Swiss Minimal Settings screen structured as clean inset grouped lists
 * modularized by concern (Appearance, Reminders, Location & Calculation, Updates).
 */
@Composable
fun ArchitectureBlueprintScreenContent(
    uiState: PrayerDashboardUiState,
    onRequestGpsLocation: () -> Unit,
    onSimulateQadaRollover: () -> Unit = {},
    onMarkFeaturedAsPrayed: () -> Unit = {},
    onUpdateNotificationSettings: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onUpdateAutoJamaahWindow: (Int) -> Unit = {},
    onUpdateAutoSilenceDuringJamaah: (Boolean) -> Unit = {},
    onUpdateAfterPrayedNotificationMode: (AfterPrayedNotificationMode) -> Unit = {},
    onUpdateThemeMode: (AppThemeMode) -> Unit = {},
    onUpdateHeroCardStyle: (HeroCardStyle) -> Unit = {},
    onUpdateDisplayScaleMode: (DisplayScaleMode) -> Unit = {},
    onUpdateDynamicLauncherIconEnabled: (Boolean) -> Unit = {},
    onUpdateTerminologyMode: (TerminologyMode) -> Unit = {},
    onReplayFullScreenLaunch: (Int?, Boolean) -> Unit = { _, _ -> },
    onUpdateAutoUpdateCheckEnabled: (Boolean) -> Unit = {},
    onCheckForUpdatesNow: () -> Unit = {},
    onDownloadUpdate: (AppUpdateInfo) -> Unit = {},
    onCancelUpdateDownload: () -> Unit = {},
    onUpdateCalculationConfig: (PrayerCalculationConfig) -> Unit = {},
    onUpdateAnalyticsTrackingPreference: (Boolean, String?) -> Unit = { _, _ -> },
    onReopenOnboarding: () -> Unit = {},
    isDeviceLocationEnabled: () -> Boolean = { true },
    onMarkPendingGpsAfterSettings: () -> Unit = {},
    isBackupBusy: Boolean = false,
    onExportBackupUri: (Uri) -> Unit = {},
    onImportBackupUri: (Uri) -> Unit = {},
    onBannerMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("screen_4_architecture_blueprint"),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        SettingsAppearanceSection(
            uiState = uiState,
            onUpdateThemeMode = onUpdateThemeMode,
            onUpdateHeroCardStyle = onUpdateHeroCardStyle,
            onUpdateDisplayScaleMode = onUpdateDisplayScaleMode,
            onUpdateTerminologyMode = onUpdateTerminologyMode,
            onUpdateDynamicLauncherIconEnabled = onUpdateDynamicLauncherIconEnabled,
            onReplayFullScreenLaunch = onReplayFullScreenLaunch
        )

        SettingsRemindersSection(
            uiState = uiState,
            onUpdateAfterPrayedNotificationMode = onUpdateAfterPrayedNotificationMode,
            onUpdateAutoSilenceDuringJamaah = onUpdateAutoSilenceDuringJamaah,
            onUpdateAutoJamaahWindow = onUpdateAutoJamaahWindow,
            onBannerMessage = onBannerMessage
        )

        SettingsCalculationSection(
            uiState = uiState,
            onRequestGpsLocation = onRequestGpsLocation,
            onUpdateCalculationConfig = onUpdateCalculationConfig,
            onUpdateAnalyticsTrackingPreference = onUpdateAnalyticsTrackingPreference,
            onReopenOnboarding = onReopenOnboarding,
            isDeviceLocationEnabled = isDeviceLocationEnabled,
            onMarkPendingGpsAfterSettings = onMarkPendingGpsAfterSettings,
            onBannerMessage = onBannerMessage
        )

        SettingsBackupSection(
            isBackupBusy = isBackupBusy,
            onExportBackupUri = onExportBackupUri,
            onImportBackupUri = onImportBackupUri,
            onBannerMessage = onBannerMessage
        )

        SettingsUpdatesSection(
            uiState = uiState,
            onUpdateAutoUpdateCheckEnabled = onUpdateAutoUpdateCheckEnabled,
            onCheckForUpdatesNow = onCheckForUpdatesNow,
            onDownloadUpdate = onDownloadUpdate,
            onCancelUpdateDownload = onCancelUpdateDownload,
            onBannerMessage = onBannerMessage
        )
    }
}

/**
 * Clean flat Swiss segmented strip for discrete settings choices.
 */
@Composable
internal fun <T> SwissChoiceStrip(
    options: List<Triple<T, String, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    activeTextColor: Color = NoorTheme.colors.accentGold
) {
    val colors = NoorTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(colors.segmentedTrack)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { (value, label, tag) ->
            val isSelected = selected == value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.5.dp))
                    .background(if (isSelected) colors.segmentedThumb else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 7.dp, horizontal = 2.dp)
                    .testTag(tag),
                contentAlignment = Alignment.Center
            ) {
                AutoSizeSingleLineText(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.asMonoPrecision(),
                    maxFontSize = 11.sp,
                    minFontSize = 8.sp,
                    color = if (isSelected) activeTextColor else colors.inkSecondary,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

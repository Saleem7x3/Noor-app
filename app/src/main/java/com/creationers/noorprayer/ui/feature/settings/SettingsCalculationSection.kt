package com.creationers.noorprayer.ui.feature.settings

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AsrMadhabSelectorBlock
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.CalculationLivePreviewStrip
import com.creationers.noorprayer.ui.components.CalculationMethodSelectorList
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.NoorPillarLoader
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.SwissSectionLabel
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import java.util.Locale

@Composable
internal fun SettingsCalculationSection(
    uiState: PrayerDashboardUiState,
    onRequestGpsLocation: () -> Unit,
    onUpdateCalculationConfig: (PrayerCalculationConfig) -> Unit,
    onUpdateAnalyticsTrackingPreference: (Boolean, String?) -> Unit,
    onReopenOnboarding: () -> Unit,
    isDeviceLocationEnabled: () -> Boolean,
    onMarkPendingGpsAfterSettings: () -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = NoorTheme.colors
    var isMethodPickerExpanded by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted && !isDeviceLocationEnabled()) {
            onMarkPendingGpsAfterSettings()
            onBannerMessage("Turn on Location Services in Android Settings to resolve GPS")
            runCatching {
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
        } else {
            onRequestGpsLocation()
        }
    }

    // Location & Calculation Method
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwissSectionLabel(
            title = "Location & Calculation",
            trailingText = uiState.calculationConfig.shortSummaryBadge
        )

        CalculationLivePreviewStrip(
            city = uiState.selectedCity,
            config = uiState.calculationConfig
        )

        SwissInsetGroup(modifier = Modifier.testTag("settings_location_method_card")) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = uiState.selectedCity.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.3f", uiState.selectedCity.latitude)}°, ${String.format(Locale.US, "%.3f", uiState.selectedCity.longitude)}°",
                            style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                            color = colors.inkTertiary
                        )
                    }
                }

                Button(
                    onClick = {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    enabled = !uiState.isResolvingGps,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("resolve_fused_gps_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.inkPrimary,
                        contentColor = colors.surfaceCard
                    )
                ) {
                    if (uiState.isResolvingGps) {
                        NoorPillarLoader(
                            activePrayerIndex = null,
                            isDarkTheme = !NoorTheme.isDark,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoSizeSingleLineText(
                            text = "Resolving GPS...",
                            style = MaterialTheme.typography.labelLarge,
                            maxFontSize = 13.5.sp,
                            minFontSize = 11.sp,
                            color = colors.surfaceCard,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        Icon(NoorIcons.GpsFixed, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoSizeSingleLineText(
                            text = "Refresh Current GPS Location",
                            style = MaterialTheme.typography.labelLarge,
                            maxFontSize = 13.5.sp,
                            minFontSize = 11.sp,
                            color = colors.surfaceCard,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // Asr Madhab Selector
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Asr Juristic Method (Madhab)",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.Medium
                )
                AsrMadhabSelectorBlock(
                    selectedMadhab = uiState.calculationConfig.asrMadhab,
                    onSelectMadhab = { madhab ->
                        onUpdateCalculationConfig(uiState.calculationConfig.copy(asrMadhab = madhab))
                    }
                )
            }

            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // Calculation Convention & Manual Angles Picker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isMethodPickerExpanded = !isMethodPickerExpanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("settings_calculation_method_expand_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Calculation Convention",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${uiState.calculationConfig.method.displayName} (${uiState.calculationConfig.angleSpecLabel})",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentGold
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (isMethodPickerExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (isMethodPickerExpanded) "Collapse methods" else "Choose calculation method",
                    tint = colors.inkTertiary
                )
            }
        }

        AnimatedVisibility(visible = isMethodPickerExpanded) {
            CalculationMethodSelectorList(
                config = uiState.calculationConfig,
                onUpdateConfig = onUpdateCalculationConfig
            )
        }
    }

    // Analytics History & Setup Guide
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwissSectionLabel(
            title = "Analytics & Setup",
            trailingText = uiState.analyticsStartDateIso ?: "ALL DAYS"
        )
        SwissInsetGroup(modifier = Modifier.testTag("settings_analytics_setup_card")) {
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
                        text = "Ignore Prior Days in Analytics",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (uiState.ignorePriorAnalyticsDays) {
                            "Days before ${uiState.analyticsStartDateIso ?: "today"} appear muted and are excluded from stats (still tappable)"
                        } else {
                            "All 7 weeks are open for manual logging"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Switch(
                    checked = uiState.ignorePriorAnalyticsDays,
                    onCheckedChange = { checked ->
                        onUpdateAnalyticsTrackingPreference(checked, uiState.analyticsStartDateIso)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.accentGold,
                        uncheckedThumbColor = colors.inkTertiary,
                        uncheckedTrackColor = colors.segmentedTrack,
                        uncheckedBorderColor = colors.hairlineStrong
                    ),
                    modifier = Modifier.testTag("settings_ignore_prior_days_toggle")
                )
            }

            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

            Box(modifier = Modifier.padding(16.dp)) {
                OutlinedButton(
                    onClick = onReopenOnboarding,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.5.dp, colors.hairlineStrong),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("settings_rerun_onboarding_button")
                ) {
                    Icon(
                        imageVector = NoorIcons.RestartAlt,
                        contentDescription = null,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AutoSizeSingleLineText(
                        text = "Re-run First-Time Setup Guide",
                        style = MaterialTheme.typography.labelLarge,
                        maxFontSize = 13.5.sp,
                        minFontSize = 11.sp,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

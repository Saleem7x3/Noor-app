package com.creationers.noorprayer.ui.feature.home

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.R
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.appleSpringClickable
import com.creationers.noorprayer.ui.theme.AppThemeMode
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.arabicCalligraphyStyle
import com.creationers.noorprayer.viewmodel.LiveCountdownUiState
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

@Composable
fun PrayerHomeScreenContent(
    uiState: PrayerDashboardUiState,
    liveCountdownFlow: StateFlow<LiveCountdownUiState>? = null,
    onSelectCity: (CityLocation) -> Unit,
    onSearchLocationQueryChanged: (String) -> Unit,
    onAddCustomLocation: (String, String, Double, Double) -> Unit,
    onRequestGpsLocation: () -> Unit,
    onTogglePrayerCompleted: (PrayerItemUiModel) -> Unit,
    onTogglePrayerCompletedWithMode: (PrayerItemUiModel, Boolean?) -> Unit = { prayer, _ ->
        onTogglePrayerCompleted(prayer)
    },
    onSetPrayerJamaahStatus: (PrayerItemUiModel, Boolean) -> Unit = { _, _ -> },
    onEditJamaahClicked: (PrayerItemUiModel) -> Unit,
    onSaveJamaahOffset: (String, Int, Boolean, Int) -> Unit,
    onDismissJamaahDialog: () -> Unit,
    onEditAdhanClicked: (PrayerItemUiModel) -> Unit = onEditJamaahClicked,
    onSavePrayerTimeSettings: (String, Int, Boolean, Int, Int, Boolean, Int) -> Unit = { id, _, _, _, jOff, jFixed, jMin ->
        onSaveJamaahOffset(id, jOff, jFixed, jMin)
    },
    onToggleCountdownMode: () -> Unit = {},
    onCycleThemeMode: () -> Unit = {},
    onPrayerUnchecked: (PrayerItemUiModel, Boolean) -> Unit = { _, _ -> },
    onClearUndoForPrayer: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    isCompactShowcase: Boolean = false
) {
    val colors = NoorTheme.colors
    val haptics = LocalHapticFeedback.current

    var showLocationSearchModal by remember { mutableStateOf(false) }
    var isSolarBannerExpanded by remember { mutableStateOf(false) }
    var pendingCompletionPrayer by remember { mutableStateOf<PrayerItemUiModel?>(null) }

    val featuredPrayer = uiState.featuredPrayer
    val featuredAdhan = remember(featuredPrayer?.adhanMinutes) {
        featuredPrayer?.let { PrayerTimeCalculator.formatMinutesTo12Hour(it.adhanMinutes) } ?: "03:45 PM"
    }
    val featuredJamaah = remember(featuredPrayer?.jamaahMinutes) {
        featuredPrayer?.let { PrayerTimeCalculator.formatMinutesTo12Hour(it.jamaahMinutes) } ?: "04:00 PM"
    }
    val featuredEnd = remember(featuredPrayer?.displayEndMinutes) {
        featuredPrayer?.let { PrayerTimeCalculator.formatMinutesTo12Hour(it.displayEndMinutes) } ?: "05:18 PM"
    }

    val heroProgressFraction = remember(
        featuredPrayer?.id,
        featuredPrayer?.pstMinutes,
        featuredPrayer?.endMinutes,
        uiState.currentClockMinutesNow,
        uiState.isFeaturedPrayerActiveWindow
    ) {
        if (featuredPrayer != null && uiState.isFeaturedPrayerActiveWindow) {
            val totalSpan = (featuredPrayer.endMinutes - featuredPrayer.pstMinutes).coerceAtLeast(1)
            val elapsed = (uiState.currentClockMinutesNow - featuredPrayer.pstMinutes).coerceIn(0, totalSpan)
            (elapsed.toFloat() / totalSpan.toFloat()).coerceIn(0.03f, 1f)
        } else {
            0f
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onRequestGpsLocation()
    }

    val launchGpsPermission = remember(locationPermissionLauncher) {
        {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val themeQuickIcon = when (uiState.themeMode) {
        AppThemeMode.SYSTEM_AUTO -> NoorIcons.BrightnessAuto
        AppThemeMode.APPLE_WHITE_LIGHT -> NoorIcons.LightMode
        AppThemeMode.APPLE_OLED_DARK -> NoorIcons.DarkMode
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("screen_2_prayer_dashboard")
    ) {
        val density = LocalDensity.current
        val isTightDisplay = isCompactShowcase || maxWidth < 375.dp || density.fontScale > 1.05f

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (isTightDisplay) 16.dp else 22.dp)
        ) {
            // 1. Borderless Editorial Top Bar
            HomeEditorialTopBar(
                dayAndDateBadgeText = uiState.dayAndDateBadgeText,
                selectedCityName = uiState.selectedCity.name,
                themeModeDisplayName = uiState.themeMode.displayName,
                themeQuickIcon = themeQuickIcon,
                isTightDisplay = isTightDisplay,
                onRequestGps = launchGpsPermission,
                onOpenLocationSearch = { showLocationSearchModal = true },
                onCycleThemeMode = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCycleThemeMode()
                }
            )

            // Android 12-14+ Exact Alarm Permission Guard Strip
            if (!uiState.canScheduleExactAlarms) {
                ExactAlarmPermissionBanner()
            }

            // 2. Switchable Hero Presentation: Wave Card (Default) <-> Minimal Editorial Open
            HomeHeroSection(
                uiState = uiState,
                liveCountdownFlow = liveCountdownFlow,
                featuredPrayer = featuredPrayer,
                featuredAdhan = featuredAdhan,
                featuredJamaah = featuredJamaah,
                featuredEnd = featuredEnd,
                fallbackHeroProgressFraction = heroProgressFraction,
                isTightDisplay = isTightDisplay,
                onEditJamaahClicked = onEditJamaahClicked,
                onRequestMarkLateIsha = { pendingCompletionPrayer = it }
            )

            // 3. Single Grouped Inset Surface for the 5 Daily Prayers
            HomePrayerListSection(
                prayers = uiState.prayers,
                currentClockMinutesNow = uiState.currentClockMinutesNow,
                terms = uiState.terms,
                isTightDisplay = isTightDisplay,
                onTogglePrayer = { prayer ->
                    if (prayer.isPrayed) {
                        onPrayerUnchecked(prayer, prayer.isInJamaah)
                        onTogglePrayerCompletedWithMode(prayer, null)
                    } else if (!prayer.canMarkPrayed) {
                        onTogglePrayerCompletedWithMode(prayer, null)
                    } else {
                        pendingCompletionPrayer = prayer
                    }
                },
                onEditAdhanClicked = onEditAdhanClicked,
                onEditJamaahClicked = onEditJamaahClicked
            )

            // 4. Collapsible Prohibited Solar Times (Makruh)
            if (uiState.solarWarnings.isNotEmpty()) {
                HomeMakruhCard(
                    solarWarnings = uiState.solarWarnings,
                    isExpanded = isSolarBannerExpanded,
                    isTightDisplay = isTightDisplay,
                    onToggleExpanded = { isSolarBannerExpanded = !isSolarBannerExpanded }
                )
            }
        }
    }

    // Modals & Editors
    val targetCompletionPrayer = pendingCompletionPrayer
    if (targetCompletionPrayer != null) {
        val isWithinJamaahWindow = uiState.autoJamaahWindowMinutes > 0 &&
            abs(uiState.currentClockMinutesNow - targetCompletionPrayer.jamaahMinutes) <= uiState.autoJamaahWindowMinutes
        PrayerCompletionChoiceDialog(
            prayer = targetCompletionPrayer,
            isWithinJamaahWindow = isWithinJamaahWindow,
            autoJamaahWindowMinutes = uiState.autoJamaahWindowMinutes,
            onChooseMode = { inJamaah ->
                onClearUndoForPrayer(targetCompletionPrayer.id)
                onTogglePrayerCompletedWithMode(targetCompletionPrayer, inJamaah)
                pendingCompletionPrayer = null
            },
            onDismiss = { pendingCompletionPrayer = null },
            terms = uiState.terms
        )
    }

    if (showLocationSearchModal) {
        LocationSearchModalDialog(
            uiState = uiState,
            onDismiss = {
                onSearchLocationQueryChanged("")
                showLocationSearchModal = false
            },
            onQueryChanged = onSearchLocationQueryChanged,
            onSelectLocation = { city ->
                onSelectCity(city)
                showLocationSearchModal = false
            },
            onAddCustomLocation = { name, region, lat, lon ->
                onAddCustomLocation(name, region, lat, lon)
                showLocationSearchModal = false
            },
            onUseLiveGps = {
                showLocationSearchModal = false
                launchGpsPermission()
            }
        )
    }

    PrayerTimeConfigDialog(
        uiState = uiState,
        onSavePrayerTimeSettings = onSavePrayerTimeSettings,
        onDismissJamaahDialog = onDismissJamaahDialog
    )
}

@Composable
private fun HomeEditorialTopBar(
    dayAndDateBadgeText: String,
    selectedCityName: String,
    themeModeDisplayName: String,
    themeQuickIcon: androidx.compose.ui.graphics.vector.ImageVector,
    isTightDisplay: Boolean,
    onRequestGps: () -> Unit,
    onOpenLocationSearch: () -> Unit,
    onCycleThemeMode: () -> Unit
) {
    val colors = NoorTheme.colors
    val (engDay, arabDay) = remember(dayAndDateBadgeText) {
        val parts = dayAndDateBadgeText.split(" • ")
        parts.firstOrNull().orEmpty() to parts.getOrNull(1).orEmpty()
    }
    val compactCityLabel = remember(selectedCityName) {
        val segments = selectedCityName
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (segments.size > 1 && selectedCityName.length > 14) {
            segments.first()
        } else {
            selectedCityName
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .weight(0.46f)
                .testTag("day_date_badge")
        ) {
            AutoSizeSingleLineText(
                text = engDay,
                style = MaterialTheme.typography.bodyMedium,
                maxFontSize = if (isTightDisplay) 12.5.sp else 13.5.sp,
                minFontSize = 10.sp,
                color = colors.inkSecondary,
                fontWeight = FontWeight.Medium
            )
            if (arabDay.isNotEmpty()) {
                Text(
                    text = arabDay,
                    style = arabicCalligraphyStyle(
                        fontSize = if (isTightDisplay) 13.5.sp else 14.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.accentGold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.weight(0.54f)
        ) {
            IconButton(
                onClick = onRequestGps,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("gps_status_badge")
            ) {
                Icon(
                    imageVector = NoorIcons.GpsFixed,
                    contentDescription = "Use Live GPS",
                    tint = colors.inkTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(8.dp))
                    .appleSpringClickable(shape = RoundedCornerShape(8.dp), onClick = onOpenLocationSearch)
                    .padding(horizontal = 5.dp, vertical = 6.dp)
                    .testTag("city_dropdown_selector")
            ) {
                AutoSizeSingleLineText(
                    text = compactCityLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxFontSize = if (isTightDisplay) 12.5.sp else 13.5.sp,
                    minFontSize = 10.sp,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.select_city),
                    tint = colors.inkTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }

            IconButton(
                onClick = onCycleThemeMode,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("theme_quick_toggle_button")
            ) {
                Icon(
                    imageVector = themeQuickIcon,
                    contentDescription = "Switch appearance ($themeModeDisplayName)",
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ExactAlarmPermissionBanner() {
    val colors = NoorTheme.colors
    val context = LocalContext.current

    SwissInsetGroup(
        borderColor = colors.accentCoral.copy(alpha = 0.45f),
        cornerRadius = 12.dp,
        modifier = Modifier.testTag("exact_alarm_permission_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Exact alarm access disabled",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accentCoral,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Allow Alarms & Reminders for reliable alerts",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Enable",
                style = MaterialTheme.typography.labelLarge,
                color = colors.accentGold,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .appleSpringClickable(shape = RoundedCornerShape(8.dp)) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            runCatching {
                                val intent = Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}")
                                ).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }.onFailure {
                                runCatching {
                                    val fallback = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}")
                                    ).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(fallback)
                                }
                            }
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("enable_exact_alarms_button")
            )
        }
    }
}

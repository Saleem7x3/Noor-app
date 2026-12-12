package com.creationers.noorprayer.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SystemUpdate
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.AppUpdateChecker
import com.creationers.noorprayer.domain.AppUpdateDownloadState
import com.creationers.noorprayer.domain.AppUpdateDownloader
import com.creationers.noorprayer.domain.AppUpdateInfo
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.PrayerIconSlot
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.domain.TerminologyMode
import com.creationers.noorprayer.domain.UpdateCheckUiState
import com.creationers.noorprayer.notification.PrayerNotificationHelper
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AppleSegmentedControl
import com.creationers.noorprayer.ui.components.AsrMadhabSelectorBlock
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.CalculationLivePreviewStrip
import com.creationers.noorprayer.ui.components.CalculationMethodSelectorList
import com.creationers.noorprayer.ui.components.NoorFivePillarIconTile
import com.creationers.noorprayer.ui.components.NoorPillarLoader
import com.creationers.noorprayer.ui.components.NoorPillarPalettes
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.SwissSectionLabel
import com.creationers.noorprayer.ui.theme.AppThemeMode
import com.creationers.noorprayer.ui.theme.DisplayScaleMode
import com.creationers.noorprayer.ui.theme.HeroCardStyle
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Editorial Swiss Minimal Settings screen structured as clean inset grouped lists
 * with uppercase mono section labels, 0.5dp hairlines, zero icon-tile boxes,
 * and zero nested card clutter.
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
    onBannerMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = NoorTheme.colors
    val terms = uiState.terms
    var isMethodPickerExpanded by remember { mutableStateOf(false) }
    var iconPreviewReplayCount by remember { mutableStateOf(0) }
    var manualPreviewSlot by remember { mutableStateOf<PrayerIconSlot?>(null) }
    val activePreviewSlot = manualPreviewSlot ?: uiState.activeIconPrayerSlot
    var manualPreviewDark by remember { mutableStateOf<Boolean?>(null) }
    val previewDarkTheme = manualPreviewDark ?: NoorTheme.isDark

    DisposableEffect(Unit) {
        onDispose {
            PrayerNotificationHelper.stopSoundPreview()
        }
    }

    var isSoundPreviewPlaying by remember {
        mutableStateOf(PrayerNotificationHelper.isSoundPreviewPlaying())
    }
    var eventSoundMode by remember {
        mutableStateOf(PrayerNotificationHelper.getEventSoundMode(context))
    }
    var eventSoundLabel by remember {
        mutableStateOf(PrayerNotificationHelper.resolveEventSoundDisplayLabel(context))
    }

    fun refreshEventSoundState() {
        eventSoundMode = PrayerNotificationHelper.getEventSoundMode(context)
        eventSoundLabel = PrayerNotificationHelper.resolveEventSoundDisplayLabel(context)
    }

    val customAudioDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val title = runCatching {
                RingtoneManager.getRingtone(context, uri)?.getTitle(context)
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Custom Notification Audio"
            PrayerNotificationHelper.setEventSoundPreference(
                context = context,
                mode = PrayerNotificationHelper.EVENT_SOUND_CUSTOM,
                customUri = uri.toString(),
                customLabel = title
            )
            refreshEventSoundState()
        }
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri != null) {
                val title = runCatching {
                    RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context)
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Custom Notification Tone"
                PrayerNotificationHelper.setEventSoundPreference(
                    context = context,
                    mode = PrayerNotificationHelper.EVENT_SOUND_CUSTOM,
                    customUri = pickedUri.toString(),
                    customLabel = title
                )
                refreshEventSoundState()
            }
        }
    }

    fun launchCustomNotificationTonePicker() {
        val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(
                RingtoneManager.EXTRA_RINGTONE_TYPE,
                RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_RINGTONE
            )
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Prayer Notification Sound")
            putExtra(
                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                PrayerNotificationHelper.resolveEventSoundUri(context)
            )
        }
        runCatching {
            ringtonePickerLauncher.launch(pickerIntent)
        }.onFailure {
            customAudioDocLauncher.launch(arrayOf("audio/*"))
        }
    }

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

    val nextEventTitle = uiState.nextPrayerEvent?.titleText ?: run {
        val pName = uiState.featuredPrayer?.nameEnglish ?: "Fajr"
        val pTime = uiState.featuredPrayer?.let {
            PrayerTimeCalculator.formatMinutesTo12Hour(it.pstMinutes)
        } ?: "05:00 AM"
        "$pName Starts · $pTime"
    }

    val testNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            PrayerNotificationHelper.showTestNotification(
                context = context,
                nextEventTitle = nextEventTitle,
                canScheduleExactAlarms = uiState.canScheduleExactAlarms
            )
            onBannerMessage("Test notification sent ✓")
        } else {
            onBannerMessage("Allow notifications in Android Settings to receive prayer alerts")
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("screen_4_architecture_blueprint"),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Section 1: Appearance
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SwissSectionLabel(title = "Appearance")
            SwissInsetGroup(modifier = Modifier.testTag("settings_appearance_card")) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppleSegmentedControl(
                        options = listOf(
                            AppThemeMode.SYSTEM_AUTO to "Auto",
                            AppThemeMode.APPLE_WHITE_LIGHT to "Apple White",
                            AppThemeMode.APPLE_OLED_DARK to "OLED Dark"
                        ),
                        selected = uiState.themeMode,
                        onSelect = onUpdateThemeMode,
                        optionTagPrefix = "theme_mode_option",
                        modifier = Modifier.testTag("settings_theme_segmented_control")
                    )
                    Text(
                        text = "Follows system appearance or locks to warm light or true OLED black.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }

                AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Prayer Hero Style",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    AppleSegmentedControl(
                        options = listOf(
                            HeroCardStyle.WAVE_CARD to "Wave Card",
                            HeroCardStyle.MINIMAL_EDITORIAL to "Minimal"
                        ),
                        selected = uiState.heroCardStyle,
                        onSelect = onUpdateHeroCardStyle,
                        optionTagPrefix = "hero_style_option",
                        modifier = Modifier.testTag("settings_hero_style_segmented_control")
                    )
                    Text(
                        text = "Framed card with calm animated solar waves or borderless editorial typography.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }

                AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Display & Font Scale",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    AppleSegmentedControl(
                        options = listOf(
                            DisplayScaleMode.ADAPTIVE_CAPPED to "Adaptive",
                            DisplayScaleMode.FIXED_SCALE to "Fixed Scale"
                        ),
                        selected = uiState.displayScaleMode,
                        onSelect = onUpdateDisplayScaleMode,
                        optionTagPrefix = "display_scale_option",
                        modifier = Modifier.testTag("settings_display_scale_segmented_control")
                    )
                    Text(
                        text = "Adaptive caps extreme system scaling cleanly; Fixed Scale locks app typography to 100% ignoring system zoom.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }

                AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Regional Terminology",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    AppleSegmentedControl(
                        options = listOf(
                            TerminologyMode.AUTO to "Auto",
                            TerminologyMode.INTERNATIONAL to "International",
                            TerminologyMode.SOUTH_ASIAN to "South Asian"
                        ),
                        selected = uiState.terminologyMode,
                        onSelect = onUpdateTerminologyMode,
                        optionTagPrefix = "terminology_mode_option",
                        modifier = Modifier.testTag("settings_terminology_segmented_control")
                    )
                    Text(
                        text = "Active: ${terms.adhan} · ${terms.jamaah} · ${terms.dhuhr} · ${terms.jumuah} · ${terms.athkaar}. Auto adapts for Pakistan, India & Bangladesh timezones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }

                AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

                // Enhanced Five-Pillar Preview Studio
                val previewPalette = remember(previewDarkTheme) {
                    NoorPillarPalettes.forTheme(previewDarkTheme)
                }
                val isViewingLiveSlot = activePreviewSlot == uiState.activeIconPrayerSlot

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Dynamic Prayer Icon",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (uiState.dynamicLauncherIconEnabled) {
                                    val liveSlotLabel = if (uiState.activeIconPrayerSlot == PrayerIconSlot.DEFAULT) {
                                        "Neutral (Sunrise–${terms.dhuhr})"
                                    } else {
                                        "${terms.slotDisplayName(uiState.activeIconPrayerSlot)} live"
                                    }
                                    "$liveSlotLabel · Switches on alarms & app exit"
                                } else {
                                    "Static neutral Five-Pillar icon"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Switch(
                            checked = uiState.dynamicLauncherIconEnabled,
                            onCheckedChange = onUpdateDynamicLauncherIconEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentGold,
                                uncheckedThumbColor = colors.inkTertiary,
                                uncheckedTrackColor = colors.segmentedTrack,
                                uncheckedBorderColor = colors.hairlineStrong
                            ),
                            modifier = Modifier.testTag("settings_dynamic_icon_toggle")
                        )
                    }

                    // Enlarged Preview Stage + Local Light/Dark Preview Switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.canvasElevated)
                            .border(0.5.dp, colors.hairline, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NoorFivePillarIconTile(
                            activePrayerIndex = activePreviewSlot.pillarIndex,
                            isDarkTheme = previewDarkTheme,
                            dynamicEnabled = true,
                            replayTrigger = iconPreviewReplayCount,
                            tileSize = 72.dp,
                            modifier = Modifier.clickable { iconPreviewReplayCount += 1 }
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                val slotDotColor = activePreviewSlot.pillarIndex?.let { idx ->
                                    previewPalette.prayerDots[idx]
                                }
                                if (slotDotColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(slotDotColor)
                                    )
                                }
                                AutoSizeSingleLineText(
                                    text = terms.slotDisplayName(activePreviewSlot),
                                    style = MaterialTheme.typography.titleSmall,
                                    maxFontSize = 15.sp,
                                    minFontSize = 12.sp,
                                    color = colors.inkPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (isViewingLiveSlot) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(colors.accentEmerald.copy(alpha = 0.14f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "LIVE",
                                            style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.accentEmerald
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Preview Mode · ${if (previewDarkTheme) "OLED Dark" else "Apple White"}",
                                style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                color = colors.inkTertiary
                            )

                            // Local-only Light / Dark preview switcher (never mutates global app theme)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.segmentedTrack)
                                    .padding(2.5.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val lightSelected = !previewDarkTheme
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (lightSelected) colors.segmentedThumb else Color.Transparent)
                                        .clickable {
                                            manualPreviewDark = false
                                            iconPreviewReplayCount += 1
                                        }
                                        .padding(vertical = 5.dp, horizontal = 6.dp)
                                        .testTag("settings_preview_theme_light"),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LightMode,
                                        contentDescription = "Preview in Light mode",
                                        tint = if (lightSelected) colors.accentGold else colors.inkSecondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Light",
                                        style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                        fontSize = 10.5.sp,
                                        fontWeight = if (lightSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (lightSelected) colors.inkPrimary else colors.inkSecondary
                                    )
                                }

                                val darkSelected = previewDarkTheme
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (darkSelected) colors.segmentedThumb else Color.Transparent)
                                        .clickable {
                                            manualPreviewDark = true
                                            iconPreviewReplayCount += 1
                                        }
                                        .padding(vertical = 5.dp, horizontal = 6.dp)
                                        .testTag("settings_preview_theme_dark"),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DarkMode,
                                        contentDescription = "Preview in Dark mode",
                                        tint = if (darkSelected) colors.accentGold else colors.inkSecondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Dark",
                                        style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                        fontSize = 10.5.sp,
                                        fontWeight = if (darkSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (darkSelected) colors.inkPrimary else colors.inkSecondary
                                    )
                                }
                            }
                        }
                    }

                    // 6 Interactive Prayer & Neutral Slot Pills (2 crisp rows of 3)
                    val slotRows = remember {
                        listOf(
                            listOf(PrayerIconSlot.FAJR, PrayerIconSlot.DHUHR, PrayerIconSlot.ASR),
                            listOf(PrayerIconSlot.MAGHRIB, PrayerIconSlot.ISHA, PrayerIconSlot.DEFAULT)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        slotRows.forEach { rowSlots ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowSlots.forEach { slot ->
                                    val isSelected = activePreviewSlot == slot
                                    val isLive = uiState.activeIconPrayerSlot == slot
                                    val dotColor = slot.pillarIndex?.let { previewPalette.prayerDots[it] }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(
                                                if (isSelected) colors.segmentedThumb else colors.segmentedTrack.copy(alpha = 0.72f)
                                            )
                                            .border(
                                                width = if (isSelected) 0.9.dp else 0.5.dp,
                                                color = if (isSelected) {
                                                    dotColor?.copy(alpha = 0.7f) ?: colors.hairlineStrong
                                                } else {
                                                    colors.hairline
                                                },
                                                shape = RoundedCornerShape(9.dp)
                                            )
                                            .clickable {
                                                manualPreviewSlot = slot
                                                iconPreviewReplayCount += 1
                                            }
                                            .padding(horizontal = 8.dp)
                                            .testTag("settings_preview_slot_${slot.name.lowercase(Locale.US)}"),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (dotColor != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .border(1.dp, colors.inkTertiary, CircleShape)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(5.dp))
                                        AutoSizeSingleLineText(
                                            text = terms.slotDisplayName(slot),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxFontSize = 11.5.sp,
                                            minFontSize = 9.sp,
                                            color = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                                            fontWeight = if (isSelected || isLive) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Dual Replay Controls: Inline Tile Replay + Full-Screen Launch Overlay Replay
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { iconPreviewReplayCount += 1 },
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(0.5.dp, colors.hairlineStrong),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("settings_preview_pillar_animation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Replay Five-Pillar icon tile animation",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            AutoSizeSingleLineText(
                                text = "Replay Tile",
                                style = MaterialTheme.typography.labelMedium,
                                maxFontSize = 12.sp,
                                minFontSize = 9.5.sp,
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Button(
                            onClick = {
                                onReplayFullScreenLaunch(
                                    activePreviewSlot.pillarIndex,
                                    previewDarkTheme
                                )
                            },
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.inkPrimary,
                                contentColor = colors.surfaceCard
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(38.dp)
                                .testTag("settings_preview_fullscreen_launch_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = "Replay full-screen cold-start launch animation",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            AutoSizeSingleLineText(
                                text = "Full-Screen Launch",
                                style = MaterialTheme.typography.labelMedium,
                                maxFontSize = 12.sp,
                                minFontSize = 9.5.sp,
                                color = colors.surfaceCard,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Section 2: Simplified Live Next-Event Notifications
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SwissSectionLabel(title = "Notifications")
            SwissInsetGroup(modifier = Modifier.testTag("settings_notifications_card")) {
                // 2.1 Notification Delivery Check & Real Test Trigger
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
                            text = "Notification Delivery Check",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (uiState.canScheduleExactAlarms) {
                                "Shows next event (Starts, ${terms.adhan}, ${terms.jamaah}, Ends) with live bar"
                            } else {
                                "Exact alarm permission needed for on-time alerts"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.canScheduleExactAlarms) colors.inkSecondary else colors.accentCoral
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = {
                            val sent = PrayerNotificationHelper.showTestNotification(
                                context = context,
                                nextEventTitle = nextEventTitle,
                                canScheduleExactAlarms = uiState.canScheduleExactAlarms
                            )
                            if (!sent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                testNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else if (sent) {
                                onBannerMessage("Test notification sent ✓")
                            } else {
                                onBannerMessage("Notifications are disabled in system settings")
                            }
                        },
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(0.5.dp, colors.accentGold.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("settings_send_test_notification_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = colors.accentGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        AutoSizeSingleLineText(
                            text = "Send Test",
                            style = MaterialTheme.typography.labelLarge,
                            maxFontSize = 11.5.sp,
                            minFontSize = 9.5.sp,
                            color = colors.accentGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

                // 2.2 After Marking Prayed Behavior
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("settings_after_prayed_section"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "After Marking Prayed",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = when (uiState.afterPrayedNotificationMode) {
                                AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST ->
                                    "Advances immediately to the next prayer's start time with loading bar"
                                AfterPrayedNotificationMode.HIDE_UNTIL_NEXT_PST ->
                                    "Dismisses notification until the next prayer starts"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                    SwissChoiceStrip(
                        options = listOf(
                            Triple(
                                AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST,
                                "Next Prayer",
                                "after_prayed_chip_advance"
                            ),
                            Triple(
                                AfterPrayedNotificationMode.HIDE_UNTIL_NEXT_PST,
                                "Hide Until Next",
                                "after_prayed_chip_hide"
                            )
                        ),
                        selected = uiState.afterPrayedNotificationMode,
                        onSelect = onUpdateAfterPrayedNotificationMode
                    )
                }

                AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

                // 2.3 Unified Event Transition Sound (Notification Sound default — never Alarm)
                EventSoundSelectorRow(
                    title = "Event Transition Sound",
                    displayLabel = eventSoundLabel,
                    selectedMode = eventSoundMode,
                    isPreviewPlaying = isSoundPreviewPlaying,
                    previewButtonTestTag = "sound_preview_button_event",
                    chipTagPrefix = "event_sound_chip",
                    onSelectMode = { modeKey ->
                        if (modeKey == PrayerNotificationHelper.EVENT_SOUND_CUSTOM) {
                            launchCustomNotificationTonePicker()
                        } else {
                            PrayerNotificationHelper.setEventSoundPreference(
                                context = context,
                                mode = modeKey
                            )
                            refreshEventSoundState()
                        }
                    },
                    onTogglePreview = {
                        PrayerNotificationHelper.toggleSoundPreview(
                            context = context,
                            onStateChanged = { playing -> isSoundPreviewPlaying = playing }
                        )
                    }
                )

                AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

                // 2.4 Masjid Auto-Silence (15m)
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
                            text = "Masjid Auto-Silence (15m)",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Silence sound and vibration for 15 minutes from ${terms.jamaah} start",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Switch(
                        checked = uiState.autoSilenceDuringJamaah,
                        onCheckedChange = onUpdateAutoSilenceDuringJamaah,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.accentEmerald,
                            uncheckedThumbColor = colors.inkTertiary,
                            uncheckedTrackColor = colors.segmentedTrack,
                            uncheckedBorderColor = colors.hairlineStrong
                        ),
                        modifier = Modifier.testTag("masjid_auto_silence_toggle")
                    )
                }
            }
        }

        // Section 3: Jama'ah / Jamaat Tracking
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SwissSectionLabel(title = "${terms.jamaah} Tracking")
            SwissInsetGroup(modifier = Modifier.testTag("settings_jamaah_tracking_card")) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Auto-Detect ${terms.jamaah} Window",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Records ${terms.jamaah} automatically when marked near congregation time",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                    SwissChoiceStrip(
                        options = listOf(
                            Triple(0, "Manual", "auto_jamaah_chip_0m"),
                            Triple(15, "±15m", "auto_jamaah_chip_15m"),
                            Triple(20, "±20m", "auto_jamaah_chip_20m"),
                            Triple(30, "±30m", "auto_jamaah_chip_30m")
                        ),
                        selected = uiState.autoJamaahWindowMinutes,
                        activeTextColor = colors.accentEmerald,
                        onSelect = onUpdateAutoJamaahWindow
                    )
                }
            }
        }

        // Section 5: Location & Calculation Method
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
                            Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(15.dp))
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

                // 5B. Asr Madhab Selector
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

                // 5C. Calculation Convention & Manual Angles Picker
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
                        imageVector = if (isMethodPickerExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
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

        // Section 6: Analytics History & Setup Guide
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
                            imageVector = Icons.Rounded.RestartAlt,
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

        // Section 7: App Updates (GitHub Releases — App Open + Weekly Background Notification)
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
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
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
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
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
                                    imageVector = Icons.Rounded.SystemUpdate,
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
                                    imageVector = Icons.Rounded.Download,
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
}

/**
 * Clean flat Swiss segmented strip for discrete settings choices (replaces bordered pill chips).
 */
@Composable
private fun <T> SwissChoiceStrip(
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

@Composable
private fun EventSoundSelectorRow(
    title: String,
    displayLabel: String,
    selectedMode: String,
    isPreviewPlaying: Boolean,
    previewButtonTestTag: String,
    chipTagPrefix: String,
    onSelectMode: (String) -> Unit,
    onTogglePreview: () -> Unit
) {
    val colors = NoorTheme.colors
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                    color = colors.inkTertiary,
                    maxLines = 2
                )
            }

            if (selectedMode != PrayerNotificationHelper.EVENT_SOUND_SILENT) {
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onTogglePreview() }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag(previewButtonTestTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPreviewPlaying) "Stop sound preview" else "Preview sound",
                        tint = if (isPreviewPlaying) colors.accentCoral else colors.accentGold,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isPreviewPlaying) "Stop" else "Preview",
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 12.sp,
                        color = if (isPreviewPlaying) colors.accentCoral else colors.accentGold,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        val soundOptions = listOf(
            Triple(
                PrayerNotificationHelper.EVENT_SOUND_NOTIFICATION,
                "Notification",
                "${chipTagPrefix}_notification"
            ),
            Triple(
                PrayerNotificationHelper.EVENT_SOUND_SILENT,
                "Silent",
                "${chipTagPrefix}_silent"
            ),
            Triple(
                PrayerNotificationHelper.EVENT_SOUND_CUSTOM,
                "Custom",
                "${chipTagPrefix}_custom"
            )
        )

        SwissChoiceStrip(
            options = soundOptions,
            selected = selectedMode,
            onSelect = onSelectMode
        )
    }
}

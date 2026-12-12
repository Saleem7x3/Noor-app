package com.creationers.noorprayer.ui.feature.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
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
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.notification.PrayerNotificationHelper
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.SwissSectionLabel
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState

private val AFTER_PRAYED_OPTIONS = listOf(
    Triple(AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST, "Next Prayer", "after_prayed_chip_advance"),
    Triple(AfterPrayedNotificationMode.HIDE_UNTIL_NEXT_PST, "Hide Until Next", "after_prayed_chip_hide")
)

private val AUTO_JAMAAH_WINDOW_OPTIONS = listOf(
    Triple(0, "Manual", "auto_jamaah_chip_0m"),
    Triple(15, "±15m", "auto_jamaah_chip_15m"),
    Triple(20, "±20m", "auto_jamaah_chip_20m"),
    Triple(30, "±30m", "auto_jamaah_chip_30m")
)

@Composable
internal fun SettingsRemindersSection(
    uiState: PrayerDashboardUiState,
    onUpdateAfterPrayedNotificationMode: (AfterPrayedNotificationMode) -> Unit,
    onUpdateAutoSilenceDuringJamaah: (Boolean) -> Unit,
    onUpdateAutoJamaahWindow: (Int) -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = NoorTheme.colors
    val terms = uiState.terms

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

    val nextEventTitle = remember(uiState.nextPrayerEvent?.titleText, uiState.featuredPrayer) {
        uiState.nextPrayerEvent?.titleText ?: run {
            val pName = uiState.featuredPrayer?.nameEnglish ?: "Fajr"
            val pTime = uiState.featuredPrayer?.let {
                PrayerTimeCalculator.formatMinutesTo12Hour(it.pstMinutes)
            } ?: "05:00 AM"
            "$pName Starts · $pTime"
        }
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
                        imageVector = NoorIcons.NotificationsActive,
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
                    options = AFTER_PRAYED_OPTIONS,
                    selected = uiState.afterPrayedNotificationMode,
                    onSelect = onUpdateAfterPrayedNotificationMode
                )
            }

            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // 2.3 Unified Event Transition Sound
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
                    options = AUTO_JAMAAH_WINDOW_OPTIONS,
                    selected = uiState.autoJamaahWindowMinutes,
                    activeTextColor = colors.accentEmerald,
                    onSelect = onUpdateAutoJamaahWindow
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
    val soundOptions = remember(chipTagPrefix) {
        listOf(
            Triple(PrayerNotificationHelper.EVENT_SOUND_NOTIFICATION, "Notification", "${chipTagPrefix}_notification"),
            Triple(PrayerNotificationHelper.EVENT_SOUND_SILENT, "Silent", "${chipTagPrefix}_silent"),
            Triple(PrayerNotificationHelper.EVENT_SOUND_CUSTOM, "Custom", "${chipTagPrefix}_custom")
        )
    }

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
                        .clickable(onClick = onTogglePreview)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag(previewButtonTestTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isPreviewPlaying) NoorIcons.Stop else Icons.Rounded.PlayArrow,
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

        SwissChoiceStrip(
            options = soundOptions,
            selected = selectedMode,
            onSelect = onSelectMode
        )
    }
}

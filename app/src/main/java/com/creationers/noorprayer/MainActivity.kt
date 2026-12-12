package com.creationers.noorprayer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.creationers.noorprayer.data.AppDatabase
import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.data.PrayerRepository
import com.creationers.noorprayer.domain.AppUpdateDownloadState
import com.creationers.noorprayer.domain.AppUpdateDownloader
import com.creationers.noorprayer.domain.AppUpdateInfo
import com.creationers.noorprayer.domain.LocationResolutionManager
import com.creationers.noorprayer.domain.PrayerIconSlot
import com.creationers.noorprayer.notification.ExactPrayerAlarmScheduler
import com.creationers.noorprayer.notification.PrayerNotificationHelper
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.BackupRestorePreviewDialog
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.NoorLaunchOverlay
import com.creationers.noorprayer.ui.feature.onboarding.OnboardingScreenContent
import com.creationers.noorprayer.ui.screens.NoorPrayerAppRoot
import com.creationers.noorprayer.ui.theme.AppThemeMode
import com.creationers.noorprayer.ui.theme.MyApplicationTheme
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.viewmodel.PrayerHabitViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class SettingsPreviewReplayState(
    val pillarIndex: Int?,
    val isDarkTheme: Boolean,
    val triggerId: Int
)

class MainActivity : ComponentActivity() {
    private val openUpdateFromNotificationTrigger = mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(PrayerNotificationHelper.EXTRA_OPEN_APP_UPDATE, false)) {
            intent.removeExtra(PrayerNotificationHelper.EXTRA_OPEN_APP_UPDATE)
            openUpdateFromNotificationTrigger.intValue += 1
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        PrayerNotificationHelper.ensureChannel(this)

        val appCtx = applicationContext
        val database = AppDatabase.getInstance(appCtx)
        val repository = PrayerRepository(database.prayerDao(), database)
        val alarmDataStore = PrayerAlarmDataStore(appCtx)
        val alarmScheduler = ExactPrayerAlarmScheduler(appCtx)
        val locationManager = LocationResolutionManager(appCtx)

        setContent {
            val viewModel: PrayerHabitViewModel = viewModel(
                factory = PrayerHabitViewModel.provideFactory(
                    repository = repository,
                    alarmDataStore = alarmDataStore,
                    alarmScheduler = alarmScheduler,
                    locationManager = locationManager
                )
            )
            val uiState by viewModel.dashboardState.collectAsStateWithLifecycle()
            val pendingRestorePreview by viewModel.pendingRestorePreview.collectAsStateWithLifecycle()
            val isBackupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()
            val coroutineScope = rememberCoroutineScope()

            var previewReplayState by remember { mutableStateOf<SettingsPreviewReplayState?>(null) }
            var previewReplayCounter by remember { mutableIntStateOf(0) }

            val systemDark = isSystemInDarkTheme()
            val resolvedDarkTheme = when (uiState.themeMode) {
                AppThemeMode.SYSTEM_AUTO -> systemDark
                AppThemeMode.APPLE_WHITE_LIGHT -> false
                AppThemeMode.APPLE_OLED_DARK -> true
            }

            // Dynamically switch system status/navigation bar icon polarity for Apple White vs OLED Dark
            LaunchedEffect(resolvedDarkTheme) {
                if (resolvedDarkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    )
                }
            }

            MyApplicationTheme(
                darkTheme = resolvedDarkTheme,
                displayScaleMode = uiState.displayScaleMode
            ) {
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> {
                                viewModel.refreshPermissionsAndResyncAlarms()
                            }
                            Lifecycle.Event.ON_STOP -> {
                                // Commit any pending Five-Pillar launcher icon update cleanly upon leaving the app
                                viewModel.syncLauncherIconOnAppBackground(appCtx)
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        viewModel.syncAndArmNotificationsNow()
                    }
                }

                LaunchedEffect(
                    uiState.isPreferencesLoaded,
                    uiState.showOnboarding,
                    uiState.hasCompletedColdStartIntro
                ) {
                    if (uiState.isPreferencesLoaded && !uiState.showOnboarding && uiState.hasCompletedColdStartIntro) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasPerm) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.syncAndArmNotificationsNow()
                            }
                        } else {
                            viewModel.syncAndArmNotificationsNow()
                        }
                    }
                }

                // If user tapped the weekly "App Update" notification, immediately check & open dialog
                val notificationUpdateTrigger by openUpdateFromNotificationTrigger
                LaunchedEffect(uiState.hasCompletedColdStartIntro, notificationUpdateTrigger) {
                    if (uiState.hasCompletedColdStartIntro) {
                        val hasColdStartExtra = intent?.getBooleanExtra(
                            PrayerNotificationHelper.EXTRA_OPEN_APP_UPDATE,
                            false
                        ) == true
                        if (hasColdStartExtra) {
                            intent?.removeExtra(PrayerNotificationHelper.EXTRA_OPEN_APP_UPDATE)
                        }
                        if (hasColdStartExtra || notificationUpdateTrigger > 0) {
                            viewModel.checkForAppUpdates(force = true)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NoorTheme.colors.canvas)
                ) {
                    if (uiState.isPreferencesLoaded) {
                        if (uiState.showOnboarding) {
                            OnboardingScreenContent(
                                uiState = uiState,
                                onSelectCity = viewModel::selectCity,
                                onSearchLocationQueryChanged = viewModel::updateLocationSearchQuery,
                                onAddCustomLocation = viewModel::addAndSelectCustomLocation,
                                onRequestGpsLocation = viewModel::requestGpsOrSqliteFallback,
                                isDeviceLocationEnabled = viewModel::isDeviceLocationEnabled,
                                onMarkPendingGpsAfterSettings = viewModel::markPendingGpsAfterLocationSettings,
                                onUpdateCalculationConfig = viewModel::updateCalculationConfig,
                                onCompleteOnboarding = viewModel::completeOnboarding,
                                onBannerMessage = viewModel::showTransientBanner,
                                onImportBackupUri = viewModel::inspectBackupFromUri,
                                isBackupBusy = isBackupBusy
                            )
                        } else {
                            NoorPrayerAppRoot(
                                uiState = uiState,
                                liveCountdownFlow = viewModel.liveCountdownState,
                                onSetDisplayMode = viewModel::setDisplayMode,
                                onSelectTab = viewModel::selectTab,
                                onSelectCity = viewModel::selectCity,
                                onSearchLocationQueryChanged = viewModel::updateLocationSearchQuery,
                                onAddCustomLocation = viewModel::addAndSelectCustomLocation,
                                onRequestGpsLocation = viewModel::requestGpsOrSqliteFallback,
                                onMarkFeaturedAsPrayed = { viewModel.markFeaturedPrayerAsPrayed(null) },
                                onSnoozeFeaturedFiveMin = viewModel::snoozeFeaturedPrayerFiveMinutes,
                                onDismissNotification = viewModel::dismissActiveNotification,
                                onUpdateAfterPrayedNotificationMode = viewModel::updateAfterPrayedNotificationMode,
                                onSimulateQadaRollover = viewModel::simulateNextPrayerAutoQadaRollover,
                                onTogglePrayerCompleted = { prayer -> viewModel.togglePrayerCompletion(prayer, null) },
                                onEditJamaahClicked = { prayer -> viewModel.openJamaahEditor(prayer, "JAMAAH") },
                                onEditAdhanClicked = { prayer -> viewModel.openJamaahEditor(prayer, "ADHAN") },
                                onSaveJamaahOffset = viewModel::saveJamaahOffset,
                                onSavePrayerTimeSettings = viewModel::savePrayerTimeSettings,
                                onDismissJamaahDialog = viewModel::dismissJamaahEditor,
                                onStepAthkaar = viewModel::stepAthkaarCounter,
                                onToggleAthkaarComplete = viewModel::toggleAthkaarCompletion,
                                onBannerMessage = viewModel::showTransientBanner,
                                onToggleCountdownMode = viewModel::toggleNextPrayerCountdownMode,
                                onUpdateRepeatInterval = viewModel::updateNotificationRepeatInterval,
                                onMarkFeaturedAsPrayedWithMode = viewModel::markFeaturedPrayerAsPrayed,
                                onTogglePrayerCompletedWithMode = viewModel::togglePrayerCompletion,
                                onSetPrayerJamaahStatus = viewModel::setPrayerJamaahStatus,
                                onUpdateHijriOffset = viewModel::updateHijriDayOffset,
                                onUpdateAutoJamaahWindow = viewModel::updateAutoJamaahWindowMinutes,
                                onAdjustQazaBacklog = viewModel::adjustQazaBacklogCount,
                                onUpdateHistoricalPrayer = viewModel::updateHistoricalPrayerRecord,
                                onUpdateAutoSilenceDuringJamaah = viewModel::updateAutoSilenceDuringJamaah,
                                onUpdateThemeMode = viewModel::updateThemeMode,
                                onCycleThemeMode = viewModel::cycleThemeMode,
                                onUpdateHeroCardStyle = viewModel::updateHeroCardStyle,
                                onUpdateDisplayScaleMode = viewModel::updateDisplayScaleMode,
                                onUpdateDynamicLauncherIconEnabled = viewModel::updateDynamicLauncherIconEnabled,
                                onUpdateTerminologyMode = viewModel::updateTerminologyMode,
                                onReplayFullScreenLaunch = { pillarIdx, previewDark ->
                                    previewReplayCounter += 1
                                    previewReplayState = SettingsPreviewReplayState(
                                        pillarIndex = pillarIdx,
                                        isDarkTheme = previewDark,
                                        triggerId = previewReplayCounter
                                    )
                                },
                                onUpdateAutoUpdateCheckEnabled = viewModel::updateAutoUpdateCheckEnabled,
                                onCheckForUpdatesNow = { viewModel.checkForAppUpdates(force = true) },
                                onDownloadUpdate = viewModel::startAppUpdateDownload,
                                onCancelUpdateDownload = viewModel::cancelAppUpdateDownload,
                                onUpdateCalculationConfig = viewModel::updateCalculationConfig,
                                onUpdateAnalyticsTrackingPreference = viewModel::updateAnalyticsTrackingPreference,
                                onReopenOnboarding = viewModel::reopenOnboarding,
                                isDeviceLocationEnabled = viewModel::isDeviceLocationEnabled,
                                onMarkPendingGpsAfterSettings = viewModel::markPendingGpsAfterLocationSettings,
                                isBackupBusy = isBackupBusy,
                                onExportBackupUri = viewModel::exportBackupToUri,
                                onImportBackupUri = viewModel::inspectBackupFromUri
                            )
                        }
                    }

                    // Cold-start launch overlay (plays once per app cold start)
                    NoorLaunchOverlay(
                        visible = !uiState.hasCompletedColdStartIntro,
                        isDataReady = uiState.isPreferencesLoaded,
                        activePrayerIndex = if (uiState.dynamicLauncherIconEnabled) {
                            uiState.activeIconPrayerSlot.pillarIndex
                        } else {
                            null
                        },
                        isDarkTheme = resolvedDarkTheme,
                        onIntroComplete = viewModel::markColdStartIntroCompleted
                    )

                    // On-demand Full-Screen Launch Preview triggered from Settings -> Five-Pillar Studio
                    val activePreviewReplay = previewReplayState
                    val previewSlotName = remember(activePreviewReplay?.pillarIndex, uiState.terms) {
                        val matchingSlot = PrayerIconSlot.entries.firstOrNull {
                            it.pillarIndex == activePreviewReplay?.pillarIndex
                        } ?: PrayerIconSlot.DEFAULT
                        uiState.terms.slotDisplayName(matchingSlot)
                    }
                    NoorLaunchOverlay(
                        visible = activePreviewReplay != null,
                        isDataReady = true,
                        activePrayerIndex = activePreviewReplay?.pillarIndex,
                        isDarkTheme = activePreviewReplay?.isDarkTheme ?: resolvedDarkTheme,
                        replayKey = activePreviewReplay?.triggerId ?: 0,
                        subtitle = activePreviewReplay?.let {
                            "$previewSlotName · ${if (it.isDarkTheme) "OLED Dark" else "Apple White"}"
                        },
                        onIntroComplete = {
                            val expectedId = activePreviewReplay?.triggerId
                            if (expectedId != null) {
                                coroutineScope.launch {
                                    delay(360L)
                                    if (previewReplayState?.triggerId == expectedId) {
                                        previewReplayState = null
                                    }
                                }
                            }
                        },
                        onTapDismiss = { previewReplayState = null }
                    )

                    // Auto-Update Recommendation Dialog (after cold-start intro completes)
                    val updateInfo = uiState.pendingUpdateDialogInfo
                    if (updateInfo != null && uiState.hasCompletedColdStartIntro && !uiState.showOnboarding) {
                        AppUpdateRecommendationDialog(
                            info = updateInfo,
                            currentVersionName = BuildConfig.VERSION_NAME,
                            downloadState = uiState.appUpdateDownloadState,
                            onDownloadClicked = { viewModel.startAppUpdateDownload(updateInfo) },
                            onCancelDownloadClicked = viewModel::cancelAppUpdateDownload,
                            onOpenReleasePageClicked = { url ->
                                runCatching {
                                    val openIntent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse(url)
                                    ).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    startActivity(openIntent)
                                }.onFailure {
                                    viewModel.showTransientBanner("Could not open browser for release link")
                                }
                            },
                            onLaterClicked = viewModel::dismissUpdateDialogForSession,
                            onSkipVersionClicked = {
                                viewModel.skipUpdateVersion(updateInfo.latestVersionTag)
                            }
                        )
                    }

                    // Offline JSON Backup Restore Confirmation Dialog (Onboarding & Settings)
                    val restorePreview = pendingRestorePreview
                    if (restorePreview != null) {
                        BackupRestorePreviewDialog(
                            preview = restorePreview,
                            isBusy = isBackupBusy,
                            onConfirmRestore = viewModel::confirmPendingRestore,
                            onDismiss = viewModel::dismissRestorePreview
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppUpdateRecommendationDialog(
    info: AppUpdateInfo,
    currentVersionName: String,
    downloadState: AppUpdateDownloadState,
    onDownloadClicked: () -> Unit,
    onCancelDownloadClicked: () -> Unit,
    onOpenReleasePageClicked: (String) -> Unit,
    onLaterClicked: () -> Unit,
    onSkipVersionClicked: () -> Unit
) {
    val colors = NoorTheme.colors
    Dialog(onDismissRequest = onLaterClicked) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_update_recommendation_dialog"),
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
                        imageVector = NoorIcons.SystemUpdate,
                        contentDescription = null,
                        tint = colors.accentGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Update Available",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "v$currentVersionName → ${info.latestVersionTag}",
                            style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                            color = colors.accentGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                AppleHairlineDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = info.releaseTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = info.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        lineHeight = 19.sp
                    )
                }

                when (downloadState) {
                    AppUpdateDownloadState.Idle -> {
                        Button(
                            onClick = onDownloadClicked,
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.inkPrimary,
                                contentColor = colors.surfaceCard
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_dialog_download_button")
                        ) {
                            Icon(
                                imageVector = NoorIcons.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Download Update",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onLaterClicked,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.5.dp, colors.hairlineStrong),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("update_dialog_later_button")
                            ) {
                                Text(
                                    text = "Later",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.inkPrimary
                                )
                            }

                            TextButton(
                                onClick = onSkipVersionClicked,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("update_dialog_skip_button")
                            ) {
                                Text(
                                    text = "Skip Version",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.inkSecondary
                                )
                            }
                        }
                    }

                    is AppUpdateDownloadState.Downloading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_dialog_downloading_section"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (downloadState.progressPercent >= 0) {
                                        "Downloading ${downloadState.progressPercent}%"
                                    } else {
                                        "Downloading APK…"
                                    },
                                    style = MaterialTheme.typography.labelMedium.asMonoPrecision(),
                                    color = colors.inkPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = AppUpdateDownloader.formatBytesProgress(
                                        downloadState.downloadedBytes,
                                        downloadState.totalBytes
                                    ),
                                    style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                    color = colors.inkSecondary
                                )
                            }

                            if (downloadState.progressPercent >= 0) {
                                LinearProgressIndicator(
                                    progress = { downloadState.progressPercent / 100f },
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onCancelDownloadClicked,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(0.5.dp, colors.accentCoral.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .testTag("update_dialog_cancel_download_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = colors.accentCoral,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Cancel",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.accentCoral
                                    )
                                }

                                TextButton(
                                    onClick = onLaterClicked,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Text(
                                        text = "Hide",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.inkSecondary
                                    )
                                }
                            }
                        }
                    }

                    is AppUpdateDownloadState.Completed -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_dialog_completed_section"),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = colors.accentEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Saved to ${downloadState.savedLocationLabel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.accentEmerald,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${downloadState.fileName} · Tap the Android download notification to install.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onLaterClicked,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.inkPrimary,
                                        contentColor = colors.surfaceCard
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Text(
                                        text = "Done",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                OutlinedButton(
                                    onClick = { onOpenReleasePageClicked(info.releasePageUrl) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(0.5.dp, colors.hairlineStrong),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Icon(
                                        imageVector = NoorIcons.OpenInNew,
                                        contentDescription = null,
                                        tint = colors.inkPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "GitHub",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.inkPrimary
                                    )
                                }
                            }
                        }
                    }

                    is AppUpdateDownloadState.Failed -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_dialog_failed_section"),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = downloadState.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.accentCoral
                            )
                            Button(
                                onClick = { onOpenReleasePageClicked(downloadState.fallbackUrl) },
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.inkPrimary,
                                    contentColor = colors.surfaceCard
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("update_dialog_open_release_fallback_button")
                            ) {
                                Icon(
                                    imageVector = NoorIcons.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Open Release Page",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onDownloadClicked,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(0.5.dp, colors.hairlineStrong),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Text(
                                        text = "Retry",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.inkPrimary
                                    )
                                }
                                TextButton(
                                    onClick = onLaterClicked,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Text(
                                        text = "Close",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

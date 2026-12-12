package com.example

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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import com.example.data.AppDatabase
import com.example.data.PrayerAlarmDataStore
import com.example.data.PrayerRepository
import com.example.domain.AppUpdateInfo
import com.example.domain.LocationResolutionManager
import com.example.domain.PrayerIconSlot
import com.example.notification.ExactPrayerAlarmScheduler
import com.example.notification.PrayerNotificationHelper
import com.example.ui.components.AppleHairlineDivider
import com.example.ui.components.NoorLaunchOverlay
import com.example.ui.screens.NoorPrayerAppRoot
import com.example.ui.screens.OnboardingScreenContent
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NoorTheme
import com.example.ui.theme.asMonoPrecision
import com.example.viewmodel.PrayerHabitViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class SettingsPreviewReplayState(
    val pillarIndex: Int?,
    val isDarkTheme: Boolean,
    val triggerId: Int
)

class MainActivity : ComponentActivity() {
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
        val repository = PrayerRepository(database.prayerDao())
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
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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
                                onBannerMessage = viewModel::showTransientBanner
                            )
                        } else {
                            NoorPrayerAppRoot(
                                uiState = uiState,
                                onSetDisplayMode = viewModel::setDisplayMode,
                                onSelectTab = viewModel::selectTab,
                                onSelectCity = viewModel::selectCity,
                                onSearchLocationQueryChanged = viewModel::updateLocationSearchQuery,
                                onAddCustomLocation = viewModel::addAndSelectCustomLocation,
                                onRequestGpsLocation = viewModel::requestGpsOrSqliteFallback,
                                onMarkFeaturedAsPrayed = { viewModel.markFeaturedPrayerAsPrayed(null) },
                                onSnoozeFeaturedFiveMin = viewModel::snoozeFeaturedPrayerFiveMinutes,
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
                                onUpdateReleaseRepoSlug = viewModel::updateReleaseRepoSlug,
                                onCheckForUpdatesNow = { viewModel.checkForAppUpdates(force = true) },
                                onUpdateCalculationConfig = viewModel::updateCalculationConfig,
                                onUpdateAnalyticsTrackingPreference = viewModel::updateAnalyticsTrackingPreference,
                                onReopenOnboarding = viewModel::reopenOnboarding,
                                isDeviceLocationEnabled = viewModel::isDeviceLocationEnabled,
                                onMarkPendingGpsAfterSettings = viewModel::markPendingGpsAfterLocationSettings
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
                            onDownloadClicked = {
                                viewModel.dismissUpdateDialogForSession()
                                runCatching {
                                    val openIntent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse(updateInfo.preferredOpenUrl)
                                    ).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    startActivity(openIntent)
                                }.onFailure {
                                    viewModel.showTransientBanner("Could not open browser for update link")
                                }
                            },
                            onLaterClicked = viewModel::dismissUpdateDialogForSession,
                            onSkipVersionClicked = {
                                viewModel.skipUpdateVersion(updateInfo.latestVersionTag)
                            }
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
    onDownloadClicked: () -> Unit,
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
                        imageVector = Icons.Rounded.SystemUpdate,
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "v$currentVersionName → ${info.latestVersionTag}",
                                style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                color = colors.accentGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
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
                        .height(46.dp)
                        .testTag("update_dialog_download_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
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
                            .height(40.dp)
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
                            .height(40.dp)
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
        }
    }
}

package com.creationers.noorprayer.viewmodel

import android.content.Context
import com.creationers.noorprayer.BuildConfig
import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.domain.AppUpdateCheckResult
import com.creationers.noorprayer.domain.AppUpdateChecker
import com.creationers.noorprayer.domain.AppUpdateDownloadState
import com.creationers.noorprayer.domain.AppUpdateDownloader
import com.creationers.noorprayer.domain.AppUpdateInfo
import com.creationers.noorprayer.domain.UpdateCheckUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Encapsulates GitHub release checking and DownloadManager progress polling so
 * [PrayerHabitViewModel] stays focused on prayer scheduling and habit coordination.
 */
internal class AppUpdateCoordinator(
    private val scope: CoroutineScope,
    private val appContext: Context,
    private val alarmDataStore: PrayerAlarmDataStore,
    private val onBannerMessage: (String) -> Unit
) {
    private val _updateCheckState = MutableStateFlow<UpdateCheckUiState>(UpdateCheckUiState.Idle)
    val updateCheckState: StateFlow<UpdateCheckUiState> = _updateCheckState.asStateFlow()

    private val _pendingUpdateDialogInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val pendingUpdateDialogInfo: StateFlow<AppUpdateInfo?> = _pendingUpdateDialogInfo.asStateFlow()

    private val _appUpdateDownloadState = MutableStateFlow<AppUpdateDownloadState>(AppUpdateDownloadState.Idle)
    val appUpdateDownloadState: StateFlow<AppUpdateDownloadState> = _appUpdateDownloadState.asStateFlow()

    private var updateCheckJob: Job? = null
    private var updateDownloadPollJob: Job? = null

    @Volatile
    private var dismissedUpdateTagInSession: String? = null

    fun checkForAppUpdates(force: Boolean = false) {
        if (updateCheckJob?.isActive == true) return
        updateCheckJob = scope.launch {
            val runtime = alarmDataStore.runtimeStateFlow.first()
            if (!force) {
                if (!runtime.autoUpdateCheckEnabled) return@launch
                val elapsedSinceLast = System.currentTimeMillis() - runtime.lastUpdateCheckEpochMs
                if (runtime.lastUpdateCheckEpochMs > 0L &&
                    elapsedSinceLast < AppUpdateChecker.APP_OPEN_CHECK_COOLDOWN_MS
                ) {
                    return@launch
                }
            }

            _updateCheckState.value = UpdateCheckUiState.Checking
            val result = AppUpdateChecker.fetchLatestRelease(
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE
            )
            alarmDataStore.recordLastUpdateCheckEpochMs(System.currentTimeMillis())

            when (result) {
                is AppUpdateCheckResult.UpdateAvailable -> {
                    val info = result.info
                    _updateCheckState.value = UpdateCheckUiState.UpdateAvailable(info)
                    val shouldOpenDialog = force || (
                        info.latestVersionTag != runtime.skippedReleaseTag &&
                            info.latestVersionTag != dismissedUpdateTagInSession
                        )
                    if (shouldOpenDialog) {
                        _pendingUpdateDialogInfo.value = info
                    }
                }
                is AppUpdateCheckResult.UpToDate -> {
                    _updateCheckState.value = UpdateCheckUiState.UpToDate(result.latestTag)
                    if (force) onBannerMessage("You're on the latest Noor Prayer (${result.latestTag})")
                }
                AppUpdateCheckResult.NoReleasesPublished -> {
                    _updateCheckState.value = UpdateCheckUiState.NoReleasesPublished
                    if (force) {
                        onBannerMessage("No stable releases published yet on ${AppUpdateChecker.OFFICIAL_REPO_SLUG}")
                    }
                }
                is AppUpdateCheckResult.Error -> {
                    _updateCheckState.value = UpdateCheckUiState.Error(result.message)
                    if (force) onBannerMessage(result.message)
                }
            }
        }
    }

    fun startAppUpdateDownload(info: AppUpdateInfo) {
        if (_appUpdateDownloadState.value is AppUpdateDownloadState.Downloading) return

        val startResult = AppUpdateDownloader.startDownload(appContext, info)
        if (startResult.isFailure) {
            val reason = startResult.exceptionOrNull()?.message ?: "Unable to start direct APK download."
            _appUpdateDownloadState.value = AppUpdateDownloadState.Failed(
                reason = reason,
                fallbackUrl = info.releasePageUrl
            )
            onBannerMessage(reason)
            return
        }

        val (downloadId, fileName) = startResult.getOrThrow()
        _appUpdateDownloadState.value = AppUpdateDownloadState.Downloading(
            downloadId = downloadId,
            fileName = fileName,
            progressPercent = -1,
            downloadedBytes = 0L,
            totalBytes = 0L
        )
        onBannerMessage("Downloading $fileName…")

        updateDownloadPollJob?.cancel()
        updateDownloadPollJob = scope.launch {
            while (true) {
                delay(400L)
                val polled = AppUpdateDownloader.queryDownloadState(
                    context = appContext,
                    downloadId = downloadId,
                    fileName = fileName,
                    fallbackUrl = info.releasePageUrl
                )
                _appUpdateDownloadState.value = polled
                when (polled) {
                    is AppUpdateDownloadState.Completed -> {
                        onBannerMessage("Saved ${polled.fileName} to ${polled.savedLocationLabel} — tap notification to install")
                        break
                    }
                    is AppUpdateDownloadState.Failed -> {
                        onBannerMessage(polled.reason)
                        break
                    }
                    AppUpdateDownloadState.Idle -> break
                    is AppUpdateDownloadState.Downloading -> Unit
                }
            }
        }
    }

    fun cancelAppUpdateDownload() {
        val current = _appUpdateDownloadState.value
        updateDownloadPollJob?.cancel()
        updateDownloadPollJob = null
        if (current is AppUpdateDownloadState.Downloading) {
            AppUpdateDownloader.cancelDownload(appContext, current.downloadId)
        }
        _appUpdateDownloadState.value = AppUpdateDownloadState.Idle
        onBannerMessage("Update download cancelled")
    }

    fun dismissUpdateDialogForSession() {
        dismissedUpdateTagInSession = _pendingUpdateDialogInfo.value?.latestVersionTag
        _pendingUpdateDialogInfo.value = null
    }

    fun skipUpdateVersion(tag: String) {
        scope.launch {
            alarmDataStore.setSkippedReleaseTag(tag)
            dismissedUpdateTagInSession = tag
            _pendingUpdateDialogInfo.value = null
            onBannerMessage("Skipped update $tag")
        }
    }
}

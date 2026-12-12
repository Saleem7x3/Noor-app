package com.creationers.noorprayer.viewmodel

import android.content.Context
import android.net.Uri
import com.creationers.noorprayer.BuildConfig
import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.data.PrayerRepository
import com.creationers.noorprayer.domain.BackupDecodeResult
import com.creationers.noorprayer.domain.BackupRestorePreview
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.IslamicTerminologyResolver
import com.creationers.noorprayer.domain.NoorBackupSettings
import com.creationers.noorprayer.domain.NoorBackupSnapshot
import com.creationers.noorprayer.domain.PrayerBackupCodec
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.TerminologyMode
import com.creationers.noorprayer.notification.PrayerNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/**
 * Coordinates offline JSON backup export and atomic restore via Android Storage Access Framework
 * (zero storage permissions required across Android 7.0–15+).
 */
internal class BackupRestoreCoordinator(
    private val scope: CoroutineScope,
    private val appContext: Context,
    private val repository: PrayerRepository,
    private val alarmDataStore: PrayerAlarmDataStore,
    private val getActiveCity: () -> CityLocation,
    private val onRestoreApplied: (restoredCity: CityLocation, restoredIsGps: Boolean, restoredConfig: PrayerCalculationConfig) -> Unit,
    private val onBannerMessage: (String) -> Unit
) {
    private val _pendingRestorePreview = MutableStateFlow<BackupRestorePreview?>(null)
    val pendingRestorePreview: StateFlow<BackupRestorePreview?> = _pendingRestorePreview.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun exportBackupToUri(uri: Uri) {
        if (_isBusy.value) return
        scope.launch {
            _isBusy.value = true
            try {
                val roomData = repository.snapshotRoomBackupData()
                val runtime = alarmDataStore.runtimeStateFlow.first()
                val cityToSave = roomData.savedCity ?: getActiveCity()
                val snapshot = NoorBackupSnapshot(
                    schemaVersion = PrayerBackupCodec.SCHEMA_VERSION,
                    appVersion = BuildConfig.VERSION_NAME,
                    exportedAtEpochMs = System.currentTimeMillis(),
                    prayerRecords = roomData.prayerRecords,
                    prayerSettings = roomData.prayerSettings,
                    athkaarLogs = roomData.athkaarLogs,
                    userPreferences = roomData.userPreferences,
                    location = cityToSave,
                    isGpsLocation = roomData.isGpsLocation,
                    settings = NoorBackupSettings.fromRuntimeState(runtime)
                )
                val encodedJson = PrayerBackupCodec.encode(snapshot)
                val writeSuccess = withContext(Dispatchers.IO) {
                    val stream = runCatching { appContext.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: appContext.contentResolver.openOutputStream(uri)
                    if (stream == null) {
                        false
                    } else {
                        stream.use { out ->
                            out.write(encodedJson.toByteArray(StandardCharsets.UTF_8))
                            out.flush()
                        }
                        true
                    }
                }
                if (writeSuccess) {
                    onBannerMessage(
                        "Backup saved · ${snapshot.prayerRecords.size} prayer records & ${snapshot.prayerSettings.size} schedules"
                    )
                } else {
                    onBannerMessage("Could not write backup file to selected destination.")
                }
            } catch (e: Exception) {
                onBannerMessage("Backup failed: ${e.message ?: "Unable to write file"}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun inspectBackupFromUri(uri: Uri) {
        if (_isBusy.value) return
        scope.launch {
            _isBusy.value = true
            try {
                val rawJson = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        var totalBytes = 0
                        val maxBytes = 5 * 1024 * 1024 // 5 MB safety guard
                        while (true) {
                            val read = input.read(chunk)
                            if (read <= 0) break
                            totalBytes += read
                            if (totalBytes > maxBytes) {
                                throw IllegalStateException("File exceeds 5 MB backup limit.")
                            }
                            buffer.write(chunk, 0, read)
                        }
                        buffer.toString(StandardCharsets.UTF_8.name())
                    }
                }
                if (rawJson == null) {
                    onBannerMessage("Could not open selected backup file.")
                    return@launch
                }
                when (val result = PrayerBackupCodec.decode(rawJson)) {
                    is BackupDecodeResult.Success -> {
                        _pendingRestorePreview.value = result.preview
                    }
                    is BackupDecodeResult.Failure -> {
                        onBannerMessage(result.reason)
                    }
                }
            } catch (e: Exception) {
                onBannerMessage("Import failed: ${e.message ?: "Unable to read file"}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun dismissRestorePreview() {
        _pendingRestorePreview.value = null
    }

    fun confirmPendingRestore() {
        val preview = _pendingRestorePreview.value ?: return
        if (_isBusy.value) return
        scope.launch {
            _isBusy.value = true
            try {
                val snap = preview.snapshot
                val restoredCity = snap.location ?: getActiveCity()
                val restoredConfig = snap.settings.toCalculationConfig()

                repository.restoreRoomBackupAtomically(
                    prayerRecords = snap.prayerRecords,
                    prayerSettings = snap.prayerSettings,
                    athkaarLogs = snap.athkaarLogs,
                    userPreferences = snap.userPreferences,
                    location = snap.location,
                    isGpsLocation = snap.isGpsLocation,
                    calculationMethodName = restoredConfig.method.name
                )
                alarmDataStore.restoreFromBackup(
                    settings = snap.settings,
                    city = snap.location,
                    isGps = snap.isGpsLocation
                )

                // Sync notification runtime flags (Masjid Auto-Silence & South Asian terminology)
                PrayerNotificationHelper.setMasjidAutoSilenceEnabled(
                    appContext,
                    snap.settings.autoSilenceDuringJamaah
                )
                val resolvedTerms = IslamicTerminologyResolver.resolve(
                    TerminologyMode.fromStoredName(snap.settings.terminologyMode),
                    restoredCity
                )
                PrayerNotificationHelper.setSouthAsianTermsActive(appContext, resolvedTerms.isSouthAsian)

                _pendingRestorePreview.value = null
                onRestoreApplied(restoredCity, snap.isGpsLocation, restoredConfig)
                onBannerMessage(
                    "Backup restored · ${snap.prayerRecords.size} prayer logs & ${snap.prayerSettings.size} schedules"
                )
            } catch (e: Exception) {
                onBannerMessage("Restore failed: ${e.message ?: "Database transaction aborted"}")
            } finally {
                _isBusy.value = false
            }
        }
    }
}

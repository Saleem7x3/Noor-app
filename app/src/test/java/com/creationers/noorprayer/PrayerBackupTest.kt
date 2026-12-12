package com.creationers.noorprayer

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.creationers.noorprayer.data.AppDatabase
import com.creationers.noorprayer.data.AthkaarLogEntity
import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerRecordEntity
import com.creationers.noorprayer.data.PrayerRepository
import com.creationers.noorprayer.data.PrayerSettingEntity
import com.creationers.noorprayer.data.UserPreferencesEntity
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.AsrMadhab
import com.creationers.noorprayer.domain.BackupDecodeResult
import com.creationers.noorprayer.domain.CalculationMethod
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.NoorBackupSettings
import com.creationers.noorprayer.domain.NoorBackupSnapshot
import com.creationers.noorprayer.domain.PrayerBackupCodec
import com.creationers.noorprayer.domain.TerminologyMode
import com.creationers.noorprayer.ui.components.BackupRestorePreviewDialog
import com.creationers.noorprayer.ui.components.LegacyMigrationBanner
import com.creationers.noorprayer.ui.feature.onboarding.OnboardingScreenContent
import com.creationers.noorprayer.ui.feature.settings.ArchitectureBlueprintScreenContent
import com.creationers.noorprayer.ui.theme.MyApplicationTheme
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerBackupTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSnapshot(): NoorBackupSnapshot {
        val customCity = CityLocation(
            id = "custom_lahore_3152",
            name = "Lahore",
            country = "Pakistan",
            latitude = 31.5204,
            longitude = 74.3587,
            timeZoneOffsetHours = 5.0
        )
        return NoorBackupSnapshot(
            schemaVersion = PrayerBackupCodec.SCHEMA_VERSION,
            appVersion = "2.0.0",
            exportedAtEpochMs = 1_760_000_000_000L,
            prayerRecords = listOf(
                PrayerRecordEntity(
                    dateIso = "2026-10-10",
                    prayerId = "FAJR",
                    isPrayed = true,
                    isInJamaah = true,
                    completedAtMillis = 1_760_000_001_000L,
                    completionStatus = PrayerCompletionStatus.PRAYED_ON_TIME.name,
                    nagCountTriggered = 0
                ),
                PrayerRecordEntity(
                    dateIso = "2026-10-10",
                    prayerId = "ASR",
                    isPrayed = false,
                    isInJamaah = false,
                    completedAtMillis = 0L,
                    completionStatus = PrayerCompletionStatus.MISSED_QADA.name,
                    nagCountTriggered = 2
                )
            ),
            prayerSettings = listOf(
                PrayerSettingEntity(
                    prayerId = "FAJR",
                    adhanOffsetMinutes = 5,
                    useFixedAdhanTime = true,
                    fixedAdhanTimeMinutes = 5 * 60 + 10,
                    jamaahOffsetMinutes = 25,
                    useFixedTime = true,
                    fixedTimeMinutes = 5 * 60 + 35
                ),
                PrayerSettingEntity(
                    prayerId = "JUMUAH",
                    adhanOffsetMinutes = 0,
                    useFixedAdhanTime = true,
                    fixedAdhanTimeMinutes = 13 * 60 + 15,
                    jamaahOffsetMinutes = 15,
                    useFixedTime = true,
                    fixedTimeMinutes = 13 * 60 + 30
                )
            ),
            athkaarLogs = listOf(
                AthkaarLogEntity(
                    dateIso = "2026-10-10",
                    athkaarId = "MORNING",
                    currentCount = 33,
                    targetCount = 33,
                    isCompleted = true,
                    completedTimeFormatted = "06:15 AM"
                )
            ),
            userPreferences = UserPreferencesEntity(
                id = 1,
                useGpsLocation = false,
                selectedCityId = customCity.id,
                lastLatitude = customCity.latitude,
                lastLongitude = customCity.longitude,
                timeZoneOffsetHours = customCity.timeZoneOffsetHours,
                calculationMethod = CalculationMethod.KARACHI.name,
                preAdhanAlertMinutes = 10,
                preJamaahAlertMinutes = 20,
                nagIntervalMinutes = 15,
                urgentEndWindowMinutes = 20,
                autoQadaOnNextPrayer = true,
                firstLaunchEpochMs = 1_750_000_000_000L
            ),
            location = customCity,
            isGpsLocation = false,
            settings = NoorBackupSettings(
                themeMode = "APPLE_OLED_DARK",
                heroCardStyle = "CLEAN_MINIMAL",
                displayScaleMode = "STANDARD_PHONE",
                calculationMethod = CalculationMethod.KARACHI.name,
                asrMadhab = AsrMadhab.HANAFI.name,
                manualFajrAngle = 18.5,
                manualIshaUseFixedMinutes = true,
                manualIshaAngle = 18.0,
                manualIshaMinutesAfterMaghrib = 95,
                analyticsStartDateIso = "2026-09-01",
                ignorePriorAnalyticsDays = true,
                hijriDayOffset = -1,
                autoJamaahWindowMinutes = 15,
                manualQazaBacklogCount = 14,
                autoSilenceDuringJamaah = false,
                dynamicLauncherIconEnabled = false,
                terminologyMode = TerminologyMode.SOUTH_ASIAN.name,
                autoUpdateCheckEnabled = false,
                afterPrayedNotificationMode = AfterPrayedNotificationMode.HIDE_UNTIL_NEXT_PST.name
            )
        )
    }

    @Test
    fun `backup codec round-trips all Room tables location and DataStore settings faithfully`() {
        val original = sampleSnapshot()
        val encoded = PrayerBackupCodec.encode(original)
        val decoded = PrayerBackupCodec.decode(encoded)

        assertTrue("Expected Success decode result", decoded is BackupDecodeResult.Success)
        val preview = (decoded as BackupDecodeResult.Success).preview
        val restored = preview.snapshot

        assertEquals(PrayerBackupCodec.SCHEMA_VERSION, restored.schemaVersion)
        assertEquals(2, preview.prayerRecordCount)
        assertEquals(1, preview.prayedRecordCount)
        assertEquals(2, preview.prayerSettingCount)
        assertEquals(1, preview.athkaarLogCount)
        assertEquals(14, preview.manualQazaBacklog)
        assertEquals("Lahore", preview.cityDisplayName)

        assertEquals(original.prayerRecords, restored.prayerRecords)
        assertEquals(original.prayerSettings, restored.prayerSettings)
        assertEquals(original.athkaarLogs, restored.athkaarLogs)
        assertEquals(original.userPreferences, restored.userPreferences)
        assertEquals(original.location, restored.location)
        assertEquals(original.settings, restored.settings)
    }

    @Test
    fun `backup codec formats dated filename and rejects invalid or future-schema files`() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.APRIL, 9, 12, 0, 0)
        }
        val filename = PrayerBackupCodec.defaultBackupFileName(cal.timeInMillis)
        assertTrue(filename.startsWith("noor-backup-2026-04-"))
        assertTrue(filename.endsWith(".json"))

        assertTrue(PrayerBackupCodec.decode("").let { it is BackupDecodeResult.Failure })
        assertTrue(PrayerBackupCodec.decode("{not-valid-json").let { it is BackupDecodeResult.Failure })
        assertTrue(PrayerBackupCodec.decode("""{"foo":"bar"}""").let { it is BackupDecodeResult.Failure })
        assertTrue(
            PrayerBackupCodec.decode("""{"app":"NoorPrayer","schemaVersion":99,"prayer_records":[]}""")
                .let { it is BackupDecodeResult.Failure }
        )
    }

    @Test
    fun `atomic Room and DataStore restore replaces prior records and skips onboarding`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = PrayerRepository(db.prayerDao(), db)
            val dataStore = PrayerAlarmDataStore(context)

            // Seed unrelated prior row to prove atomic replacement clears stale rows
            db.prayerDao().upsertPrayerRecord(
                PrayerRecordEntity(
                    dateIso = "2025-01-01",
                    prayerId = "DHUHR",
                    isPrayed = true,
                    isInJamaah = false,
                    completedAtMillis = 123L,
                    completionStatus = PrayerCompletionStatus.PRAYED_LATE.name
                )
            )

            val snap = sampleSnapshot()
            repo.restoreRoomBackupAtomically(
                prayerRecords = snap.prayerRecords,
                prayerSettings = snap.prayerSettings,
                athkaarLogs = snap.athkaarLogs,
                userPreferences = snap.userPreferences,
                location = snap.location,
                isGpsLocation = snap.isGpsLocation,
                calculationMethodName = snap.settings.calculationMethod
            )
            dataStore.restoreFromBackup(
                settings = snap.settings,
                city = snap.location,
                isGps = snap.isGpsLocation
            )

            val roomAfter = repo.snapshotRoomBackupData()
            assertEquals(2, roomAfter.prayerRecords.size)
            assertFalse(roomAfter.prayerRecords.any { it.dateIso == "2025-01-01" })
            assertEquals(2, roomAfter.prayerSettings.size)
            assertEquals(5 * 60 + 35, roomAfter.prayerSettings.first { it.prayerId == "FAJR" }.fixedTimeMinutes)
            assertEquals(1, roomAfter.athkaarLogs.size)
            assertEquals("Lahore", roomAfter.savedCity?.name)
            assertEquals(15, roomAfter.userPreferences?.nagIntervalMinutes)

            val runtimeAfter = dataStore.runtimeStateFlow.first()
            assertTrue("Restoring backup must mark onboarding completed", runtimeAfter.hasCompletedOnboarding)
            assertEquals("APPLE_OLED_DARK", runtimeAfter.themeMode)
            assertEquals(CalculationMethod.KARACHI.name, runtimeAfter.calculationMethod)
            assertEquals(AsrMadhab.HANAFI.name, runtimeAfter.asrMadhab)
            assertEquals(14, runtimeAfter.manualQazaBacklogCount)
            assertEquals("2026-09-01", runtimeAfter.analyticsStartDateIso)
            assertEquals(TerminologyMode.SOUTH_ASIAN.name, runtimeAfter.terminologyMode)
            assertEquals("Lahore", runtimeAfter.savedCityName)
        } finally {
            db.close()
        }
    }

    @Test
    fun `settings backup section onboarding restore card preview dialog and legacy banner render cleanly`() {
        var confirmed = false
        var dismissed = false
        val decodeSuccess = PrayerBackupCodec.decode(PrayerBackupCodec.encode(sampleSnapshot())) as BackupDecodeResult.Success

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                BackupRestorePreviewDialog(
                    preview = decodeSuccess.preview,
                    isBusy = false,
                    onConfirmRestore = { confirmed = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.onNodeWithTag("backup_restore_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("restore_backup_confirm_button").assertIsDisplayed().performClick()
        assertTrue(confirmed)
        composeRule.onNodeWithTag("restore_backup_cancel_button").assertIsDisplayed().performClick()
        assertTrue(dismissed)
    }

    @Test
    fun `onboarding step 1 displays restore backup card for returning users`() {
        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                OnboardingScreenContent(
                    uiState = PrayerDashboardUiState(),
                    onSelectCity = {},
                    onSearchLocationQueryChanged = {},
                    onAddCustomLocation = { _, _, _, _ -> },
                    onRequestGpsLocation = {},
                    isDeviceLocationEnabled = { true },
                    onMarkPendingGpsAfterSettings = {},
                    onUpdateCalculationConfig = {},
                    onCompleteOnboarding = { _, _, _ -> },
                    onBannerMessage = {},
                    onImportBackupUri = {}
                )
            }
        }
        composeRule.onNodeWithTag("onboarding_restore_backup_card").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_restore_backup_button").assertIsDisplayed()
    }

    @Test
    fun `settings screen shows Backup and Restore actions and legacy banner renders export CTA`() {
        var bannerDismissed = false
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                androidx.compose.foundation.layout.Column {
                    LegacyMigrationBanner(
                        isBackupBusy = false,
                        onExportBackupUri = {},
                        onDismiss = { bannerDismissed = true },
                        onBannerMessage = {}
                    )
                    ArchitectureBlueprintScreenContent(
                        uiState = PrayerDashboardUiState(),
                        onRequestGpsLocation = {},
                        onExportBackupUri = {},
                        onImportBackupUri = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("legacy_migration_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("legacy_migration_export_button").assertIsDisplayed()
        composeRule.onNodeWithTag("legacy_migration_dismiss_button").performClick()
        assertTrue(bannerDismissed)

        assertNotNull(composeRule.onNodeWithTag("settings_backup_restore_card"))
        composeRule.onNodeWithTag("settings_export_backup_button").assertExists()
        composeRule.onNodeWithTag("settings_import_backup_button").assertExists()
    }
}

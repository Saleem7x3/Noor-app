package com.creationers.noorprayer.domain

import androidx.compose.runtime.Immutable
import com.creationers.noorprayer.data.AlarmLoopRuntimeState
import com.creationers.noorprayer.data.AthkaarLogEntity
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerRecordEntity
import com.creationers.noorprayer.data.PrayerSettingEntity
import com.creationers.noorprayer.data.UserPreferencesEntity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class NoorBackupSettings(
    val themeMode: String = "SYSTEM_AUTO",
    val heroCardStyle: String = "WAVE_CARD",
    val displayScaleMode: String = "ADAPTIVE_CAPPED",
    val calculationMethod: String = CalculationMethod.MWL.name,
    val asrMadhab: String = AsrMadhab.STANDARD.name,
    val manualFajrAngle: Double = 18.0,
    val manualIshaUseFixedMinutes: Boolean = false,
    val manualIshaAngle: Double = 17.0,
    val manualIshaMinutesAfterMaghrib: Int = 90,
    val analyticsStartDateIso: String? = null,
    val ignorePriorAnalyticsDays: Boolean = false,
    val hijriDayOffset: Int = 0,
    val autoJamaahWindowMinutes: Int = 20,
    val manualQazaBacklogCount: Int = 0,
    val autoSilenceDuringJamaah: Boolean = true,
    val dynamicLauncherIconEnabled: Boolean = true,
    val terminologyMode: String = TerminologyMode.AUTO.name,
    val autoUpdateCheckEnabled: Boolean = true,
    val afterPrayedNotificationMode: String = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST.name
) {
    fun toCalculationConfig(): PrayerCalculationConfig = PrayerCalculationConfig(
        method = CalculationMethod.fromKey(calculationMethod),
        asrMadhab = AsrMadhab.fromKey(asrMadhab),
        manualFajrAngle = manualFajrAngle.coerceIn(10.0, 24.0),
        manualIshaUseFixedMinutes = manualIshaUseFixedMinutes,
        manualIshaAngle = manualIshaAngle.coerceIn(10.0, 24.0),
        manualIshaMinutesAfterMaghrib = manualIshaMinutesAfterMaghrib.coerceIn(45, 150)
    )

    companion object {
        fun fromRuntimeState(runtime: AlarmLoopRuntimeState): NoorBackupSettings = NoorBackupSettings(
            themeMode = runtime.themeMode,
            heroCardStyle = runtime.heroCardStyle,
            displayScaleMode = runtime.displayScaleMode,
            calculationMethod = runtime.calculationMethod,
            asrMadhab = runtime.asrMadhab,
            manualFajrAngle = runtime.manualFajrAngle,
            manualIshaUseFixedMinutes = runtime.manualIshaUseFixedMinutes,
            manualIshaAngle = runtime.manualIshaAngle,
            manualIshaMinutesAfterMaghrib = runtime.manualIshaMinutesAfterMaghrib,
            analyticsStartDateIso = runtime.analyticsStartDateIso,
            ignorePriorAnalyticsDays = runtime.ignorePriorAnalyticsDays,
            hijriDayOffset = runtime.hijriDayOffset,
            autoJamaahWindowMinutes = runtime.autoJamaahWindowMinutes,
            manualQazaBacklogCount = runtime.manualQazaBacklogCount,
            autoSilenceDuringJamaah = runtime.autoSilenceDuringJamaah,
            dynamicLauncherIconEnabled = runtime.dynamicLauncherIconEnabled,
            terminologyMode = runtime.terminologyMode,
            autoUpdateCheckEnabled = runtime.autoUpdateCheckEnabled,
            afterPrayedNotificationMode = runtime.afterPrayedNotificationMode
        )
    }
}

@Immutable
data class NoorBackupSnapshot(
    val schemaVersion: Int = PrayerBackupCodec.SCHEMA_VERSION,
    val appVersion: String = "2.0.0",
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val prayerRecords: List<PrayerRecordEntity> = emptyList(),
    val prayerSettings: List<PrayerSettingEntity> = emptyList(),
    val athkaarLogs: List<AthkaarLogEntity> = emptyList(),
    val userPreferences: UserPreferencesEntity? = null,
    val location: CityLocation? = null,
    val isGpsLocation: Boolean = false,
    val settings: NoorBackupSettings = NoorBackupSettings()
)

@Immutable
data class BackupRestorePreview(
    val snapshot: NoorBackupSnapshot,
    val prayerRecordCount: Int,
    val prayedRecordCount: Int,
    val prayerSettingCount: Int,
    val athkaarLogCount: Int,
    val manualQazaBacklog: Int,
    val cityDisplayName: String,
    val calculationSummary: String,
    val exportedDateFormatted: String
)

sealed class BackupDecodeResult {
    data class Success(val preview: BackupRestorePreview) : BackupDecodeResult()
    data class Failure(val reason: String) : BackupDecodeResult()
}

/**
 * Pure Kotlin JSON encoder/decoder for offline Noor Prayer backups (`noor-backup-YYYY-MM-DD.json`).
 * Uses Android's built-in `org.json` API so it adds zero dependencies and is immune to R8 reflection issues.
 */
object PrayerBackupCodec {
    const val SCHEMA_VERSION = 1
    const val APP_IDENTIFIER = "NoorPrayer"

    fun defaultBackupFileName(nowEpochMs: Long = System.currentTimeMillis()): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowEpochMs))
        return "noor-backup-$dateStr.json"
    }

    fun encode(snapshot: NoorBackupSnapshot): String {
        val root = JSONObject().apply {
            put("app", APP_IDENTIFIER)
            put("schemaVersion", snapshot.schemaVersion)
            put("appVersion", snapshot.appVersion)
            put("exportedAtEpochMs", snapshot.exportedAtEpochMs)
        }

        val recordsArr = JSONArray()
        snapshot.prayerRecords.forEach { rec ->
            recordsArr.put(
                JSONObject().apply {
                    put("dateIso", rec.dateIso)
                    put("prayerId", rec.prayerId)
                    put("isPrayed", rec.isPrayed)
                    put("isInJamaah", rec.isInJamaah)
                    put("completedAtMillis", rec.completedAtMillis)
                    put("completionStatus", rec.completionStatus)
                    put("nagCountTriggered", rec.nagCountTriggered)
                    put("scheduledAdhanEpochMs", rec.scheduledAdhanEpochMs)
                    put("scheduledJamaahEpochMs", rec.scheduledJamaahEpochMs)
                }
            )
        }
        root.put("prayer_records", recordsArr)

        val settingsArr = JSONArray()
        snapshot.prayerSettings.forEach { st ->
            settingsArr.put(
                JSONObject().apply {
                    put("prayerId", st.prayerId)
                    put("adhanOffsetMinutes", st.adhanOffsetMinutes)
                    put("useFixedAdhanTime", st.useFixedAdhanTime)
                    put("fixedAdhanTimeMinutes", st.fixedAdhanTimeMinutes)
                    put("jamaahOffsetMinutes", st.jamaahOffsetMinutes)
                    put("useFixedTime", st.useFixedTime)
                    put("fixedTimeMinutes", st.fixedTimeMinutes)
                }
            )
        }
        root.put("prayer_settings", settingsArr)

        val athkaarArr = JSONArray()
        snapshot.athkaarLogs.forEach { log ->
            athkaarArr.put(
                JSONObject().apply {
                    put("dateIso", log.dateIso)
                    put("athkaarId", log.athkaarId)
                    put("currentCount", log.currentCount)
                    put("targetCount", log.targetCount)
                    put("isCompleted", log.isCompleted)
                    if (log.completedTimeFormatted != null) {
                        put("completedTimeFormatted", log.completedTimeFormatted)
                    }
                }
            )
        }
        root.put("athkaar_logs", athkaarArr)

        snapshot.userPreferences?.let { up ->
            root.put(
                "user_preferences",
                JSONObject().apply {
                    put("useGpsLocation", up.useGpsLocation)
                    put("selectedCityId", up.selectedCityId)
                    put("lastLatitude", up.lastLatitude)
                    put("lastLongitude", up.lastLongitude)
                    put("timeZoneOffsetHours", up.timeZoneOffsetHours)
                    put("calculationMethod", up.calculationMethod)
                    put("preAdhanAlertMinutes", up.preAdhanAlertMinutes)
                    put("preJamaahAlertMinutes", up.preJamaahAlertMinutes)
                    put("nagIntervalMinutes", up.nagIntervalMinutes)
                    put("urgentEndWindowMinutes", up.urgentEndWindowMinutes)
                    put("autoQadaOnNextPrayer", up.autoQadaOnNextPrayer)
                    put("firstLaunchEpochMs", up.firstLaunchEpochMs)
                }
            )
        }

        snapshot.location?.let { loc ->
            root.put(
                "location",
                JSONObject().apply {
                    put("id", loc.id)
                    put("name", loc.name)
                    put("country", loc.country)
                    put("latitude", loc.latitude)
                    put("longitude", loc.longitude)
                    put("timeZoneOffsetHours", loc.timeZoneOffsetHours)
                    put("isGps", snapshot.isGpsLocation)
                }
            )
        }

        val ds = snapshot.settings
        root.put(
            "settings",
            JSONObject().apply {
                put("themeMode", ds.themeMode)
                put("heroCardStyle", ds.heroCardStyle)
                put("displayScaleMode", ds.displayScaleMode)
                put("calculationMethod", ds.calculationMethod)
                put("asrMadhab", ds.asrMadhab)
                put("manualFajrAngle", ds.manualFajrAngle)
                put("manualIshaUseFixedMinutes", ds.manualIshaUseFixedMinutes)
                put("manualIshaAngle", ds.manualIshaAngle)
                put("manualIshaMinutesAfterMaghrib", ds.manualIshaMinutesAfterMaghrib)
                if (!ds.analyticsStartDateIso.isNullOrBlank()) {
                    put("analyticsStartDateIso", ds.analyticsStartDateIso)
                }
                put("ignorePriorAnalyticsDays", ds.ignorePriorAnalyticsDays)
                put("hijriDayOffset", ds.hijriDayOffset)
                put("autoJamaahWindowMinutes", ds.autoJamaahWindowMinutes)
                put("manualQazaBacklogCount", ds.manualQazaBacklogCount)
                put("autoSilenceDuringJamaah", ds.autoSilenceDuringJamaah)
                put("dynamicLauncherIconEnabled", ds.dynamicLauncherIconEnabled)
                put("terminologyMode", ds.terminologyMode)
                put("autoUpdateCheckEnabled", ds.autoUpdateCheckEnabled)
                put("afterPrayedNotificationMode", ds.afterPrayedNotificationMode)
            }
        )

        return root.toString(2)
    }

    fun decode(rawJson: String): BackupDecodeResult {
        if (rawJson.isBlank()) {
            return BackupDecodeResult.Failure("Selected file is empty.")
        }
        return try {
            val root = JSONObject(rawJson)
            val appName = root.optString("app", "")
            val hasCoreTables = root.has("prayer_records") || root.has("prayer_settings") || root.has("settings")
            if (appName != APP_IDENTIFIER && !hasCoreTables) {
                return BackupDecodeResult.Failure("This file is not a valid Noor Prayer backup.")
            }

            val schemaVersion = root.optInt("schemaVersion", -1)
            if (schemaVersion <= 0) {
                return BackupDecodeResult.Failure("Backup file is missing a valid schemaVersion.")
            }
            if (schemaVersion > SCHEMA_VERSION) {
                return BackupDecodeResult.Failure(
                    "Backup version v$schemaVersion is newer than this app supports (v$SCHEMA_VERSION). Please update Noor Prayer first."
                )
            }

            val appVersion = root.optString("appVersion", "1.0")
            val exportedAtEpochMs = root.optLong("exportedAtEpochMs", System.currentTimeMillis())

            val validPrayerIds = setOf("FAJR", "DHUHR", "ASR", "MAGHRIB", "ISHA")
            val validSettingIds = setOf("FAJR", "DHUHR", "JUMUAH", "ASR", "MAGHRIB", "ISHA")
            val validAthkaarIds = setOf("MORNING", "EVENING", "BEDTIME")
            val validStatuses = PrayerCompletionStatus.entries.map { it.name }.toSet()

            val records = mutableListOf<PrayerRecordEntity>()
            root.optJSONArray("prayer_records")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val dateIso = obj.optString("dateIso", "").trim()
                    val prayerId = obj.optString("prayerId", "").trim().uppercase(Locale.US)
                    if (dateIso.length != 10 || prayerId !in validPrayerIds) continue
                    val isPrayed = obj.optBoolean("isPrayed", false)
                    val rawStatus = obj.optString("completionStatus", "")
                    val safeStatus = if (rawStatus in validStatuses) {
                        rawStatus
                    } else if (isPrayed) {
                        PrayerCompletionStatus.PRAYED_ON_TIME.name
                    } else {
                        PrayerCompletionStatus.PENDING.name
                    }
                    records.add(
                        PrayerRecordEntity(
                            dateIso = dateIso,
                            prayerId = prayerId,
                            isPrayed = isPrayed,
                            isInJamaah = obj.optBoolean("isInJamaah", true),
                            completedAtMillis = obj.optLong("completedAtMillis", 0L).coerceAtLeast(0L),
                            completionStatus = safeStatus,
                            nagCountTriggered = obj.optInt("nagCountTriggered", 0).coerceAtLeast(0),
                            scheduledAdhanEpochMs = obj.optLong("scheduledAdhanEpochMs", 0L).coerceAtLeast(0L),
                            scheduledJamaahEpochMs = obj.optLong("scheduledJamaahEpochMs", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }

            val prayerSettings = mutableListOf<PrayerSettingEntity>()
            root.optJSONArray("prayer_settings")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val prayerId = obj.optString("prayerId", "").trim().uppercase(Locale.US)
                    if (prayerId !in validSettingIds) continue
                    prayerSettings.add(
                        PrayerSettingEntity(
                            prayerId = prayerId,
                            adhanOffsetMinutes = obj.optInt("adhanOffsetMinutes", 0).coerceIn(-60, 180),
                            useFixedAdhanTime = obj.optBoolean("useFixedAdhanTime", false),
                            fixedAdhanTimeMinutes = obj.optInt("fixedAdhanTimeMinutes", 780).coerceIn(0, 1439),
                            jamaahOffsetMinutes = obj.optInt("jamaahOffsetMinutes", 15).coerceIn(0, 180),
                            useFixedTime = obj.optBoolean("useFixedTime", false),
                            fixedTimeMinutes = obj.optInt("fixedTimeMinutes", 795).coerceIn(0, 1439)
                        )
                    )
                }
            }

            val athkaarLogs = mutableListOf<AthkaarLogEntity>()
            root.optJSONArray("athkaar_logs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val dateIso = obj.optString("dateIso", "").trim()
                    val athkaarId = obj.optString("athkaarId", "").trim().uppercase(Locale.US)
                    if (dateIso.length != 10 || athkaarId !in validAthkaarIds) continue
                    val targetCount = obj.optInt("targetCount", 33).coerceIn(1, 1000)
                    val currentCount = obj.optInt("currentCount", 0).coerceIn(0, targetCount)
                    val completedTime = if (obj.has("completedTimeFormatted") && !obj.isNull("completedTimeFormatted")) {
                        obj.optString("completedTimeFormatted", "").takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                    athkaarLogs.add(
                        AthkaarLogEntity(
                            dateIso = dateIso,
                            athkaarId = athkaarId,
                            currentCount = currentCount,
                            targetCount = targetCount,
                            isCompleted = obj.optBoolean("isCompleted", currentCount >= targetCount),
                            completedTimeFormatted = completedTime
                        )
                    )
                }
            }

            val userPrefs = root.optJSONObject("user_preferences")?.let { up ->
                UserPreferencesEntity(
                    id = 1,
                    useGpsLocation = up.optBoolean("useGpsLocation", false),
                    selectedCityId = up.optString("selectedCityId", "makkah").ifBlank { "makkah" },
                    lastLatitude = up.optDouble("lastLatitude", 21.4225).coerceIn(-65.0, 65.0),
                    lastLongitude = up.optDouble("lastLongitude", 39.8262).coerceIn(-180.0, 180.0),
                    timeZoneOffsetHours = up.optDouble("timeZoneOffsetHours", 3.0).coerceIn(-12.0, 14.0),
                    calculationMethod = CalculationMethod.fromKey(up.optString("calculationMethod", "MWL")).name,
                    preAdhanAlertMinutes = up.optInt("preAdhanAlertMinutes", 5).coerceIn(0, 60),
                    preJamaahAlertMinutes = up.optInt("preJamaahAlertMinutes", 15).coerceIn(5, 60),
                    nagIntervalMinutes = up.optInt("nagIntervalMinutes", 10).coerceIn(5, 60),
                    urgentEndWindowMinutes = up.optInt("urgentEndWindowMinutes", 15).coerceIn(5, 60),
                    autoQadaOnNextPrayer = up.optBoolean("autoQadaOnNextPrayer", true),
                    firstLaunchEpochMs = up.optLong("firstLaunchEpochMs", System.currentTimeMillis()).coerceAtLeast(0L)
                )
            }

            var isGpsLocation = userPrefs?.useGpsLocation ?: false
            val location = root.optJSONObject("location")?.let { loc ->
                val id = loc.optString("id", "").trim()
                val name = loc.optString("name", "").trim()
                val lat = loc.optDouble("latitude", Double.NaN)
                val lng = loc.optDouble("longitude", Double.NaN)
                val tz = loc.optDouble("timeZoneOffsetHours", Double.NaN)
                isGpsLocation = loc.optBoolean("isGps", isGpsLocation)
                if (id.isNotEmpty() && name.isNotEmpty() && !lat.isNaN() && !lng.isNaN() && !tz.isNaN()) {
                    CityLocation(
                        id = id,
                        name = name,
                        country = loc.optString("country", "").ifBlank { "Restored Location" },
                        latitude = lat.coerceIn(-65.0, 65.0),
                        longitude = lng.coerceIn(-180.0, 180.0),
                        timeZoneOffsetHours = tz.coerceIn(-12.0, 14.0)
                    )
                } else {
                    null
                }
            }

            val dsObj = root.optJSONObject("settings")
            val settings = if (dsObj != null) {
                val rawStartIso = if (dsObj.has("analyticsStartDateIso") && !dsObj.isNull("analyticsStartDateIso")) {
                    dsObj.optString("analyticsStartDateIso", "").trim().takeIf { it.length == 10 }
                } else {
                    null
                }
                NoorBackupSettings(
                    themeMode = dsObj.optString("themeMode", "SYSTEM_AUTO").ifBlank { "SYSTEM_AUTO" },
                    heroCardStyle = dsObj.optString("heroCardStyle", "WAVE_CARD").ifBlank { "WAVE_CARD" },
                    displayScaleMode = dsObj.optString("displayScaleMode", "ADAPTIVE_CAPPED").ifBlank { "ADAPTIVE_CAPPED" },
                    calculationMethod = CalculationMethod.fromKey(dsObj.optString("calculationMethod", CalculationMethod.MWL.name)).name,
                    asrMadhab = AsrMadhab.fromKey(dsObj.optString("asrMadhab", AsrMadhab.STANDARD.name)).name,
                    manualFajrAngle = dsObj.optDouble("manualFajrAngle", 18.0).coerceIn(10.0, 24.0),
                    manualIshaUseFixedMinutes = dsObj.optBoolean("manualIshaUseFixedMinutes", false),
                    manualIshaAngle = dsObj.optDouble("manualIshaAngle", 17.0).coerceIn(10.0, 24.0),
                    manualIshaMinutesAfterMaghrib = dsObj.optInt("manualIshaMinutesAfterMaghrib", 90).coerceIn(45, 150),
                    analyticsStartDateIso = rawStartIso,
                    ignorePriorAnalyticsDays = dsObj.optBoolean("ignorePriorAnalyticsDays", false),
                    hijriDayOffset = dsObj.optInt("hijriDayOffset", 0).coerceIn(-2, 2),
                    autoJamaahWindowMinutes = dsObj.optInt("autoJamaahWindowMinutes", 20).coerceIn(0, 60),
                    manualQazaBacklogCount = dsObj.optInt("manualQazaBacklogCount", 0).coerceIn(-500, 50_000),
                    autoSilenceDuringJamaah = dsObj.optBoolean("autoSilenceDuringJamaah", true),
                    dynamicLauncherIconEnabled = dsObj.optBoolean("dynamicLauncherIconEnabled", true),
                    terminologyMode = TerminologyMode.fromStoredName(dsObj.optString("terminologyMode", TerminologyMode.AUTO.name)).name,
                    autoUpdateCheckEnabled = dsObj.optBoolean("autoUpdateCheckEnabled", true),
                    afterPrayedNotificationMode = AfterPrayedNotificationMode.fromStoredName(
                        dsObj.optString("afterPrayedNotificationMode", AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST.name)
                    ).name
                )
            } else {
                NoorBackupSettings()
            }

            val snapshot = NoorBackupSnapshot(
                schemaVersion = schemaVersion,
                appVersion = appVersion,
                exportedAtEpochMs = exportedAtEpochMs,
                prayerRecords = records,
                prayerSettings = prayerSettings,
                athkaarLogs = athkaarLogs,
                userPreferences = userPrefs,
                location = location,
                isGpsLocation = isGpsLocation,
                settings = settings
            )

            val dateDisplay = if (exportedAtEpochMs > 0L) {
                SimpleDateFormat("MMM d, yyyy · hh:mm a", Locale.US).format(Date(exportedAtEpochMs))
            } else {
                "Unknown date"
            }
            val preview = BackupRestorePreview(
                snapshot = snapshot,
                prayerRecordCount = records.size,
                prayedRecordCount = records.count { it.isPrayed },
                prayerSettingCount = prayerSettings.size,
                athkaarLogCount = athkaarLogs.size,
                manualQazaBacklog = settings.manualQazaBacklogCount.coerceAtLeast(0),
                cityDisplayName = location?.name ?: "Current city",
                calculationSummary = settings.toCalculationConfig().shortSummaryBadge,
                exportedDateFormatted = dateDisplay
            )
            BackupDecodeResult.Success(preview)
        } catch (e: Exception) {
            BackupDecodeResult.Failure("Could not read backup file: ${e.message ?: "Invalid JSON format"}")
        }
    }
}

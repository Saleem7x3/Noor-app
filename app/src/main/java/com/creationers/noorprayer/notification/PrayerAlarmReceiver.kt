package com.creationers.noorprayer.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.creationers.noorprayer.BuildConfig
import com.creationers.noorprayer.data.AppDatabase
import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.data.PrayerCompletionStatus
import com.creationers.noorprayer.data.PrayerRecordEntity
import com.creationers.noorprayer.data.PrayerRepository
import com.creationers.noorprayer.domain.AppUpdateCheckResult
import com.creationers.noorprayer.domain.AppUpdateChecker
import com.creationers.noorprayer.domain.LauncherIconManager
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Simplified BroadcastReceiver handling:
 * - Single next-event transitions (PST, Adhan/Azan, Jama'ah/Jamaat, PET) and 5m snooze wake-ups.
 * - Notification action buttons: Mark as Prayed, Snooze 5m, and Dismiss.
 * - Device reboot/time changes, Five-Pillar launcher icon sync, and weekly GitHub update check.
 */
class PrayerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val db = AppDatabase.getInstance(context)
                val dao = db.prayerDao()
                val repository = PrayerRepository(dao)
                val alarmDataStore = PrayerAlarmDataStore(context)
                val scheduler = ExactPrayerAlarmScheduler(context)

                val todayIso = intent.getStringExtra(ExactPrayerAlarmScheduler.EXTRA_DATE_ISO)
                    ?.takeIf { it.isNotBlank() }
                    ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
                val prayerId = intent.getStringExtra(ExactPrayerAlarmScheduler.EXTRA_PRAYER_ID) ?: "ASR"
                val prayerName = intent.getStringExtra(ExactPrayerAlarmScheduler.EXTRA_PRAYER_NAME) ?: "Asr"
                val eventKey = intent.getStringExtra(ExactPrayerAlarmScheduler.EXTRA_EVENT_KEY) ?: ""

                when (action) {
                    Intent.ACTION_BOOT_COMPLETED,
                    "android.intent.action.LOCKED_BOOT_COMPLETED",
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" -> {
                        scheduler.syncAndArmAllDailyAlarms(
                            postActiveWindowNotificationIfNeeded = true,
                            chimeOnPost = false,
                            syncLauncherIconNow = true
                        )
                    }

                    ExactPrayerAlarmScheduler.ACTION_SYNC_LAUNCHER_ICON -> {
                        LauncherIconManager.syncIcon(context)
                        scheduler.scheduleNextLauncherIconBoundarySync()
                    }

                    ExactPrayerAlarmScheduler.ACTION_CHECK_APP_UPDATE -> {
                        val runtimeState = alarmDataStore.runtimeStateFlow.first()
                        if (runtimeState.autoUpdateCheckEnabled) {
                            val result = AppUpdateChecker.fetchLatestRelease(
                                currentVersionName = BuildConfig.VERSION_NAME,
                                currentVersionCode = BuildConfig.VERSION_CODE
                            )
                            alarmDataStore.recordLastUpdateCheckEpochMs(System.currentTimeMillis())
                            if (result is AppUpdateCheckResult.UpdateAvailable) {
                                val info = result.info
                                val alreadyNotified = info.latestVersionTag == runtimeState.lastNotifiedReleaseTag
                                val isSkipped = info.latestVersionTag == runtimeState.skippedReleaseTag
                                if (!alreadyNotified && !isSkipped) {
                                    val posted = PrayerNotificationHelper.showAppUpdateNotification(context, info)
                                    if (posted) {
                                        alarmDataStore.recordLastNotifiedReleaseTag(info.latestVersionTag)
                                    }
                                }
                            }
                            scheduler.scheduleWeeklyUpdateCheck(
                                forceNextDelayMs = AppUpdateChecker.WEEKLY_CHECK_INTERVAL_MS
                            )
                        }
                    }

                    ExactPrayerAlarmScheduler.ACTION_MARK_PRAYED -> {
                        val nowMarkMs = System.currentTimeMillis()
                        val existing = dao.getPrayerRecordSync(todayIso, prayerId)
                        val wasQaza = existing?.completionStatus == PrayerCompletionStatus.MISSED_QADA.name

                        val runtimeState = alarmDataStore.runtimeStateFlow.first()
                        val autoJamaahWindow = runtimeState.autoJamaahWindowMinutes
                        val city = alarmDataStore.getSavedCitySnapshot()?.first
                            ?: repository.getSavedSelectedCity()?.first
                            ?: PrayerTimeCalculator.detectBestDefaultCityForDeviceTimeZone()
                        val cityTz = PrayerTimeCalculator.getTimeZoneForCity(city)
                        val nowCal = Calendar.getInstance(cityTz)
                        val nowMinutesOfDay = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
                        val calc = PrayerTimeCalculator.calculateDailyPrayers(
                            city,
                            nowCal,
                            runtimeState.toCalculationConfig()
                        )
                        val isFriday = nowCal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
                        val settingsKey = if (prayerId == "DHUHR" && isFriday) "JUMUAH" else prayerId
                        val setting = dao.getAllPrayerSettingsSync().firstOrNull { it.prayerId == settingsKey }
                        val pstMin = when (prayerId) {
                            "FAJR" -> calc.fajrMinutes
                            "DHUHR" -> calc.dhuhrMinutes
                            "ASR" -> calc.asrMinutes
                            "MAGHRIB" -> calc.maghribMinutes
                            "ISHA" -> calc.ishaMinutes
                            else -> calc.asrMinutes
                        }
                        val defaultUseFixedAdhan = settingsKey != "MAGHRIB"
                        val defaultFixedAdhanMin = when (settingsKey) {
                            "FAJR" -> 5 * 60
                            "DHUHR", "JUMUAH" -> 13 * 60
                            "ASR" -> 16 * 60 + 30
                            "ISHA" -> 20 * 60 + 15
                            else -> pstMin
                        }
                        val adhanMin = if (setting?.useFixedAdhanTime ?: defaultUseFixedAdhan) {
                            (setting?.fixedAdhanTimeMinutes ?: defaultFixedAdhanMin).coerceIn(0, 1439).coerceAtLeast(pstMin)
                        } else {
                            (pstMin + (setting?.adhanOffsetMinutes ?: 0)).coerceAtLeast(pstMin)
                        }
                        val jamaahMin = if (setting?.useFixedTime == true) {
                            setting.fixedTimeMinutes.coerceAtLeast(adhanMin)
                        } else {
                            (adhanMin + (setting?.jamaahOffsetMinutes ?: 15)).coerceAtLeast(adhanMin)
                        }

                        val resolvedInJamaah = when {
                            wasQaza -> false
                            autoJamaahWindow <= 0 -> true
                            else -> kotlin.math.abs(nowMinutesOfDay - jamaahMin) <= autoJamaahWindow
                        }

                        dao.upsertPrayerRecord(
                            PrayerRecordEntity(
                                dateIso = todayIso,
                                prayerId = prayerId,
                                isPrayed = true,
                                isInJamaah = resolvedInJamaah,
                                completedAtMillis = nowMarkMs,
                                completionStatus = if (wasQaza) {
                                    PrayerCompletionStatus.PRAYED_LATE.name
                                } else {
                                    PrayerCompletionStatus.PRAYED_ON_TIME.name
                                },
                                nagCountTriggered = existing?.nagCountTriggered ?: 0
                            )
                        )

                        alarmDataStore.clearDismissedPrayerKey()
                        alarmDataStore.clearSnooze()
                        alarmDataStore.clearNaggingLoop(
                            reason = "$prayerName marked as Prayed via Notification ✓",
                            stageLabel = if (wasQaza) "PRAYED_LATE" else "PRAYED_ON_TIME"
                        )
                        // Automatically advances immediately to next prayer's PST or hides until next PST
                        // according to the user's AfterPrayedNotificationMode preference
                        scheduler.syncAndArmAllDailyAlarms(
                            postActiveWindowNotificationIfNeeded = true,
                            chimeOnPost = false
                        )
                    }

                    ExactPrayerAlarmScheduler.ACTION_SNOOZE_5M -> {
                        val snoozeUntilMs = System.currentTimeMillis() + (5 * 60_000L)
                        alarmDataStore.clearDismissedPrayerKey()
                        alarmDataStore.recordSnoozeFiveMinutes(prayerId, snoozeUntilMs)
                        PrayerNotificationHelper.cancelNotification(context)
                        scheduler.scheduleFiveMinuteSnooze(
                            prayerId = prayerId,
                            prayerName = prayerName,
                            dateIso = todayIso,
                            triggerAtEpochMillis = snoozeUntilMs
                        )
                    }

                    ExactPrayerAlarmScheduler.ACTION_DISMISS_NAG -> {
                        PrayerNotificationHelper.cancelNotification(context)
                        val keyToDismiss = eventKey.ifBlank { "${todayIso}_${prayerId}" }
                        alarmDataStore.recordDismissedPrayerKey(keyToDismiss)
                        alarmDataStore.clearSnooze()
                        alarmDataStore.clearNaggingLoop(
                            reason = "$prayerName notification dismissed until next event",
                            stageLabel = "DISMISSED"
                        )
                        scheduler.syncAndArmAllDailyAlarms(
                            postActiveWindowNotificationIfNeeded = false,
                            chimeOnPost = false
                        )
                    }

                    ExactPrayerAlarmScheduler.ACTION_PRAYER_ALARM_TRIGGER -> {
                        val triggerName = intent.getStringExtra(ExactPrayerAlarmScheduler.EXTRA_TRIGGER_TYPE)
                            ?: AlarmTriggerType.EVENT_PST.name
                        val triggerType = runCatching { AlarmTriggerType.valueOf(triggerName) }
                            .getOrDefault(AlarmTriggerType.EVENT_PST)
                        val nowMs = System.currentTimeMillis()

                        // Clear expired snooze or wake snooze
                        val runtimeState = alarmDataStore.runtimeStateFlow.first()
                        if (triggerType == AlarmTriggerType.EVENT_SNOOZE_WAKE ||
                            (runtimeState.snoozeUntilEpochMs > 0L && runtimeState.snoozeUntilEpochMs <= nowMs + 5_000L)
                        ) {
                            alarmDataStore.clearSnooze()
                        }

                        // Auto-mark any expired unprayed prayer window as MISSED_QADA (only if expired after first launch)
                        val prefs = dao.getUserPreferencesSync()
                        val firstLaunchEpochMs = prefs?.firstLaunchEpochMs ?: 0L
                        if (prefs?.autoQadaOnNextPrayer != false) {
                            val city = alarmDataStore.getSavedCitySnapshot()?.first
                                ?: repository.getSavedSelectedCity()?.first
                                ?: PrayerTimeCalculator.detectBestDefaultCityForDeviceTimeZone()
                            val calcConfig = runtimeState.toCalculationConfig()
                            val cityTz = PrayerTimeCalculator.getTimeZoneForCity(city)
                            val nowCal = Calendar.getInstance(cityTz).apply { timeInMillis = nowMs }
                            val activeSheetCal = ExactPrayerAlarmScheduler.resolveActiveSheetCalendar(city, nowCal, calcConfig)
                            val settingsMap = dao.getAllPrayerSettingsSync().associateBy { it.prayerId }
                            val allRecords = repository.allPrayerRecords.first()
                            val todaySchedules = ExactPrayerAlarmScheduler.buildSchedulesForDate(
                                city = city,
                                sheetCal = activeSheetCal,
                                calcConfig = calcConfig,
                                settingsMap = settingsMap,
                                allRecords = allRecords
                            )
                            for (win in todaySchedules) {
                                if (!win.isPrayed &&
                                    win.petEpochMs <= nowMs + 5_000L &&
                                    win.petEpochMs > firstLaunchEpochMs
                                ) {
                                    val rec = dao.getPrayerRecordSync(win.dateIso, win.prayerId)
                                    if (rec?.isPrayed != true &&
                                        rec?.completionStatus != PrayerCompletionStatus.MISSED_QADA.name
                                    ) {
                                        dao.upsertPrayerRecord(
                                            PrayerRecordEntity(
                                                dateIso = win.dateIso,
                                                prayerId = win.prayerId,
                                                isPrayed = false,
                                                isInJamaah = false,
                                                completedAtMillis = 0L,
                                                completionStatus = PrayerCompletionStatus.MISSED_QADA.name,
                                                nagCountTriggered = rec?.nagCountTriggered ?: 0
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Sync Five-Pillar launcher icon on prayer start/end boundaries
                        val shouldSyncIcon = triggerType == AlarmTriggerType.EVENT_PST ||
                            triggerType == AlarmTriggerType.EVENT_PET
                        if (shouldSyncIcon) {
                            LauncherIconManager.syncIcon(context)
                        }

                        // Resolve the immediate next event, chime ONCE with Notification Sound, and arm the next milestone
                        scheduler.syncAndArmAllDailyAlarms(
                            postActiveWindowNotificationIfNeeded = true,
                            chimeOnPost = true,
                            syncLauncherIconNow = false
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

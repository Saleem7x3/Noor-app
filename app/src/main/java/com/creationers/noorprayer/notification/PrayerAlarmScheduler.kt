package com.creationers.noorprayer.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.creationers.noorprayer.data.AppDatabase
import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.data.PrayerRecordEntity
import com.creationers.noorprayer.data.PrayerRepository
import com.creationers.noorprayer.data.PrayerSettingEntity
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.AppUpdateChecker
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.IslamicTerminologyResolver
import com.creationers.noorprayer.domain.LauncherIconManager
import com.creationers.noorprayer.domain.NextPrayerEventResolver
import com.creationers.noorprayer.domain.NextPrayerEventSnapshot
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.PrayerEventType
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.domain.PrayerWindowSchedule
import com.creationers.noorprayer.domain.TerminologyMode
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class AlarmTriggerType {
    EVENT_PST,
    EVENT_ADHAN,
    EVENT_JAMAAH,
    EVENT_PET,
    EVENT_SNOOZE_WAKE;

    companion object {
        fun fromEventType(eventType: PrayerEventType): AlarmTriggerType = when (eventType) {
            PrayerEventType.PST -> EVENT_PST
            PrayerEventType.ADHAN -> EVENT_ADHAN
            PrayerEventType.JAMAAH -> EVENT_JAMAAH
            PrayerEventType.PET -> EVENT_PET
        }
    }
}

/**
 * Simplified exact alarm scheduler that always arms ONLY the immediate next prayer event
 * transition (PST, Adhan/Azan, Jama'ah/Jamaat, or PET) plus tomorrow's Fajr rollover,
 * launcher icon boundary sync, and weekly update check.
 */
class ExactPrayerAlarmScheduler(private val context: Context) {

    val appContext: Context = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(true)
        } else {
            true
        }
    }

    private fun scheduleExactBroadcast(
        requestCode: Int,
        triggerAtEpochMillis: Long,
        intent: Intent,
        useAlarmClock: Boolean
    ) {
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtEpochMillis,
                    pendingIntent
                )
            } else if (useAlarmClock) {
                val showAppIntent = Intent(appContext, com.creationers.noorprayer.MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val showAppPi = PendingIntent.getActivity(
                    appContext,
                    requestCode + 5000,
                    showAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtEpochMillis, showAppPi),
                    pendingIntent
                )
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtEpochMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtEpochMillis,
                pendingIntent
            )
        }
    }

    private fun cancelRequestCode(requestCode: Int, action: String = ACTION_PRAYER_ALARM_TRIGGER) {
        val intent = Intent(appContext, PrayerAlarmReceiver::class.java).apply {
            this.action = action
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun cancelNextEventAlarms() {
        cancelRequestCode(REQUEST_CODE_NEXT_EVENT)
        cancelRequestCode(REQUEST_CODE_SNOOZE_WAKE)
    }

    fun scheduleFiveMinuteSnooze(
        prayerId: String,
        prayerName: String,
        dateIso: String,
        triggerAtEpochMillis: Long
    ) {
        val intent = Intent(appContext, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_PRAYER_ALARM_TRIGGER
            putExtra(EXTRA_PRAYER_ID, prayerId)
            putExtra(EXTRA_PRAYER_NAME, prayerName)
            putExtra(EXTRA_DATE_ISO, dateIso)
            putExtra(EXTRA_TRIGGER_TYPE, AlarmTriggerType.EVENT_SNOOZE_WAKE.name)
        }
        scheduleExactBroadcast(
            requestCode = REQUEST_CODE_SNOOZE_WAKE,
            triggerAtEpochMillis = triggerAtEpochMillis,
            intent = intent,
            useAlarmClock = false
        )
    }

    /**
     * Resolves today's + tomorrow's prayer windows, computes the immediate next event snapshot,
     * arms the exact wake alarm for that event's timestamp, and optionally updates the live
     * notification right away.
     */
    suspend fun syncAndArmAllDailyAlarms(
        cityOverride: CityLocation? = null,
        postActiveWindowNotificationIfNeeded: Boolean = false,
        chimeOnPost: Boolean = false,
        syncLauncherIconNow: Boolean = false
    ): NextPrayerEventSnapshot? {
        val db = AppDatabase.getInstance(appContext)
        val dao = db.prayerDao()
        val repository = PrayerRepository(dao)
        val alarmDataStore = PrayerAlarmDataStore(appContext)

        val city = cityOverride
            ?: alarmDataStore.getSavedCitySnapshot()?.first
            ?: repository.getSavedSelectedCity()?.first
            ?: PrayerTimeCalculator.detectBestDefaultCityForDeviceTimeZone()

        val runtimeState = alarmDataStore.runtimeStateFlow.first()
        val calcConfig = runtimeState.toCalculationConfig()
        val cityTz = PrayerTimeCalculator.getTimeZoneForCity(city)
        val nowMs = System.currentTimeMillis()
        val nowCal = Calendar.getInstance(cityTz).apply { timeInMillis = nowMs }

        val activeSheetCal = resolveActiveSheetCalendar(city, nowCal, calcConfig)
        val tomorrowSheetCal = (activeSheetCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }

        val settingsMap = dao.getAllPrayerSettingsSync().associateBy { it.prayerId }
        val allRecords = repository.allPrayerRecords.first()

        val schedules = buildSchedulesForDate(city, activeSheetCal, calcConfig, settingsMap, allRecords) +
            buildSchedulesForDate(city, tomorrowSheetCal, calcConfig, settingsMap, allRecords)

        val terms = IslamicTerminologyResolver.resolve(
            mode = TerminologyMode.fromStoredName(runtimeState.terminologyMode),
            city = city
        )
        PrayerNotificationHelper.setSouthAsianTermsActive(appContext, terms.isSouthAsian)

        val afterPrayedMode = AfterPrayedNotificationMode.fromStoredName(runtimeState.afterPrayedNotificationMode)
        val effectiveSnoozeUntil = if (runtimeState.snoozeUntilEpochMs > nowMs + 1_000L) {
            runtimeState.snoozeUntilEpochMs
        } else {
            0L
        }

        val snapshot = NextPrayerEventResolver.resolve(
            nowMs = nowMs,
            schedules = schedules,
            terms = terms,
            afterPrayedMode = afterPrayedMode,
            dismissedEventKey = runtimeState.dismissedPrayerKey,
            snoozeUntilEpochMs = effectiveSnoozeUntil,
            timeZone = cityTz
        )

        cancelRequestCode(REQUEST_CODE_NEXT_EVENT)

        if (snapshot != null && snapshot.targetEpochMs > nowMs) {
            val triggerType = AlarmTriggerType.fromEventType(snapshot.eventType)
            val eventIntent = Intent(appContext, PrayerAlarmReceiver::class.java).apply {
                action = ACTION_PRAYER_ALARM_TRIGGER
                putExtra(EXTRA_PRAYER_ID, snapshot.prayerId)
                putExtra(EXTRA_PRAYER_NAME, snapshot.prayerNameLocalized)
                putExtra(EXTRA_DATE_ISO, snapshot.dateIso)
                putExtra(EXTRA_TRIGGER_TYPE, triggerType.name)
                putExtra(EXTRA_EVENT_KEY, snapshot.eventKey)
            }
            scheduleExactBroadcast(
                requestCode = REQUEST_CODE_NEXT_EVENT,
                triggerAtEpochMillis = snapshot.targetEpochMs,
                intent = eventIntent,
                useAlarmClock = true
            )

            alarmDataStore.recordTriggerActivated(
                prayerId = snapshot.prayerId,
                dateIso = snapshot.dateIso,
                triggerStage = triggerType.name,
                nagIteration = 0,
                nextAlarmEpochMs = snapshot.targetEpochMs,
                foregroundActive = false,
                eventDescription = "Next: ${snapshot.titleText}"
            )
        }

        // Guaranteed next-day Fajr PST rollover alarm
        val tomorrowFajr = schedules.firstOrNull {
            it.prayerId == "FAJR" && it.pstEpochMs > nowMs + 60_000L
        }
        if (tomorrowFajr != null) {
            val rolloverIntent = Intent(appContext, PrayerAlarmReceiver::class.java).apply {
                action = ACTION_PRAYER_ALARM_TRIGGER
                putExtra(EXTRA_PRAYER_ID, "FAJR")
                putExtra(EXTRA_PRAYER_NAME, "Fajr")
                putExtra(EXTRA_DATE_ISO, tomorrowFajr.dateIso)
                putExtra(EXTRA_TRIGGER_TYPE, AlarmTriggerType.EVENT_PST.name)
            }
            scheduleExactBroadcast(
                requestCode = REQUEST_CODE_TOMORROW_FAJR_ROLLOVER,
                triggerAtEpochMillis = tomorrowFajr.pstEpochMs,
                intent = rolloverIntent,
                useAlarmClock = true
            )
        }

        if (postActiveWindowNotificationIfNeeded) {
            if (snapshot != null && snapshot.shouldShowNotification) {
                PrayerNotificationHelper.showNextEventNotification(
                    context = appContext,
                    snapshot = snapshot,
                    chimeOnPost = chimeOnPost
                )
            } else {
                PrayerNotificationHelper.cancelNotification(appContext)
            }
        }

        scheduleNextLauncherIconBoundarySync(cityOverride = city)
        if (syncLauncherIconNow) {
            LauncherIconManager.syncIcon(appContext, cityOverride = city)
        }
        scheduleWeeklyUpdateCheck()

        return snapshot
    }

    suspend fun scheduleNextLauncherIconBoundarySync(cityOverride: CityLocation? = null) {
        val alarmDataStore = PrayerAlarmDataStore(appContext)
        val runtimeState = alarmDataStore.runtimeStateFlow.first()
        val intent = Intent(appContext, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_SYNC_LAUNCHER_ICON
        }
        val existingPi = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_ICON_BOUNDARY_SYNC,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )

        if (!runtimeState.dynamicLauncherIconEnabled) {
            if (existingPi != null) {
                alarmManager.cancel(existingPi)
                existingPi.cancel()
            }
            return
        }

        val db = AppDatabase.getInstance(appContext)
        val repository = PrayerRepository(db.prayerDao())
        val city = cityOverride
            ?: alarmDataStore.getSavedCitySnapshot()?.first
            ?: repository.getSavedSelectedCity()?.first
            ?: PrayerTimeCalculator.detectBestDefaultCityForDeviceTimeZone()

        val calcConfig = runtimeState.toCalculationConfig()
        val cityTz = PrayerTimeCalculator.getTimeZoneForCity(city)
        val nowCal = Calendar.getInstance(cityTz)
        val todayStartCal = (nowCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val tomorrowStartCal = (todayStartCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }

        val todayCalc = PrayerTimeCalculator.calculateDailyPrayers(city, todayStartCal, calcConfig)
        val tomorrowCalc = PrayerTimeCalculator.calculateDailyPrayers(city, tomorrowStartCal, calcConfig)

        val todayStartMs = todayStartCal.timeInMillis
        val tomorrowStartMs = tomorrowStartCal.timeInMillis
        val candidateBoundaries = listOf(
            todayStartMs + todayCalc.fajrMinutes * 60_000L,
            todayStartMs + todayCalc.sunriseMinutes * 60_000L,
            todayStartMs + todayCalc.dhuhrMinutes * 60_000L,
            todayStartMs + todayCalc.asrMinutes * 60_000L,
            todayStartMs + todayCalc.maghribMinutes * 60_000L,
            todayStartMs + todayCalc.ishaMinutes * 60_000L,
            tomorrowStartMs + tomorrowCalc.fajrMinutes * 60_000L,
            tomorrowStartMs + tomorrowCalc.sunriseMinutes * 60_000L
        ).sorted()

        val nowMs = System.currentTimeMillis()
        val nextBoundaryMs = candidateBoundaries.firstOrNull { it > nowMs + 5_000L } ?: return

        scheduleExactBroadcast(
            requestCode = REQUEST_CODE_ICON_BOUNDARY_SYNC,
            triggerAtEpochMillis = nextBoundaryMs,
            intent = intent,
            useAlarmClock = false
        )
    }

    suspend fun scheduleWeeklyUpdateCheck(forceNextDelayMs: Long? = null) {
        val alarmDataStore = PrayerAlarmDataStore(appContext)
        val runtimeState = alarmDataStore.runtimeStateFlow.first()
        val intent = Intent(appContext, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_CHECK_APP_UPDATE
        }
        val existingPi = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_WEEKLY_UPDATE_CHECK,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )

        if (!runtimeState.autoUpdateCheckEnabled) {
            if (existingPi != null) {
                alarmManager.cancel(existingPi)
                existingPi.cancel()
            }
            return
        }

        val nowMs = System.currentTimeMillis()
        val targetEpochMs = when {
            forceNextDelayMs != null -> nowMs + forceNextDelayMs.coerceAtLeast(60_000L)
            runtimeState.lastUpdateCheckEpochMs > 0L -> {
                maxOf(
                    nowMs + AppUpdateChecker.APP_OPEN_CHECK_COOLDOWN_MS,
                    runtimeState.lastUpdateCheckEpochMs + AppUpdateChecker.WEEKLY_CHECK_INTERVAL_MS
                )
            }
            else -> nowMs + AppUpdateChecker.WEEKLY_CHECK_INTERVAL_MS
        }

        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_WEEKLY_UPDATE_CHECK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        runCatching {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                targetEpochMs,
                pendingIntent
            )
        }.onFailure {
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                targetEpochMs,
                pendingIntent
            )
        }
    }

    companion object {
        const val ACTION_PRAYER_ALARM_TRIGGER = "com.creationers.noorprayer.action.PRAYER_ALARM_TRIGGER"
        const val ACTION_MARK_PRAYED = "com.creationers.noorprayer.action.MARK_PRAYED"
        const val ACTION_SNOOZE_5M = "com.creationers.noorprayer.action.SNOOZE_5M"
        const val ACTION_DISMISS_NAG = "com.creationers.noorprayer.action.DISMISS_NAG"
        const val ACTION_SYNC_LAUNCHER_ICON = "com.creationers.noorprayer.action.SYNC_LAUNCHER_ICON"
        const val ACTION_CHECK_APP_UPDATE = "com.creationers.noorprayer.action.CHECK_APP_UPDATE"

        const val REQUEST_CODE_NEXT_EVENT = 990_001
        const val REQUEST_CODE_SNOOZE_WAKE = 990_002
        const val REQUEST_CODE_TOMORROW_FAJR_ROLLOVER = 990_101
        const val REQUEST_CODE_ICON_BOUNDARY_SYNC = 990_201
        const val REQUEST_CODE_WEEKLY_UPDATE_CHECK = 990_301

        const val EXTRA_PRAYER_ID = "extra_prayer_id"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_DATE_ISO = "extra_date_iso"
        const val EXTRA_TRIGGER_TYPE = "extra_trigger_type"
        const val EXTRA_EVENT_KEY = "extra_event_key"

        fun resolveActiveSheetCalendar(
            city: CityLocation,
            nowCal: Calendar,
            calcConfig: PrayerCalculationConfig
        ): Calendar {
            val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
            val initialCalc = PrayerTimeCalculator.calculateDailyPrayers(city, nowCal, calcConfig)
            val activeSheetCal = nowCal.clone() as Calendar
            if (nowMinutes < initialCalc.fajrMinutes) {
                val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                val yesterdayCalc = PrayerTimeCalculator.calculateDailyPrayers(city, yesterdayCal, calcConfig)
                if ((nowMinutes + 1440) < yesterdayCalc.islamicMidnightMinutes) {
                    activeSheetCal.add(Calendar.DAY_OF_YEAR, -1)
                }
            } else if (initialCalc.islamicMidnightMinutes < 1440 && nowMinutes >= initialCalc.islamicMidnightMinutes) {
                activeSheetCal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return activeSheetCal
        }

        fun buildSchedulesForDate(
            city: CityLocation,
            sheetCal: Calendar,
            calcConfig: PrayerCalculationConfig,
            settingsMap: Map<String, PrayerSettingEntity>,
            allRecords: List<PrayerRecordEntity>
        ): List<PrayerWindowSchedule> {
            val cityTz = PrayerTimeCalculator.getTimeZoneForCity(city)
            val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = cityTz }
            val sheetIso = dateFormatter.format(sheetCal.time)
            val startCal = (sheetCal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayStartMs = startCal.timeInMillis
            val isFriday = sheetCal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
            val calc = PrayerTimeCalculator.calculateDailyPrayers(city, sheetCal, calcConfig)
            val dayRecords = allRecords.filter { it.dateIso == sheetIso }.associateBy { it.prayerId }

            val defs = listOf(
                Triple("FAJR", calc.fajrMinutes, calc.sunriseMinutes),
                Triple("DHUHR", calc.dhuhrMinutes, calc.asrMinutes),
                Triple("ASR", calc.asrMinutes, calc.maghribMinutes),
                Triple("MAGHRIB", calc.maghribMinutes, calc.ishaMinutes),
                Triple("ISHA", calc.ishaMinutes, calc.islamicMidnightMinutes)
            )

            return defs.map { (id, pstMin, petMin) ->
                val settingsKey = if (id == "DHUHR" && isFriday) "JUMUAH" else id
                val setting = settingsMap[settingsKey]
                val defaultUseFixedAdhan = settingsKey != "MAGHRIB"
                val defaultFixedAdhanMin = when (settingsKey) {
                    "FAJR" -> 5 * 60
                    "DHUHR", "JUMUAH" -> 13 * 60
                    "ASR" -> 16 * 60 + 30
                    "ISHA" -> 20 * 60 + 15
                    else -> pstMin
                }
                val defaultJamaahOffset = when (settingsKey) {
                    "FAJR" -> 20
                    "JUMUAH" -> 30
                    "MAGHRIB" -> 10
                    else -> 15
                }
                val adhanMin = if (setting?.useFixedAdhanTime ?: defaultUseFixedAdhan) {
                    (setting?.fixedAdhanTimeMinutes ?: defaultFixedAdhanMin)
                        .coerceIn(0, 1439)
                        .coerceAtLeast(pstMin)
                } else {
                    (pstMin + (setting?.adhanOffsetMinutes ?: 0)).coerceAtLeast(pstMin)
                }
                val jamaahMin = if (setting?.useFixedTime == true) {
                    setting.fixedTimeMinutes.coerceAtLeast(adhanMin)
                } else {
                    (adhanMin + (setting?.jamaahOffsetMinutes ?: defaultJamaahOffset))
                        .coerceAtLeast(adhanMin)
                }

                val rec = dayRecords[id]
                val pstEpoch = dayStartMs + pstMin * 60_000L
                val adhanEpoch = (dayStartMs + adhanMin * 60_000L).coerceAtLeast(pstEpoch)
                val jamaahEpoch = (dayStartMs + jamaahMin * 60_000L).coerceAtLeast(adhanEpoch)
                val petEpoch = (dayStartMs + petMin * 60_000L).coerceAtLeast(jamaahEpoch + 60_000L)

                PrayerWindowSchedule(
                    prayerId = id,
                    dateIso = sheetIso,
                    isFriday = isFriday,
                    pstEpochMs = pstEpoch,
                    adhanEpochMs = adhanEpoch,
                    jamaahEpochMs = jamaahEpoch,
                    petEpochMs = petEpoch,
                    isPrayed = rec?.isPrayed == true,
                    prayedAtEpochMs = rec?.completedAtMillis ?: 0L
                )
            }
        }
    }
}

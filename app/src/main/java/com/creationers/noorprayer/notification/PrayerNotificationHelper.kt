package com.creationers.noorprayer.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.annotation.ColorInt
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.creationers.noorprayer.MainActivity
import com.creationers.noorprayer.R
import com.creationers.noorprayer.domain.AppUpdateInfo
import com.creationers.noorprayer.domain.IslamicTerminologyResolver
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.NextPrayerEventSnapshot
import com.creationers.noorprayer.domain.PrayerEventType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.TimeZone

/**
 * Simplified notification builder & publisher showing ONLY the immediate next prayer event
 * (PST, Adhan/Azan, Jama'ah/Jamaat, or PET) with a single loading bar filling up until that
 * event's exact time. Uses standard Notification Sound by default (never Alarm sound).
 */
object PrayerNotificationHelper {
    const val SILENT_JAMAAH_CHANNEL_ID = "noor_prayer_masjid_silent_channel"
    const val TEST_CHANNEL_ID = "noor_prayer_test_channel"
    const val APP_UPDATES_CHANNEL_ID = "noor_prayer_app_updates_channel"

    const val NOTIFICATION_ID = 1001
    const val TEST_NOTIFICATION_ID = 1002
    const val APP_UPDATE_NOTIFICATION_ID = 1003

    const val PREFS_NAME = "noor_prayer_sound_prefs"
    const val KEY_USE_SOUTH_ASIAN_TERMS = "use_south_asian_terms"
    const val KEY_MASJID_AUTO_SILENCE = "masjid_auto_silence_15m"

    // Unified event transition sound preference (Notification Sound is the default everywhere)
    const val KEY_EVENT_SOUND_MODE = "event_sound_mode"
    const val KEY_EVENT_CUSTOM_URI = "event_custom_uri"
    const val KEY_EVENT_CUSTOM_LABEL = "event_custom_label"

    const val EVENT_SOUND_NOTIFICATION = "NOTIFICATION"
    const val EVENT_SOUND_SILENT = "SILENT"
    const val EVENT_SOUND_CUSTOM = "CUSTOM"

    const val EXTRA_OPEN_APP_UPDATE = "com.creationers.noorprayer.EXTRA_OPEN_APP_UPDATE"

    // Semantic accent colors applied to Android's native notification loading bar & icon badge
    @ColorInt
    const val COLOR_ACCENT_GOLD: Int = 0xFFC59B27.toInt()
    @ColorInt
    const val COLOR_ACCENT_EMERALD: Int = 0xFF1B8A5A.toInt()
    @ColorInt
    const val COLOR_ACCENT_CORAL: Int = 0xFFD9483B.toInt()

    /**
     * Resolves the stage-aware notification progress bar & badge accent color:
     * - Upcoming / Waiting (PST): Warm Noor Gold
     * - Active Prayer Window (Adhan / Jama'ah / normal PET): Calm Emerald
     * - Urgent End-of-Window (PET <= 15m left or >= 85% elapsed): Urgent Coral
     */
    @ColorInt
    fun resolveNotificationAccentColor(snapshot: NextPrayerEventSnapshot): Int {
        return when (snapshot.eventType) {
            PrayerEventType.PST -> COLOR_ACCENT_GOLD
            PrayerEventType.ADHAN,
            PrayerEventType.JAMAAH -> COLOR_ACCENT_EMERALD
            PrayerEventType.PET -> {
                if (snapshot.remainingSeconds <= 15 * 60 || snapshot.progressPercent >= 85) {
                    COLOR_ACCENT_CORAL
                } else {
                    COLOR_ACCENT_EMERALD
                }
            }
        }
    }

    private val previewScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    @Volatile
    private var activePreviewRingtone: Ringtone? = null
    private var previewAutoStopJob: Job? = null

    fun isMasjidAutoSilenceEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_MASJID_AUTO_SILENCE, true)
    }

    fun setMasjidAutoSilenceEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_MASJID_AUTO_SILENCE, enabled).apply()
        ensureChannel(context)
    }

    fun setSouthAsianTermsActive(context: Context, active: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_USE_SOUTH_ASIAN_TERMS, active).apply()
    }

    fun getActiveTerms(context: Context): IslamicTerms {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val useSouthAsian = if (prefs.contains(KEY_USE_SOUTH_ASIAN_TERMS)) {
            prefs.getBoolean(KEY_USE_SOUTH_ASIAN_TERMS, false)
        } else {
            IslamicTerminologyResolver.isSouthAsianTimeZoneId(TimeZone.getDefault().id)
        }
        return if (useSouthAsian) IslamicTerms.SouthAsian else IslamicTerms.International
    }

    fun getEventSoundMode(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_EVENT_SOUND_MODE, EVENT_SOUND_NOTIFICATION)
        return when (stored) {
            EVENT_SOUND_SILENT, EVENT_SOUND_CUSTOM, EVENT_SOUND_NOTIFICATION -> stored
            else -> EVENT_SOUND_NOTIFICATION
        }
    }

    fun getEventCustomSoundUri(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_EVENT_CUSTOM_URI, null)
    }

    fun getEventCustomSoundLabel(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_EVENT_CUSTOM_LABEL, "Custom Notification Tone")
            ?: "Custom Notification Tone"
    }

    fun setEventSoundPreference(
        context: Context,
        mode: String,
        customUri: String? = null,
        customLabel: String? = null
    ) {
        val sanitizedMode = when (mode) {
            EVENT_SOUND_SILENT, EVENT_SOUND_CUSTOM, EVENT_SOUND_NOTIFICATION -> mode
            else -> EVENT_SOUND_NOTIFICATION
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString(KEY_EVENT_SOUND_MODE, sanitizedMode)
            if (customUri != null) {
                putString(KEY_EVENT_CUSTOM_URI, customUri)
            }
            if (!customLabel.isNullOrBlank()) {
                putString(KEY_EVENT_CUSTOM_LABEL, customLabel)
            }
            apply()
        }
        ensureChannel(context)
    }

    fun resolveEventSoundDisplayLabel(context: Context): String {
        return when (getEventSoundMode(context)) {
            EVENT_SOUND_SILENT -> "Silent"
            EVENT_SOUND_CUSTOM -> getEventCustomSoundLabel(context)
            else -> "Notification Sound"
        }
    }

    /**
     * Resolves the notification sound URI. Always defaults to [RingtoneManager.TYPE_NOTIFICATION]
     * and never uses Alarm sound.
     */
    fun resolveEventSoundUri(context: Context): Uri? {
        val defaultNotificationUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        return when (getEventSoundMode(context)) {
            EVENT_SOUND_SILENT -> null
            EVENT_SOUND_CUSTOM -> {
                val saved = getEventCustomSoundUri(context)
                if (!saved.isNullOrBlank()) {
                    runCatching { Uri.parse(saved) }.getOrNull() ?: defaultNotificationUri
                } else {
                    defaultNotificationUri
                }
            }
            else -> defaultNotificationUri
        }
    }

    fun getActiveEventChannelId(context: Context): String {
        val mode = getEventSoundMode(context)
        val customHash = (getEventCustomSoundUri(context) ?: "default").hashCode()
        return "noor_prayer_next_event_${mode.lowercase(Locale.US)}_$customHash"
    }

    fun toggleSoundPreview(
        context: Context,
        onStateChanged: (Boolean) -> Unit = {}
    ): Boolean {
        if (activePreviewRingtone?.isPlaying == true) {
            stopSoundPreview()
            onStateChanged(false)
            return false
        }
        stopSoundPreview()
        val uri = resolveEventSoundUri(context)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val ringtone = runCatching { RingtoneManager.getRingtone(context.applicationContext, uri) }.getOrNull()
        if (ringtone != null) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    ringtone.audioAttributes = notificationAudioAttributes()
                }
                ringtone.play()
                activePreviewRingtone = ringtone
                onStateChanged(true)
                previewAutoStopJob = previewScope.launch {
                    delay(5000L)
                    stopSoundPreview()
                    onStateChanged(false)
                }
            }.onFailure {
                stopSoundPreview()
                onStateChanged(false)
            }
        }
        return activePreviewRingtone?.isPlaying == true
    }

    fun stopSoundPreview() {
        previewAutoStopJob?.cancel()
        previewAutoStopJob = null
        runCatching {
            activePreviewRingtone?.let {
                if (it.isPlaying) it.stop()
            }
        }
        activePreviewRingtone = null
    }

    fun isSoundPreviewPlaying(): Boolean = activePreviewRingtone?.isPlaying == true

    fun formatElapsedSecondsOrHours(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val hours = clamped / 3600
        val mins = (clamped % 3600) / 60
        val secs = clamped % 60
        return if (hours > 0) {
            String.format(Locale.US, "%dh %02dm %02ds", hours, mins, secs)
        } else {
            String.format(Locale.US, "%dm %02ds", mins, secs)
        }
    }

    private fun notificationAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val defaultNotifUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val notifAttrs = notificationAudioAttributes()

            val eventMode = getEventSoundMode(context)
            val eventUri = resolveEventSoundUri(context)
            val eventChannelId = getActiveEventChannelId(context)

            val eventChannel = NotificationChannel(
                eventChannelId,
                "Prayer Event Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Live countdown and single transition chime for Prayer Start, Adhan, Jama'ah, and Prayer End"
                enableVibration(eventMode != EVENT_SOUND_SILENT)
                setSound(eventUri, if (eventUri != null) notifAttrs else null)
            }

            val silentMasjidChannel = NotificationChannel(
                SILENT_JAMAAH_CHANNEL_ID,
                "Masjid Silent Window (15m)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Silent notification with zero vibration during the 15-minute mosque congregation window"
                enableVibration(false)
                vibrationPattern = longArrayOf(0L)
                setSound(null, null)
            }

            val testChannel = NotificationChannel(
                TEST_CHANNEL_ID,
                "Test Notifications",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Immediate test notification to verify sound and delivery"
                enableVibration(true)
                setSound(defaultNotifUri, notifAttrs)
            }

            val appUpdatesChannel = NotificationChannel(
                APP_UPDATES_CHANNEL_ID,
                "App Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Periodic alerts when a new Noor Prayer release is published"
                enableVibration(false)
                setSound(defaultNotifUri, notifAttrs)
            }

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(eventChannel)
            manager.createNotificationChannel(silentMasjidChannel)
            manager.createNotificationChannel(testChannel)
            manager.createNotificationChannel(appUpdatesChannel)
        }
    }

    fun buildNextEventNotification(
        context: Context,
        snapshot: NextPrayerEventSnapshot,
        onlyAlertOnce: Boolean = false
    ): Notification {
        ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isSilentWindow = snapshot.isInsideMasjidSilentWindow && isMasjidAutoSilenceEnabled(context)
        val soundMode = getEventSoundMode(context)
        val isSilent = isSilentWindow || soundMode == EVENT_SOUND_SILENT
        val channelId = if (isSilentWindow) SILENT_JAMAAH_CHANNEL_ID else getActiveEventChannelId(context)
        val soundUri = if (isSilent) null else resolveEventSoundUri(context)

        val clampedPct = snapshot.progressPercent.coerceIn(0, 100)
        val bodyText = if (snapshot.canMarkCurrentPrayer) {
            "${snapshot.prayerNameLocalized} window active · ${snapshot.eventLabel} at ${snapshot.targetTimeFormatted}"
        } else {
            "Upcoming ${snapshot.prayerNameLocalized} · ${snapshot.eventLabel} at ${snapshot.targetTimeFormatted}"
        }
        val subText = if (isSilentWindow) {
            "Masjid Silent · ${snapshot.eventLabel}"
        } else {
            "${snapshot.eventLabel} · ${snapshot.targetTimeFormatted}"
        }

        val nowEpochMs = System.currentTimeMillis()
        val isCountdownTargetFuture = snapshot.targetEpochMs > nowEpochMs
        val chronometerAnchorMs = if (isCountdownTargetFuture) {
            snapshot.targetEpochMs
        } else {
            snapshot.segmentStartEpochMs.coerceAtMost(nowEpochMs)
        }

        val notificationAccentColor = resolveNotificationAccentColor(snapshot)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_noor_prayer)
            .setColor(notificationAccentColor)
            .setContentTitle(snapshot.titleText)
            .setContentText(bodyText)
            .setSubText(subText)
            .setProgress(100, clampedPct, false)
            .setShowWhen(true)
            .setWhen(chronometerAnchorMs)
            .setUsesChronometer(true)
            .setPriority(if (isSilentWindow) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setOnlyAlertOnce(onlyAlertOnce || isSilent)
            .setSilent(isSilent || onlyAlertOnce)
            .setContentIntent(contentPendingIntent)
            .setOngoing(false)
            .setAutoCancel(false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setChronometerCountDown(isCountdownTargetFuture)
        }

        if (isSilent || onlyAlertOnce) {
            builder.setVibrate(longArrayOf(0L))
            builder.setDefaults(0)
        } else if (soundUri != null) {
            builder.setSound(soundUri)
        }

        // Action 1 (only when an active unprayed prayer window is open): Mark as Prayed
        val activePrayerId = snapshot.activeUnprayedPrayerId
        if (!activePrayerId.isNullOrBlank()) {
            val markPrayedIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                action = ExactPrayerAlarmScheduler.ACTION_MARK_PRAYED
                putExtra(ExactPrayerAlarmScheduler.EXTRA_PRAYER_ID, activePrayerId)
                putExtra(
                    ExactPrayerAlarmScheduler.EXTRA_PRAYER_NAME,
                    snapshot.activeUnprayedPrayerName ?: snapshot.prayerNameLocalized
                )
                putExtra(
                    ExactPrayerAlarmScheduler.EXTRA_DATE_ISO,
                    snapshot.activeUnprayedDateIso ?: snapshot.dateIso
                )
            }
            val markPrayedPi = PendingIntent.getBroadcast(
                context,
                activePrayerId.hashCode() + 101,
                markPrayedIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, context.getString(R.string.mark_as_prayed), markPrayedPi)
        }

        // Action 2: Snooze 5m
        val snooze5mIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ExactPrayerAlarmScheduler.ACTION_SNOOZE_5M
            putExtra(ExactPrayerAlarmScheduler.EXTRA_PRAYER_ID, snapshot.prayerId)
            putExtra(ExactPrayerAlarmScheduler.EXTRA_PRAYER_NAME, snapshot.prayerNameLocalized)
            putExtra(ExactPrayerAlarmScheduler.EXTRA_DATE_ISO, snapshot.dateIso)
            putExtra(ExactPrayerAlarmScheduler.EXTRA_EVENT_KEY, snapshot.eventKey)
        }
        val snooze5mPi = PendingIntent.getBroadcast(
            context,
            snapshot.prayerId.hashCode() + 102,
            snooze5mIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, "Snooze 5m", snooze5mPi)

        // Action 3: Dismiss
        val dismissIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ExactPrayerAlarmScheduler.ACTION_DISMISS_NAG
            putExtra(ExactPrayerAlarmScheduler.EXTRA_PRAYER_ID, snapshot.prayerId)
            putExtra(ExactPrayerAlarmScheduler.EXTRA_PRAYER_NAME, snapshot.prayerNameLocalized)
            putExtra(ExactPrayerAlarmScheduler.EXTRA_DATE_ISO, snapshot.dateIso)
            putExtra(ExactPrayerAlarmScheduler.EXTRA_EVENT_KEY, snapshot.eventKey)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context,
            snapshot.prayerId.hashCode() + 103,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, "Dismiss", dismissPi)

        return builder.build()
    }

    fun showNextEventNotification(
        context: Context,
        snapshot: NextPrayerEventSnapshot,
        chimeOnPost: Boolean = false
    ): Boolean {
        val appCtx = context.applicationContext
        if (!snapshot.shouldShowNotification) {
            cancelNotification(appCtx)
            return false
        }

        val notification = buildNextEventNotification(
            context = appCtx,
            snapshot = snapshot,
            onlyAlertOnce = !chimeOnPost
        )
        return postNotificationIfPermitted(appCtx, notification, NOTIFICATION_ID)
    }

    fun postNotificationIfPermitted(
        context: Context,
        notification: Notification,
        notificationId: Int = NOTIFICATION_ID
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
        }
        val managerCompat = NotificationManagerCompat.from(context)
        if (!managerCompat.areNotificationsEnabled()) return false
        managerCompat.notify(notificationId, notification)
        return true
    }

    fun showTestNotification(
        context: Context,
        nextEventTitle: String,
        canScheduleExactAlarms: Boolean
    ): Boolean {
        val appCtx = context.applicationContext
        ensureChannel(appCtx)

        val openAppIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appCtx,
            TEST_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmStatus = if (canScheduleExactAlarms) {
            "Exact wake alarms active"
        } else {
            "Enable Alarms & Reminders in Settings for exact timing"
        }
        val bodyText = "Notifications are working. Next event: $nextEventTitle · $alarmStatus."
        val chimeUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notification = NotificationCompat.Builder(appCtx, TEST_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_noor_prayer)
            .setColor(COLOR_ACCENT_GOLD)
            .setContentTitle("Noor Prayer · Test Notification")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setSubText("Delivery Check")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setSound(chimeUri)
            .setAutoCancel(true)
            .setOngoing(false)
            .setContentIntent(contentPendingIntent)
            .build()

        return postNotificationIfPermitted(appCtx, notification, TEST_NOTIFICATION_ID)
    }

    fun showAppUpdateNotification(
        context: Context,
        updateInfo: AppUpdateInfo
    ): Boolean {
        ensureChannel(context)
        val openAppUpdateIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_APP_UPDATE, true)
        }
        val openAppUpdatePi = PendingIntent.getActivity(
            context,
            APP_UPDATE_NOTIFICATION_ID,
            openAppUpdateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val releasePageIntent = Intent(Intent.ACTION_VIEW, Uri.parse(updateInfo.releasePageUrl)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val releasePagePi = PendingIntent.getActivity(
            context,
            APP_UPDATE_NOTIFICATION_ID + 1,
            releasePageIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val chimeUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notification = NotificationCompat.Builder(context, APP_UPDATES_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_noor_prayer)
            .setColor(COLOR_ACCENT_GOLD)
            .setContentTitle("Noor Prayer ${updateInfo.latestVersionTag} available")
            .setContentText(updateInfo.releaseNotes)
            .setStyle(NotificationCompat.BigTextStyle().bigText(updateInfo.releaseNotes))
            .setSubText("App Update")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setSound(chimeUri)
            .setContentIntent(openAppUpdatePi)
            .setAutoCancel(true)
            .addAction(0, "Download in App", openAppUpdatePi)
            .addAction(0, "Release Notes", releasePagePi)
            .build()

        return postNotificationIfPermitted(context, notification, APP_UPDATE_NOTIFICATION_ID)
    }

    fun cancelNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}

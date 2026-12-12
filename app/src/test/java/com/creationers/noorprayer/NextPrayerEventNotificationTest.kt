package com.creationers.noorprayer

import android.app.Notification
import android.content.Context
import android.media.RingtoneManager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.domain.AfterPrayedNotificationMode
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.NextPrayerEventResolver
import com.creationers.noorprayer.domain.NextPrayerEventSnapshot
import com.creationers.noorprayer.domain.PrayerEventType
import com.creationers.noorprayer.domain.PrayerWindowSchedule
import com.creationers.noorprayer.notification.PrayerNotificationHelper
import com.creationers.noorprayer.ui.feature.alerts.NotificationLockScreenContent
import com.creationers.noorprayer.ui.feature.home.HomeHeroSection
import com.creationers.noorprayer.ui.feature.settings.ArchitectureBlueprintScreenContent
import com.creationers.noorprayer.ui.theme.MyApplicationTheme
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NextPrayerEventNotificationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private val utcZone: TimeZone = TimeZone.getTimeZone("UTC")
    private val baseDayMs = 1_770_000_000_000L // Deterministic UTC epoch anchor
    private val minMs = 60_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(PrayerNotificationHelper.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    private fun sampleDaySchedules(
        dhuhrPrayed: Boolean = false,
        dhuhrPrayedAtMs: Long = 0L,
        isFriday: Boolean = false
    ): List<PrayerWindowSchedule> {
        val dhuhrPst = baseDayMs + 12 * 60 * minMs
        val dhuhrAdhan = dhuhrPst + 10 * minMs
        val dhuhrJamaah = dhuhrAdhan + 20 * minMs
        val dhuhrPet = baseDayMs + 15 * 60 * minMs

        val asrPst = baseDayMs + 15 * 60 * minMs + 30 * minMs
        val asrAdhan = asrPst + 10 * minMs
        val asrJamaah = asrAdhan + 15 * minMs
        val asrPet = baseDayMs + 18 * 60 * minMs

        val maghribPst = baseDayMs + 18 * 60 * minMs + 15 * minMs
        val maghribAdhan = maghribPst // Zero-length PST -> Adhan gap (Maghrib)
        val maghribJamaah = maghribAdhan + 10 * minMs
        val maghribPet = baseDayMs + 19 * 60 * minMs + 30 * minMs

        return listOf(
            PrayerWindowSchedule(
                prayerId = "DHUHR",
                dateIso = "2026-12-11",
                isFriday = isFriday,
                pstEpochMs = dhuhrPst,
                adhanEpochMs = dhuhrAdhan,
                jamaahEpochMs = dhuhrJamaah,
                petEpochMs = dhuhrPet,
                isPrayed = dhuhrPrayed,
                prayedAtEpochMs = dhuhrPrayedAtMs
            ),
            PrayerWindowSchedule(
                prayerId = "ASR",
                dateIso = "2026-12-11",
                isFriday = isFriday,
                pstEpochMs = asrPst,
                adhanEpochMs = asrAdhan,
                jamaahEpochMs = asrJamaah,
                petEpochMs = asrPet,
                isPrayed = false
            ),
            PrayerWindowSchedule(
                prayerId = "MAGHRIB",
                dateIso = "2026-12-11",
                isFriday = isFriday,
                pstEpochMs = maghribPst,
                adhanEpochMs = maghribAdhan,
                jamaahEpochMs = maghribJamaah,
                petEpochMs = maghribPet,
                isPrayed = false
            )
        )
    }

    @Test
    fun `resolver steps sequentially through PST Adhan Jamaah and PET with exact loading percentages`() {
        val schedules = sampleDaySchedules()
        val dhuhr = schedules[0]

        // 1. Before Dhuhr PST -> targets DHUHR PST
        val beforePst = NextPrayerEventResolver.resolve(
            nowMs = dhuhr.pstEpochMs - 30 * minMs,
            schedules = schedules,
            terms = IslamicTerms.International,
            timeZone = utcZone
        )
        assertNotNull(beforePst)
        assertEquals("DHUHR", beforePst!!.prayerId)
        assertEquals(PrayerEventType.PST, beforePst.eventType)
        assertEquals("Starts", beforePst.eventLabel)
        assertEquals(50, beforePst.progressPercent) // Default 60m lead window -> 30m left = 50%
        assertFalse(beforePst.canMarkCurrentPrayer)
        assertTrue(beforePst.shouldShowNotification)

        // 2. Halfway between PST and Adhan (5m into 10m gap) -> ADHAN at 50%
        val midAdhan = NextPrayerEventResolver.resolve(
            nowMs = dhuhr.pstEpochMs + 5 * minMs,
            schedules = schedules,
            terms = IslamicTerms.International,
            timeZone = utcZone
        )
        assertNotNull(midAdhan)
        assertEquals(PrayerEventType.ADHAN, midAdhan!!.eventType)
        assertEquals("Adhan", midAdhan.eventLabel)
        assertEquals(50, midAdhan.progressPercent)
        assertTrue(midAdhan.canMarkCurrentPrayer)
        assertEquals("DHUHR", midAdhan.activeUnprayedPrayerId)

        // 3. Halfway between Adhan and Jama'ah (10m into 20m gap) -> JAMAAH at 50%
        val midJamaah = NextPrayerEventResolver.resolve(
            nowMs = dhuhr.adhanEpochMs + 10 * minMs,
            schedules = schedules,
            terms = IslamicTerms.International,
            timeZone = utcZone
        )
        assertNotNull(midJamaah)
        assertEquals(PrayerEventType.JAMAAH, midJamaah!!.eventType)
        assertEquals("Jama'ah", midJamaah.eventLabel)
        assertEquals(50, midJamaah.progressPercent)
        assertTrue(midJamaah.canMarkCurrentPrayer)

        // 4. After Jama'ah, halfway to PET -> PET at 50%
        val jamaahToPetSpan = dhuhr.petEpochMs - dhuhr.jamaahEpochMs
        val midPet = NextPrayerEventResolver.resolve(
            nowMs = dhuhr.jamaahEpochMs + jamaahToPetSpan / 2,
            schedules = schedules,
            terms = IslamicTerms.International,
            timeZone = utcZone
        )
        assertNotNull(midPet)
        assertEquals(PrayerEventType.PET, midPet!!.eventType)
        assertEquals("Ends", midPet.eventLabel)
        assertEquals(50, midPet.progressPercent)
        assertTrue(midPet.canMarkCurrentPrayer)

        // Masjid 15m silent window check immediately after Jama'ah
        val rightAfterJamaah = NextPrayerEventResolver.resolve(
            nowMs = dhuhr.jamaahEpochMs + 5 * minMs,
            schedules = schedules,
            terms = IslamicTerms.International,
            timeZone = utcZone
        )
        assertTrue(rightAfterJamaah!!.isInsideMasjidSilentWindow)
    }

    @Test
    fun `zero-length PST to Adhan gap for Maghrib advances directly to Jamaah`() {
        val schedules = sampleDaySchedules()
        val maghrib = schedules[2]

        val snapshot = NextPrayerEventResolver.resolve(
            nowMs = maghrib.pstEpochMs + 2 * minMs,
            schedules = schedules,
            terms = IslamicTerms.International,
            timeZone = utcZone
        )
        assertNotNull(snapshot)
        assertEquals("MAGHRIB", snapshot!!.prayerId)
        assertEquals(PrayerEventType.JAMAAH, snapshot.eventType)
        assertEquals(20, snapshot.progressPercent) // 2m of 10m
        assertTrue(snapshot.canMarkCurrentPrayer)
    }

    @Test
    fun `after marking prayer prayed respects ADVANCE_TO_NEXT_PST default and HIDE_UNTIL_NEXT_PST option`() {
        val dhuhrPst = baseDayMs + 12 * 60 * minMs
        val prayedAt = dhuhrPst + 35 * minMs
        val schedules = sampleDaySchedules(dhuhrPrayed = true, dhuhrPrayedAtMs = prayedAt)
        val nowMs = prayedAt + 10 * minMs

        // Mode 1 (Default): Advance immediately to Asr PST and keep showing notification
        val advanceSnapshot = NextPrayerEventResolver.resolve(
            nowMs = nowMs,
            schedules = schedules,
            terms = IslamicTerms.International,
            afterPrayedMode = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST,
            timeZone = utcZone
        )
        assertNotNull(advanceSnapshot)
        assertEquals("ASR", advanceSnapshot!!.prayerId)
        assertEquals(PrayerEventType.PST, advanceSnapshot.eventType)
        assertFalse(advanceSnapshot.canMarkCurrentPrayer)
        assertTrue(advanceSnapshot.shouldShowNotification)
        assertNull(advanceSnapshot.hiddenReason)

        // Mode 2: Hide notification until Asr PST begins
        val hideSnapshot = NextPrayerEventResolver.resolve(
            nowMs = nowMs,
            schedules = schedules,
            terms = IslamicTerms.International,
            afterPrayedMode = AfterPrayedNotificationMode.HIDE_UNTIL_NEXT_PST,
            timeZone = utcZone
        )
        assertNotNull(hideSnapshot)
        assertEquals("ASR", hideSnapshot!!.prayerId)
        assertEquals(PrayerEventType.PST, hideSnapshot.eventType)
        assertFalse(hideSnapshot.canMarkCurrentPrayer)
        assertFalse(hideSnapshot.shouldShowNotification)
        assertNotNull(hideSnapshot.hiddenReason)
        assertTrue(hideSnapshot.hiddenReason!!.contains("Asr starts"))
    }

    @Test
    fun `South Asian and International terminology adapt event labels including Friday congregation`() {
        val schedules = sampleDaySchedules(isFriday = true)
        val dhuhr = schedules[0]

        val southAsianAdhan = NextPrayerEventResolver.resolve(
            nowMs = dhuhr.pstEpochMs + 2 * minMs,
            schedules = schedules,
            terms = IslamicTerms.SouthAsian,
            timeZone = utcZone
        )
        assertEquals("Jummah", southAsianAdhan!!.prayerNameLocalized)
        assertEquals("Azan", southAsianAdhan.eventLabel)

        val southAsianJamaat = NextPrayerEventResolver.resolve(
            nowMs = dhuhr.adhanEpochMs + 2 * minMs,
            schedules = schedules,
            terms = IslamicTerms.SouthAsian,
            timeZone = utcZone
        )
        assertEquals("Jummah", southAsianJamaat!!.eventLabel)

        val weekdaySchedules = sampleDaySchedules(isFriday = false)
        val southAsianZuhr = NextPrayerEventResolver.resolve(
            nowMs = weekdaySchedules[0].adhanEpochMs + 2 * minMs,
            schedules = weekdaySchedules,
            terms = IslamicTerms.SouthAsian,
            timeZone = utcZone
        )
        assertEquals("Zuhr", southAsianZuhr!!.prayerNameLocalized)
        assertEquals("Jamaat", southAsianZuhr.eventLabel)
    }

    @Test
    fun `dismiss hides only current eventKey and snooze suppresses until wake timestamp`() {
        val schedules = sampleDaySchedules()
        val dhuhr = schedules[0]
        val adhanNow = dhuhr.pstEpochMs + 3 * minMs
        val adhanSnapshot = NextPrayerEventResolver.resolve(
            nowMs = adhanNow,
            schedules = schedules,
            terms = IslamicTerms.International,
            timeZone = utcZone
        )!!

        // Dismissing ADHAN hides ADHAN...
        val dismissedAdhan = NextPrayerEventResolver.resolve(
            nowMs = adhanNow,
            schedules = schedules,
            terms = IslamicTerms.International,
            dismissedEventKey = adhanSnapshot.eventKey,
            timeZone = utcZone
        )!!
        assertFalse(dismissedAdhan.shouldShowNotification)
        assertEquals("Dismissed until next event", dismissedAdhan.hiddenReason)

        // ...but automatically resumes once JAMAAH begins
        val nextJamaah = NextPrayerEventResolver.resolve(
            nowMs = dhuhr.adhanEpochMs + 2 * minMs,
            schedules = schedules,
            terms = IslamicTerms.International,
            dismissedEventKey = adhanSnapshot.eventKey,
            timeZone = utcZone
        )!!
        assertEquals(PrayerEventType.JAMAAH, nextJamaah.eventType)
        assertTrue(nextJamaah.shouldShowNotification)

        // Active 5m snooze suppresses until snoozeUntilEpochMs passes
        val snoozed = NextPrayerEventResolver.resolve(
            nowMs = adhanNow,
            schedules = schedules,
            terms = IslamicTerms.International,
            snoozeUntilEpochMs = adhanNow + 5 * minMs,
            timeZone = utcZone
        )!!
        assertFalse(snoozed.shouldShowNotification)
        assertEquals("Snoozed for 5m", snoozed.hiddenReason)

        val afterSnooze = NextPrayerEventResolver.resolve(
            nowMs = adhanNow + 5 * minMs + 2_000L,
            schedules = schedules,
            terms = IslamicTerms.International,
            snoozeUntilEpochMs = adhanNow + 5 * minMs,
            timeZone = utcZone
        )!!
        assertTrue(afterSnooze.shouldShowNotification)
    }

    @Test
    fun `notification helper defaults to Notification Sound sanitizes legacy ALARM and builds loading-bar actions`() {
        // Default must always be Notification Sound (never Alarm)
        assertEquals(
            PrayerNotificationHelper.EVENT_SOUND_NOTIFICATION,
            PrayerNotificationHelper.getEventSoundMode(context)
        )
        assertEquals(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            PrayerNotificationHelper.resolveEventSoundUri(context)
        )

        // Legacy "ALARM" value in SharedPreferences must sanitize to Notification Sound
        context.getSharedPreferences(PrayerNotificationHelper.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(PrayerNotificationHelper.KEY_EVENT_SOUND_MODE, "ALARM")
            .commit()
        assertEquals(
            PrayerNotificationHelper.EVENT_SOUND_NOTIFICATION,
            PrayerNotificationHelper.getEventSoundMode(context)
        )

        val futureBaseMs = System.currentTimeMillis() + 5 * minMs
        val activeSnapshot = NextPrayerEventSnapshot(
            prayerId = "ASR",
            prayerNameLocalized = "Asr",
            dateIso = "2026-12-11",
            isJumuah = false,
            eventType = PrayerEventType.JAMAAH,
            eventLabel = "Jama'ah",
            segmentStartEpochMs = futureBaseMs - 15 * minMs,
            targetEpochMs = futureBaseMs + 10 * minMs,
            targetTimeFormatted = "04:00 PM",
            progressPercent = 65,
            progressFraction = 0.65f,
            remainingSeconds = 420,
            activeUnprayedPrayerId = "ASR",
            activeUnprayedPrayerName = "Asr",
            activeUnprayedDateIso = "2026-12-11",
            isInsideMasjidSilentWindow = false,
            shouldShowNotification = true
        )
        val activeNotif = PrayerNotificationHelper.buildNextEventNotification(context, activeSnapshot)
        assertEquals(Notification.CATEGORY_REMINDER, activeNotif.category)
        assertEquals(PrayerNotificationHelper.COLOR_ACCENT_EMERALD, activeNotif.color)
        assertEquals(65, activeNotif.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(100, activeNotif.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
        assertTrue(activeNotif.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(activeNotif.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(activeSnapshot.targetEpochMs, activeNotif.`when`)
        assertEquals(3, activeNotif.actions?.size)
        assertEquals("Mark as Prayed", activeNotif.actions[0].title.toString())
        assertEquals("Snooze 5m", activeNotif.actions[1].title.toString())
        assertEquals("Dismiss", activeNotif.actions[2].title.toString())

        // Elapsed target switches native chronometer to count-up anchored at segmentStartEpochMs
        val elapsedSnapshot = activeSnapshot.copy(
            segmentStartEpochMs = baseDayMs,
            targetEpochMs = baseDayMs + 10 * minMs
        )
        val elapsedNotif = PrayerNotificationHelper.buildNextEventNotification(context, elapsedSnapshot)
        assertTrue(elapsedNotif.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertFalse(elapsedNotif.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(elapsedSnapshot.segmentStartEpochMs, elapsedNotif.`when`)

        // Waiting for next PST (no active unprayed prayer) -> Gold accent & 2 actions (Snooze 5m, Dismiss)
        val upcomingSnapshot = activeSnapshot.copy(
            eventType = PrayerEventType.PST,
            eventLabel = "Starts",
            activeUnprayedPrayerId = null,
            activeUnprayedPrayerName = null,
            activeUnprayedDateIso = null
        )
        val upcomingNotif = PrayerNotificationHelper.buildNextEventNotification(context, upcomingSnapshot)
        assertEquals(PrayerNotificationHelper.COLOR_ACCENT_GOLD, upcomingNotif.color)
        assertEquals(2, upcomingNotif.actions?.size)
        assertEquals("Snooze 5m", upcomingNotif.actions[0].title.toString())
        assertEquals("Dismiss", upcomingNotif.actions[1].title.toString())

        // Urgent PET (<= 15m remaining) -> Coral accent color on notification progress bar
        val urgentPetSnapshot = activeSnapshot.copy(
            eventType = PrayerEventType.PET,
            eventLabel = "Ends",
            progressPercent = 90,
            remainingSeconds = 600
        )
        val urgentPetNotif = PrayerNotificationHelper.buildNextEventNotification(context, urgentPetSnapshot)
        assertEquals(PrayerNotificationHelper.COLOR_ACCENT_CORAL, urgentPetNotif.color)
    }

    @Test
    fun `settings screen shows simplified Notifications card without nag loops or alarm sound options`() {
        var selectedAfterPrayed: AfterPrayedNotificationMode? = null
        val uiState = PrayerDashboardUiState(
            afterPrayedNotificationMode = AfterPrayedNotificationMode.ADVANCE_TO_NEXT_PST
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                ArchitectureBlueprintScreenContent(
                    uiState = uiState,
                    onRequestGpsLocation = {},
                    onUpdateAfterPrayedNotificationMode = { selectedAfterPrayed = it },
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_notifications_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("after_prayed_chip_advance")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("after_prayed_chip_hide")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(AfterPrayedNotificationMode.HIDE_UNTIL_NEXT_PST, selectedAfterPrayed)

        composeTestRule.onNodeWithTag("event_sound_chip_notification")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("event_sound_chip_silent")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("event_sound_chip_custom")
            .performScrollTo()
            .assertIsDisplayed()

        // Legacy nagging loop & Alarm sound chips must not exist
        composeTestRule.onNodeWithTag("nag_interval_chip_10m").assertDoesNotExist()
        composeTestRule.onNodeWithTag("urgent_sound_chip_alarm").assertDoesNotExist()
    }

    @Test
    fun `screen 1 classic upcoming layout shows times breakdown checkpoint bar locked button and expandable alert armed pill`() {
        val zuhrUpcoming = PrayerItemUiModel(
            id = "DHUHR",
            nameEnglish = "Zuhr",
            nameArabic = "الظهر",
            pstMinutes = 12 * 60 + 15,
            adhanOffsetMinutes = 45,
            jamaahOffsetMinutes = 30,
            isPrayed = false,
            isInJamaah = false,
            canMarkPrayed = false,
            isCurrent = false,
            isNext = true,
            endMinutes = 15 * 60 + 28,
            displayEndMinutes = 15 * 60 + 28
        )
        val uiState = PrayerDashboardUiState(
            featuredPrayer = zuhrUpcoming,
            isFeaturedPrayerActiveWindow = false,
            heroHeaderStatusLabel = "UPCOMING PRAYER",
            heroJamaahPillText = "Jamaat 01:30 PM",
            lockScreenBlinkItems = listOf("Prayer in 1m 04s", "Azan in 46m 08s", "Jamaat in 1h 16m 07s"),
            terms = IslamicTerms.SouthAsian
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                NotificationLockScreenContent(
                    uiState = uiState,
                    onMarkAsPrayed = {},
                    onSnoozeFiveMinutes = {},
                    onNotificationTriggered = {},
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("next_event_headline")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Zuhr")
        composeTestRule.onNodeWithTag("lock_screen_times_breakdown")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_progress_bar")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_mark_as_prayed_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Unlocks at 12:15 PM")
        composeTestRule.onNodeWithTag("notification_snooze_5m_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("notification_dismiss_button").assertDoesNotExist()

        // Expand Alert Armed pill and verify both Send Test and Post Live Alert actions appear
        composeTestRule.onNodeWithTag("trigger_system_notification_button")
            .performScrollTo()
            .assertTextContains("Alert Armed · Zuhr 12:15 PM")
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("send_test_notification_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_live_notification_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `screen 1 classic active layout shows mark prayed and active window snooze`() {
        var markedPrayed = false
        var snoozed = false
        val asrActive = PrayerItemUiModel(
            id = "ASR",
            nameEnglish = "Asr",
            nameArabic = "العصر",
            pstMinutes = 15 * 60 + 30,
            adhanOffsetMinutes = 10,
            jamaahOffsetMinutes = 15,
            isPrayed = false,
            isInJamaah = false,
            canMarkPrayed = true,
            isCurrent = true,
            isNext = false,
            endMinutes = 18 * 60 + 15,
            displayEndMinutes = 18 * 60 + 15
        )
        val uiState = PrayerDashboardUiState(
            featuredPrayer = asrActive,
            isFeaturedPrayerActiveWindow = true,
            isSnoozeEnabled = true,
            heroHeaderStatusLabel = "CURRENT PRAYER",
            heroJamaahPillText = "Jama'ah 03:55 PM",
            notificationProgressFraction = 0.4f
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                NotificationLockScreenContent(
                    uiState = uiState,
                    onMarkAsPrayed = { markedPrayed = true },
                    onSnoozeFiveMinutes = { snoozed = true },
                    onNotificationTriggered = {},
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("next_event_headline")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Asr")
        composeTestRule.onNodeWithTag("lock_screen_stage_header")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("checkpoint_adhan_marker")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("checkpoint_jamaah_marker")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_mark_as_prayed_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Mark Asr Prayed")
            .performClick()
        composeTestRule.onNodeWithTag("notification_snooze_5m_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertTrue(markedPrayed)
        assertTrue(snoozed)
    }

    @Test
    fun `screen 2 hero shows loading progress bar with labels and blinks only while waiting for next prayer`() {
        val asrPrayer = PrayerItemUiModel(
            id = "ASR",
            nameEnglish = "Asr",
            nameArabic = "العصر",
            pstMinutes = 15 * 60 + 30,
            adhanOffsetMinutes = 10,
            jamaahOffsetMinutes = 15,
            isPrayed = false,
            isInJamaah = false,
            canMarkPrayed = false,
            isCurrent = false,
            isNext = true,
            endMinutes = 18 * 60 + 15,
            displayEndMinutes = 18 * 60 + 15
        )
        val waitingState = PrayerDashboardUiState(
            featuredPrayer = asrPrayer,
            isFeaturedPrayerActiveWindow = false,
            isIshaMissedAfterMidnight = false,
            heroCountdownSubtitleText = "Next prayer in 42m 10s",
            heroCountdownBlinkItems = listOf(
                "Next prayer in 42m 10s",
                "Next Adhan in 52m 10s",
                "Next Jama'ah in 1h 07m 10s"
            ),
            progressLeftLabelText = "42m 10s remaining until Asr",
            progressRightLabelText = "48% loaded"
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                HomeHeroSection(
                    uiState = waitingState,
                    featuredPrayer = asrPrayer,
                    featuredAdhan = "03:40 PM",
                    featuredJamaah = "03:55 PM",
                    featuredEnd = "06:15 PM",
                    fallbackHeroProgressFraction = 0.48f,
                    isTightDisplay = false,
                    onEditJamaahClicked = {},
                    onRequestMarkLateIsha = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hero_progress_loading_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_progress_time_left_label")
            .assertIsDisplayed()
            .assertTextContains("42m 10s remaining until Asr")
        composeTestRule.onNodeWithTag("hero_progress_percent_label")
            .assertIsDisplayed()
            .assertTextContains("48% loaded")
        composeTestRule.onNodeWithTag("hero_countdown_blink_dots", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `screen 2 hero disables blinking countdown during active unprayed prayer window`() {
        val asrActive = PrayerItemUiModel(
            id = "ASR",
            nameEnglish = "Asr",
            nameArabic = "العصر",
            pstMinutes = 15 * 60 + 30,
            adhanOffsetMinutes = 10,
            jamaahOffsetMinutes = 15,
            isPrayed = false,
            isInJamaah = false,
            canMarkPrayed = true,
            isCurrent = true,
            isNext = false,
            endMinutes = 18 * 60 + 15,
            displayEndMinutes = 18 * 60 + 15
        )
        val activeState = PrayerDashboardUiState(
            featuredPrayer = asrActive,
            isFeaturedPrayerActiveWindow = true,
            isIshaMissedAfterMidnight = false,
            heroCountdownSubtitleText = "Jama'ah in 12m 05s",
            // Even if blink items were supplied, Screen 2 must NOT blink during an active prayer window
            heroCountdownBlinkItems = listOf("Next prayer in 12m", "Next Adhan in 15m"),
            progressLeftLabelText = "12m 05s remaining before Jama'ah",
            progressRightLabelText = "34% elapsed"
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                HomeHeroSection(
                    uiState = activeState,
                    featuredPrayer = asrActive,
                    featuredAdhan = "03:40 PM",
                    featuredJamaah = "03:55 PM",
                    featuredEnd = "06:15 PM",
                    fallbackHeroProgressFraction = 0.34f,
                    isTightDisplay = false,
                    onEditJamaahClicked = {},
                    onRequestMarkLateIsha = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hero_progress_loading_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_progress_time_left_label")
            .assertIsDisplayed()
            .assertTextContains("12m 05s remaining before Jama'ah")
        composeTestRule.onNodeWithTag("hero_progress_percent_label")
            .assertIsDisplayed()
            .assertTextContains("34% elapsed")
        composeTestRule.onNodeWithTag("hero_countdown_blink_dots", useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag("hero_countdown_status_text")
            .assertIsDisplayed()
            .assertTextContains("Jama'ah in 12m 05s")
    }
}

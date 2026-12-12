package com.creationers.noorprayer.ui.feature.onboarding

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.IslamicTerms
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.arabicCalligraphyStyle
import com.creationers.noorprayer.viewmodel.OnboardingCatchUpChoice
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Immutable
internal data class OnboardingCatchUpPrayerRow(
    val prayerId: String,
    val nameEnglish: String,
    val nameArabic: String,
    val pstMinutes: Int
)

@Immutable
internal data class OnboardingCatchUpContext(
    val targetDateIso: String,
    val isPastMidnightYesterdayMode: Boolean,
    val heading: String,
    val subtitle: String,
    val prayers: List<OnboardingCatchUpPrayerRow>
)

@Composable
fun OnboardingScreenContent(
    uiState: PrayerDashboardUiState,
    onSelectCity: (CityLocation) -> Unit,
    onSearchLocationQueryChanged: (String) -> Unit,
    onAddCustomLocation: (String, String, Double, Double) -> Unit,
    onRequestGpsLocation: () -> Unit,
    isDeviceLocationEnabled: () -> Boolean,
    onMarkPendingGpsAfterSettings: () -> Unit,
    onUpdateCalculationConfig: (PrayerCalculationConfig) -> Unit,
    onCompleteOnboarding: (String?, Map<String, OnboardingCatchUpChoice>, Boolean) -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = NoorTheme.colors

    var currentStep by remember { mutableIntStateOf(0) } // 0..3
    var ignorePriorDaysChoice by remember { mutableStateOf(true) }
    val catchUpSelections = remember { mutableStateMapOf<String, OnboardingCatchUpChoice>() }
    var gpsStatusNote by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = currentStep > 0) {
        currentStep = (currentStep - 1).coerceAtLeast(0)
    }

    fun launchLocationEnableSettings() {
        onMarkPendingGpsAfterSettings()
        gpsStatusNote = "Turn on Device Location in Android Settings, then return here."
        onBannerMessage("Turn on Location Services to resolve your GPS position")
        runCatching {
            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }.onFailure {
            gpsStatusNote = "Could not open Android Location Settings. Select your city manually below."
        }
    }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            if (!isDeviceLocationEnabled()) {
                launchLocationEnableSettings()
            } else {
                gpsStatusNote = "Acquiring GPS fix..."
                onRequestGpsLocation()
            }
        } else {
            gpsStatusNote = "Location permission denied. You can search or enter your city below."
            onBannerMessage("Location permission denied — select a city manually")
        }
    }

    fun triggerGpsFlow() {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            gpsPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else if (!isDeviceLocationEnabled()) {
            launchLocationEnableSettings()
        } else {
            gpsStatusNote = "Acquiring GPS fix..."
            onRequestGpsLocation()
        }
    }

    val catchUpContext = remember(uiState.selectedCity, uiState.calculationConfig, uiState.terms, currentStep) {
        computeOnboardingCatchUpContext(uiState.selectedCity, uiState.calculationConfig, uiState.terms)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .testTag("onboarding_root_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
        ) {
            // Top step progress header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 0) {
                        IconButton(
                            onClick = { currentStep -= 1 },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("onboarding_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Previous step",
                                tint = colors.inkPrimary
                            )
                        }
                    } else {
                        Box(modifier = Modifier.size(40.dp))
                    }

                    Text(
                        text = "STEP ${currentStep + 1} OF 4",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = IbmPlexMonoFontFamily,
                            letterSpacing = 1.2.sp
                        ),
                        color = colors.accentGold,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("onboarding_step_indicator")
                    )

                    Box(modifier = Modifier.size(40.dp))
                }

                // 2dp hairline progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(colors.hairline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((currentStep + 1) / 4f)
                            .background(colors.accentGold)
                    )
                }
            }

            // Scrollable step body
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    fadeIn(tween(180)).togetherWith(fadeOut(tween(140)))
                },
                modifier = Modifier.weight(1f),
                label = "onboarding_step_content"
            ) { step ->
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    when (step) {
                        0 -> OnboardingLocationStep(
                            uiState = uiState,
                            gpsStatusNote = gpsStatusNote,
                            onTriggerGps = ::triggerGpsFlow,
                            onSelectCity = { city ->
                                gpsStatusNote = null
                                onSelectCity(city)
                            },
                            onSearchQueryChanged = onSearchLocationQueryChanged,
                            onAddCustomLocation = { name, country, lat, lon ->
                                gpsStatusNote = null
                                onAddCustomLocation(name, country, lat, lon)
                            }
                        )

                        1 -> OnboardingMadhabMethodStep(
                            uiState = uiState,
                            onUpdateCalculationConfig = onUpdateCalculationConfig
                        )

                        2 -> OnboardingCatchUpStep(
                            catchUpContext = catchUpContext,
                            terms = uiState.terms,
                            selections = catchUpSelections
                        )

                        3 -> OnboardingAnalyticsStartStep(
                            uiState = uiState,
                            catchUpContext = catchUpContext,
                            loggedCatchUpCount = catchUpSelections.values.count { it != OnboardingCatchUpChoice.UNMARKED },
                            ignorePriorDays = ignorePriorDaysChoice,
                            onSelectIgnorePriorDays = { ignorePriorDaysChoice = it }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // Sticky bottom action footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.canvas)
            ) {
                AppleHairlineDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep == 2 && catchUpContext.prayers.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                catchUpSelections.clear()
                                currentStep = 3
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.5.dp, colors.hairlineStrong),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("onboarding_skip_catchup_button")
                        ) {
                            AutoSizeSingleLineText(
                                text = "Skip",
                                style = MaterialTheme.typography.labelLarge,
                                maxFontSize = 13.sp,
                                minFontSize = 11.sp,
                                color = colors.inkSecondary
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (currentStep < 3) {
                                currentStep += 1
                            } else {
                                onCompleteOnboarding(
                                    if (catchUpContext.prayers.isNotEmpty()) catchUpContext.targetDateIso else null,
                                    catchUpSelections.toMap(),
                                    ignorePriorDaysChoice
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.inkPrimary,
                            contentColor = colors.surfaceCard
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(if (currentStep < 3) "onboarding_continue_button" else "onboarding_finish_button")
                    ) {
                        AutoSizeSingleLineText(
                            text = if (currentStep < 3) "Continue" else "Finish & Start Tracking",
                            style = MaterialTheme.typography.titleSmall,
                            maxFontSize = 14.5.sp,
                            minFontSize = 12.sp,
                            color = colors.surfaceCard,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (currentStep < 3) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun OnboardingStepHeader(
    title: String,
    arabicLabel: String,
    subtitle: String
) {
    val colors = NoorTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.inkPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = arabicLabel,
                style = arabicCalligraphyStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = colors.accentGold
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary
        )
    }
}

internal fun computeOnboardingCatchUpContext(
    city: CityLocation,
    config: PrayerCalculationConfig,
    terms: IslamicTerms
): OnboardingCatchUpContext {
    val cityTz = PrayerTimeCalculator.getTimeZoneForCity(city)
    val nowCal = Calendar.getInstance(cityTz)
    val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
    val todayCalc = PrayerTimeCalculator.calculateDailyPrayers(city, nowCal, config)
    val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = cityTz }
    val friendlyFormatter = SimpleDateFormat("EEEE, d MMM", Locale.US).apply { timeZone = cityTz }

    val isPastMidnightBeforeFajr = nowMinutes < todayCalc.fajrMinutes
    if (isPastMidnightBeforeFajr) {
        val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayCalc = PrayerTimeCalculator.calculateDailyPrayers(city, yesterdayCal, config)
        val isYesterdayFriday = yesterdayCal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        val yesterdayIso = dateFormatter.format(yesterdayCal.time)
        val friendlyDate = friendlyFormatter.format(yesterdayCal.time)

        return OnboardingCatchUpContext(
            targetDateIso = yesterdayIso,
            isPastMidnightYesterdayMode = true,
            heading = "Log Yesterday's Prayers",
            subtitle = "It's past midnight before Fajr — record Fajr through Isha for $friendlyDate before the new day begins.",
            prayers = listOf(
                OnboardingCatchUpPrayerRow("FAJR", "Fajr", "الفجر", yesterdayCalc.fajrMinutes),
                OnboardingCatchUpPrayerRow(
                    "DHUHR",
                    if (isYesterdayFriday) terms.jumuah else terms.dhuhr,
                    if (isYesterdayFriday) "الجمعة" else "الظهر",
                    yesterdayCalc.dhuhrMinutes
                ),
                OnboardingCatchUpPrayerRow("ASR", "Asr", "العصر", yesterdayCalc.asrMinutes),
                OnboardingCatchUpPrayerRow("MAGHRIB", "Maghrib", "المغرب", yesterdayCalc.maghribMinutes),
                OnboardingCatchUpPrayerRow("ISHA", "Isha", "العشاء", yesterdayCalc.ishaMinutes)
            )
        )
    }

    val isTodayFriday = nowCal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
    val todayIso = dateFormatter.format(nowCal.time)
    val friendlyDate = friendlyFormatter.format(nowCal.time)
    val allToday = listOf(
        OnboardingCatchUpPrayerRow("FAJR", "Fajr", "الفجر", todayCalc.fajrMinutes),
        OnboardingCatchUpPrayerRow(
            "DHUHR",
            if (isTodayFriday) terms.jumuah else terms.dhuhr,
            if (isTodayFriday) "الجمعة" else "الظهر",
            todayCalc.dhuhrMinutes
        ),
        OnboardingCatchUpPrayerRow("ASR", "Asr", "العصر", todayCalc.asrMinutes),
        OnboardingCatchUpPrayerRow("MAGHRIB", "Maghrib", "المغرب", todayCalc.maghribMinutes),
        OnboardingCatchUpPrayerRow("ISHA", "Isha", "العشاء", todayCalc.ishaMinutes)
    )
    val passedToday = allToday.filter { it.pstMinutes <= nowMinutes }

    return OnboardingCatchUpContext(
        targetDateIso = todayIso,
        isPastMidnightYesterdayMode = false,
        heading = "Today's Prayers So Far",
        subtitle = "Mark any prayers that have already started on $friendlyDate as ${terms.jamaah}, Solo, Qaza, or Missed.",
        prayers = passedToday
    )
}

package com.creationers.noorprayer.ui.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.data.PrayerItemUiModel
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.HeroWaveBackdropCanvas
import com.creationers.noorprayer.ui.components.appleSpringClickable
import com.creationers.noorprayer.ui.theme.HeroCardStyle
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.arabicCalligraphyStyle
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.ui.theme.withTabularDigits
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.creationers.noorprayer.viewmodel.LiveCountdownUiState
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun HomeHeroSection(
    uiState: PrayerDashboardUiState,
    liveCountdownFlow: StateFlow<LiveCountdownUiState>? = null,
    featuredPrayer: PrayerItemUiModel?,
    featuredAdhan: String,
    featuredJamaah: String,
    featuredEnd: String,
    fallbackHeroProgressFraction: Float,
    isTightDisplay: Boolean,
    onEditJamaahClicked: (PrayerItemUiModel) -> Unit,
    onRequestMarkLateIsha: (PrayerItemUiModel) -> Unit
) {
    val colors = NoorTheme.colors

    AnimatedContent(
        targetState = uiState.heroCardStyle,
        transitionSpec = {
            fadeIn(tween(220)).togetherWith(fadeOut(tween(160)))
        },
        label = "prayer_hero_style_transition"
    ) { heroStyle ->
        val isUrgentHero = uiState.isUrgentEndOfWindow || uiState.isIshaMissedAfterMidnight
        val wavePrimaryTint = when {
            isUrgentHero -> colors.accentCoral
            uiState.isAllTodayPrayersCompleted -> colors.accentEmerald
            else -> colors.accentGold
        }
        val waveSecondaryTint = when {
            isUrgentHero -> colors.accentGold
            uiState.isAllTodayPrayersCompleted -> colors.accentGold
            else -> colors.accentEmerald
        }

        if (heroStyle == HeroCardStyle.WAVE_CARD) {
            Surface(
                color = colors.surfaceCard,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    0.5.dp,
                    if (isUrgentHero) colors.accentCoral.copy(alpha = 0.45f) else colors.hairlineStrong.copy(alpha = 0.7f)
                ),
                shadowElevation = if (colors.isDark) 0.dp else 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hero_current_prayer_card")
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    HeroWaveBackdropCanvas(
                        accentColor = wavePrimaryTint,
                        secondaryColor = waveSecondaryTint,
                        isDark = colors.isDark,
                        modifier = Modifier
                            .matchParentSize()
                            .testTag("hero_wave_backdrop_canvas")
                    )
                    PrayerHeroInnerContent(
                        uiState = uiState,
                        liveCountdownFlow = liveCountdownFlow,
                        featuredPrayer = featuredPrayer,
                        featuredAdhan = featuredAdhan,
                        featuredJamaah = featuredJamaah,
                        featuredEnd = featuredEnd,
                        fallbackHeroProgressFraction = fallbackHeroProgressFraction,
                        isTightDisplay = isTightDisplay,
                        onEditJamaahClicked = onEditJamaahClicked,
                        onRequestMarkLateIsha = onRequestMarkLateIsha,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isTightDisplay) 16.dp else 20.dp,
                                vertical = if (isTightDisplay) 16.dp else 20.dp
                            )
                    )
                }
            }
        } else {
            PrayerHeroInnerContent(
                uiState = uiState,
                liveCountdownFlow = liveCountdownFlow,
                featuredPrayer = featuredPrayer,
                featuredAdhan = featuredAdhan,
                featuredJamaah = featuredJamaah,
                featuredEnd = featuredEnd,
                fallbackHeroProgressFraction = fallbackHeroProgressFraction,
                isTightDisplay = isTightDisplay,
                onEditJamaahClicked = onEditJamaahClicked,
                onRequestMarkLateIsha = onRequestMarkLateIsha,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isTightDisplay) 4.dp else 8.dp, bottom = 2.dp)
                    .testTag("hero_current_prayer_card")
            )
        }
    }
}

@Composable
private fun PrayerHeroInnerContent(
    uiState: PrayerDashboardUiState,
    liveCountdownFlow: StateFlow<LiveCountdownUiState>?,
    featuredPrayer: PrayerItemUiModel?,
    featuredAdhan: String,
    featuredJamaah: String,
    featuredEnd: String,
    fallbackHeroProgressFraction: Float,
    isTightDisplay: Boolean,
    onEditJamaahClicked: (PrayerItemUiModel) -> Unit,
    onRequestMarkLateIsha: (PrayerItemUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorTheme.colors
    val liveCountdown = liveCountdownFlow?.collectAsStateWithLifecycle()?.value
    val isUrgentWindow = liveCountdown?.isUrgentEndOfWindow ?: uiState.isUrgentEndOfWindow
    val isJamaahPassed = liveCountdown?.isJamaahTimePassed ?: uiState.isJamaahTimePassed
    val heroBlinkItems = liveCountdown?.heroCountdownBlinkItems ?: uiState.heroCountdownBlinkItems
    val heroSubtitleText = liveCountdown?.heroCountdownSubtitleText ?: uiState.heroCountdownSubtitleText
    val heroProgressFraction = liveCountdown?.heroProgressFraction ?: fallbackHeroProgressFraction
    val progressLeftLabel = (liveCountdown?.progressLeftLabelText ?: uiState.progressLeftLabelText)
        .ifBlank { heroSubtitleText }
    val progressRightLabel = (liveCountdown?.progressRightLabelText ?: uiState.progressRightLabelText)
        .ifBlank { "${(heroProgressFraction.coerceIn(0f, 1f) * 100f).toInt()}%" }
    val heroLeftLabel = liveCountdown?.heroLeftTimeLabel ?: uiState.heroLeftTimeLabel
    val heroLeftValue = liveCountdown?.heroLeftTimeValue ?: uiState.heroLeftTimeValue

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (isTightDisplay) 12.dp else 16.dp)
    ) {
        // Eyebrow Status (Left) & Quiet Solar Marker (Right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isUrgentWindow || uiState.isIshaMissedAfterMidnight) {
                                colors.accentCoral
                            } else {
                                colors.accentGold
                            }
                        )
                )
                AutoSizeSingleLineText(
                    text = uiState.heroHeaderStatusLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = IbmPlexMonoFontFamily,
                        letterSpacing = 0.9.sp
                    ),
                    maxFontSize = if (isTightDisplay) 10.sp else 10.5.sp,
                    minFontSize = 8.sp,
                    color = if (isUrgentWindow || uiState.isIshaMissedAfterMidnight) {
                        colors.accentCoral
                    } else {
                        colors.accentGold
                    },
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            AutoSizeSingleLineText(
                text = uiState.heroSolarBadgeText,
                style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                maxFontSize = if (isTightDisplay) 10.sp else 10.5.sp,
                minFontSize = 8.5.sp,
                color = colors.inkTertiary
            )
        }

        // Oversized Swiss Display Prayer Title + Full Unclipped Arabic + Live Countdown
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = featuredPrayer?.nameEnglish ?: "Asr",
                    style = MaterialTheme.typography.displayLarge,
                    fontSize = if (isTightDisplay) 40.sp else 48.sp,
                    lineHeight = if (isTightDisplay) 44.sp else 52.sp,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = featuredPrayer?.nameArabic ?: "العصر",
                    style = arabicCalligraphyStyle(
                        fontSize = if (isTightDisplay) 23.sp else 27.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.accentGold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }

            // Screen 2 blinking countdown ONLY runs while waiting for the next prayer
            // (e.g., after marking current prayer prayed or in the gap before the next starts).
            val isWaitingForNextPrayer = !uiState.isFeaturedPrayerActiveWindow && !uiState.isIshaMissedAfterMidnight
            val shouldCycleHeroCountdown = isWaitingForNextPrayer && heroBlinkItems.size > 1
            var heroBlinkIndex by remember { mutableIntStateOf(0) }
            val haptics = LocalHapticFeedback.current

            LaunchedEffect(featuredPrayer?.id, shouldCycleHeroCountdown) {
                if (!shouldCycleHeroCountdown) {
                    heroBlinkIndex = 0
                    return@LaunchedEffect
                }
                while (true) {
                    delay(2800L)
                    heroBlinkIndex = (heroBlinkIndex + 1) % heroBlinkItems.size.coerceAtLeast(1)
                }
            }

            val subtitleColor = when {
                isUrgentWindow || uiState.isIshaMissedAfterMidnight -> colors.accentCoral
                isJamaahPassed -> colors.accentGold
                else -> colors.inkSecondary
            }

            if (shouldCycleHeroCountdown) {
                val safeStage = heroBlinkIndex % heroBlinkItems.size
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            heroBlinkIndex = (heroBlinkIndex + 1) % heroBlinkItems.size
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = safeStage,
                            transitionSpec = {
                                (slideInVertically(animationSpec = tween(220)) { h -> h / 2 } +
                                    fadeIn(animationSpec = tween(220)))
                                    .togetherWith(
                                        slideOutVertically(animationSpec = tween(160)) { h -> -h / 2 } +
                                            fadeOut(animationSpec = tween(160))
                                    )
                            },
                            label = "hero_upcoming_blink_slide"
                        ) { stageIdx ->
                            val phrase = heroBlinkItems[stageIdx % heroBlinkItems.size]
                            AutoSizeSingleLineText(
                                text = phrase,
                                style = MaterialTheme.typography.titleLarge.withTabularDigits(),
                                maxFontSize = if (isTightDisplay) 17.sp else 20.sp,
                                minFontSize = 12.5.sp,
                                color = if (stageIdx == 2) colors.accentGold else subtitleColor,
                                fontWeight = FontWeight.Normal,
                                modifier = Modifier.testTag("hero_countdown_status_text")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("hero_countdown_blink_dots")
                    ) {
                        repeat(heroBlinkItems.size) { dotIdx ->
                            Box(
                                modifier = Modifier
                                    .size(if (dotIdx == safeStage) 6.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (dotIdx == safeStage) colors.accentGold
                                        else colors.hairlineStrong
                                    )
                            )
                        }
                    }
                }
            } else {
                AutoSizeSingleLineText(
                    text = heroSubtitleText,
                    style = MaterialTheme.typography.titleLarge.withTabularDigits(),
                    maxFontSize = if (isTightDisplay) 17.sp else 20.sp,
                    minFontSize = 12.5.sp,
                    color = subtitleColor,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.testTag("hero_countdown_status_text")
                )
            }
        }

        // Screen 2 Progress Loading Bar with live time-left & percentage labels
        HomeHeroProgressLoadingBar(
            progressFraction = heroProgressFraction,
            timeLeftLabel = progressLeftLabel,
            percentLabel = progressRightLabel,
            isActiveWindow = uiState.isFeaturedPrayerActiveWindow,
            isUrgent = isUrgentWindow || uiState.isIshaMissedAfterMidnight,
            isTightDisplay = isTightDisplay
        )

        // Borderless 3-column Horological Schedule Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                AutoSizeSingleLineText(
                    text = heroLeftLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = IbmPlexMonoFontFamily,
                        letterSpacing = 0.7.sp
                    ),
                    maxFontSize = 9.5.sp,
                    minFontSize = 8.sp,
                    color = colors.inkTertiary
                )
                AutoSizeSingleLineText(
                    text = heroLeftValue.ifEmpty { featuredAdhan },
                    style = MaterialTheme.typography.titleMedium.asMonoPrecision(),
                    maxFontSize = if (isTightDisplay) 13.5.sp else 15.sp,
                    minFontSize = 11.sp,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.Medium
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .appleSpringClickable(shape = RoundedCornerShape(8.dp)) {
                        featuredPrayer?.let { onEditJamaahClicked(it) }
                    }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("hero_jamaah_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    AutoSizeSingleLineText(
                        text = uiState.terms.congregationUpper(featuredPrayer?.settingsKey == "JUMUAH"),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = IbmPlexMonoFontFamily,
                            letterSpacing = 0.7.sp
                        ),
                        maxFontSize = 9.5.sp,
                        minFontSize = 8.sp,
                        color = colors.accentGold
                    )
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit ${uiState.terms.jamaah} time",
                        tint = colors.accentGold,
                        modifier = Modifier.size(10.dp)
                    )
                }
                AutoSizeSingleLineText(
                    text = featuredJamaah,
                    style = MaterialTheme.typography.titleMedium.asMonoPrecision(),
                    maxFontSize = if (isTightDisplay) 13.5.sp else 15.sp,
                    minFontSize = 11.sp,
                    color = colors.accentGold,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                AutoSizeSingleLineText(
                    text = "ENDS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = IbmPlexMonoFontFamily,
                        letterSpacing = 0.7.sp
                    ),
                    maxFontSize = 9.5.sp,
                    minFontSize = 8.sp,
                    color = colors.inkTertiary
                )
                AutoSizeSingleLineText(
                    text = featuredEnd,
                    style = MaterialTheme.typography.titleMedium.asMonoPrecision(),
                    maxFontSize = if (isTightDisplay) 13.5.sp else 15.sp,
                    minFontSize = 11.sp,
                    color = colors.inkSecondary,
                    fontWeight = FontWeight.Normal
                )
            }
        }

        // Late-night unprayed Isha quick action (only shown when active)
        if (uiState.isIshaMissedAfterMidnight && featuredPrayer != null && !featuredPrayer.isPrayed) {
            Surface(
                color = colors.accentEmerald,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .appleSpringClickable(shape = RoundedCornerShape(10.dp)) {
                        onRequestMarkLateIsha(featuredPrayer)
                    }
                    .testTag("hero_mark_late_night_isha_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Mark Night Isha Prayed",
                        tint = colors.onAccentEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Mark Night Isha Prayed",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onAccentEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeroProgressLoadingBar(
    progressFraction: Float,
    timeLeftLabel: String,
    percentLabel: String,
    isActiveWindow: Boolean,
    isUrgent: Boolean,
    isTightDisplay: Boolean
) {
    val colors = NoorTheme.colors
    val targetFraction = progressFraction.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "home_hero_loading_progress"
    )

    val barColor = when {
        isUrgent -> colors.accentCoral
        isActiveWindow -> colors.accentEmerald
        else -> colors.accentGold
    }

    val infiniteTransition = rememberInfiniteTransition(label = "home_hero_loading_sheen")
    val sheenOffset by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "home_hero_sheen_offset"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutoSizeSingleLineText(
                text = timeLeftLabel,
                style = MaterialTheme.typography.labelSmall.withTabularDigits(),
                maxFontSize = if (isTightDisplay) 10.sp else 11.sp,
                minFontSize = 8.5.sp,
                color = if (isUrgent) colors.accentCoral else colors.inkSecondary,
                fontWeight = if (isUrgent) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("hero_progress_time_left_label")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = percentLabel,
                style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                fontSize = if (isTightDisplay) 10.sp else 10.5.sp,
                color = barColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("hero_progress_percent_label")
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(colors.segmentedTrack)
                .testTag("hero_progress_loading_bar")
        ) {
            val fillFrac = if (animatedProgress <= 0.001f) 0f else animatedProgress.coerceIn(0.02f, 1f)
            if (fillFrac > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fillFrac)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    barColor.copy(alpha = 0.72f),
                                    barColor
                                )
                            )
                        )
                ) {
                    // Subtle animated loading sheen along the filled progress segment
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sheenWidth = (size.width * 0.35f).coerceAtLeast(18.dp.toPx())
                        val centerX = size.width * sheenOffset
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.36f),
                                    Color.Transparent
                                ),
                                start = Offset(centerX - sheenWidth / 2f, 0f),
                                end = Offset(centerX + sheenWidth / 2f, 0f)
                            )
                        )
                    }
                }
            }
        }
    }
}


package com.creationers.noorprayer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import kotlin.math.abs
import kotlin.math.exp

/**
 * Color tokens matching the Five-Pillar Matrix launcher icon palette across OLED Dark and Apple White Light.
 */
data class NoorPillarPalette(
    val launchCanvas: Color,
    val iconTileBackground: Color,
    val inactiveBar: Color,
    val activeBar: Color,
    val prayerDots: List<Color>,
    val wordmarkInk: Color
)

object NoorPillarPalettes {
    val Dark = NoorPillarPalette(
        launchCanvas = Color(0xFF000000),
        iconTileBackground = Color(0xFF141414),
        inactiveBar = Color(0xFF3A3A3C),
        activeBar = Color(0xFFFFFFFF),
        prayerDots = listOf(
            Color(0xFF5AC8FA), // Fajr
            Color(0xFFFFD60A), // Dhuhr
            Color(0xFFFF9F0A), // Asr
            Color(0xFFFF453A), // Maghrib
            Color(0xFF8E7CFF)  // Isha
        ),
        wordmarkInk = Color(0xFF8E8E93)
    )

    val Light = NoorPillarPalette(
        launchCanvas = Color(0xFFF6F6F4),
        iconTileBackground = Color(0xFFF6F6F4),
        inactiveBar = Color(0xFFD1D1D6),
        activeBar = Color(0xFF111111),
        prayerDots = listOf(
            Color(0xFF38BDF8), // Fajr
            Color(0xFFEAB308), // Dhuhr
            Color(0xFFF97316), // Asr
            Color(0xFFEF4444), // Maghrib
            Color(0xFF7C3AED)  // Isha
        ),
        wordmarkInk = Color(0xFF6E6E73)
    )

    fun forTheme(isDarkTheme: Boolean): NoorPillarPalette = if (isDarkTheme) Dark else Light
}

/**
 * Theme-aware Five-Pillar Matrix Canvas animation matching the adaptive launcher icon geometry.
 *
 * Modes:
 * 1. Indeterminate wave (`activePrayerIndex == null && !settleToNeutral`):
 *    Continuous 1->5 wave loop for GPS resolution and live city search.
 * 2. Prayer-targeted intro (`activePrayerIndex in 0..4`):
 *    Single ~900ms sweep (`FastOutSlowInEasing`) that elevates and settles onto the active prayer's
 *    pillar + colored dot, then invokes [onIntroComplete].
 * 3. Neutral settle (`activePrayerIndex == null && settleToNeutral`):
 *    Single ~900ms sweep that resolves cleanly into five balanced neutral pillars with no colored
 *    dot (used between Sunrise and Dhuhr or when dynamic icon is disabled), then invokes [onIntroComplete].
 */
@Composable
fun NoorPillarLoader(
    activePrayerIndex: Int?,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    settleToNeutral: Boolean = false,
    playTriggerKey: Any = Unit,
    introDurationMillis: Int = 900,
    onIntroComplete: (() -> Unit)? = null
) {
    val palette = remember(isDarkTheme) { NoorPillarPalettes.forTheme(isDarkTheme) }
    val clampedTargetIndex = activePrayerIndex?.coerceIn(0, 4)
    val isIndeterminate = clampedTargetIndex == null && !settleToNeutral

    val loopPhase = if (isIndeterminate) {
        val infiniteTransition = rememberInfiniteTransition(label = "noor_pillar_wave_loop")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "noor_pillar_loop_phase"
        ).value
    } else {
        0f
    }

    val introProgress = remember(clampedTargetIndex, settleToNeutral, playTriggerKey) {
        Animatable(0f)
    }

    LaunchedEffect(clampedTargetIndex, settleToNeutral, playTriggerKey) {
        if (!isIndeterminate) {
            introProgress.snapTo(0f)
            introProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = introDurationMillis.coerceAtLeast(100),
                    easing = FastOutSlowInEasing
                )
            )
            onIntroComplete?.invoke()
        }
    }

    val accessibilityLabel = when {
        isIndeterminate -> "Loading"
        clampedTargetIndex != null -> {
            val names = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
            "Noor Prayer ${names[clampedTargetIndex]} active indicator"
        }
        else -> "Noor Prayer neutral five-pillar emblem"
    }

    Canvas(
        modifier = modifier
            .testTag("noor_pillar_loader")
            .semantics { contentDescription = accessibilityLabel }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Proportions calibrated to match the 108dp Five-Pillar adaptive icon safe zone (66dp artwork)
        val pillarCount = 5
        val horizontalSpan = w * 0.84f
        val barWidth = horizontalSpan / (pillarCount + (pillarCount - 1) * 0.514f)
        val barGap = barWidth * 0.514f
        val pitch = barWidth + barGap
        val startX = (w - horizontalSpan) / 2f

        val barHeight = (h * 0.54f).coerceAtMost(barWidth * 4.35f)
        val maxLift = barHeight * 0.14f
        val dotRadius = barWidth * 0.43f
        val dotGap = barWidth * 0.48f
        val baseTopY = (h - barHeight) / 2f + maxLift * 0.55f
        val cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)

        val t = introProgress.value

        for (i in 0 until pillarCount) {
            val x = startX + i * pitch
            val centerX = x + barWidth / 2f

            val liftFraction: Float
            val colorEmphasis: Float
            val dotAlpha: Float
            val dotScale: Float

            if (isIndeterminate) {
                // Smooth traveling Gaussian pulse sweeping 1 -> 5 continuously
                val waveCenter = -0.8f + loopPhase * 6.6f
                val dist = abs(i - waveCenter)
                val pulse = exp(-(dist * dist) / 0.72f)
                liftFraction = pulse.coerceIn(0f, 1f)
                colorEmphasis = (pulse * 0.92f).coerceIn(0f, 1f)
                dotAlpha = ((pulse - 0.35f) / 0.65f).coerceIn(0f, 1f)
                dotScale = 0.7f + 0.3f * dotAlpha
            } else if (clampedTargetIndex != null) {
                // Single smooth sweep across bars 0..4 settling onto clampedTargetIndex
                val sweepPos = -0.6f + t * (clampedTargetIndex + 1.4f).coerceAtLeast(4.6f)
                val dist = abs(i - sweepPos)
                val sweepPulse = exp(-(dist * dist) / 0.85f) * (1f - ((t - 0.65f) / 0.35f).coerceIn(0f, 1f))

                if (i == clampedTargetIndex) {
                    val settleStart = (clampedTargetIndex * 0.08f + 0.18f).coerceAtMost(0.55f)
                    val settleLocal = ((t - settleStart) / (1f - settleStart)).coerceIn(0f, 1f)
                    liftFraction = maxOf(sweepPulse * 0.8f, settleLocal)
                    colorEmphasis = maxOf(sweepPulse * 0.85f, settleLocal)
                    val dotLocal = ((t - (settleStart + 0.18f)) / (1f - (settleStart + 0.18f)).coerceAtLeast(0.15f))
                        .coerceIn(0f, 1f)
                    dotAlpha = dotLocal
                    dotScale = 0.45f + 0.55f * dotLocal
                } else {
                    liftFraction = (sweepPulse * 0.72f).coerceIn(0f, 1f)
                    colorEmphasis = (sweepPulse * 0.65f).coerceIn(0f, 1f)
                    dotAlpha = 0f
                    dotScale = 0f
                }
            } else {
                // Neutral Sunrise->Dhuhr settle: gentle 1->5 sweep resolving into 5 balanced neutral pillars, no dot
                val sweepPos = -0.5f + t * 5.8f
                val dist = abs(i - sweepPos)
                val sweepPulse = exp(-(dist * dist) / 0.85f) * (1f - ((t - 0.65f) / 0.35f).coerceIn(0f, 1f))
                val neutralReveal = ((t - (i * 0.09f + 0.15f)) / 0.42f).coerceIn(0f, 1f)
                liftFraction = (sweepPulse * 0.65f).coerceIn(0f, 1f)
                colorEmphasis = maxOf(sweepPulse * 0.7f, neutralReveal)
                dotAlpha = 0f
                dotScale = 0f
            }

            val barTopY = baseTopY - (liftFraction * maxLift)
            val barColor = lerp(palette.inactiveBar, palette.activeBar, colorEmphasis)

            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, barTopY),
                size = Size(barWidth, barHeight),
                cornerRadius = cornerRadius
            )

            if (dotAlpha > 0.01f) {
                val dotCenterY = barTopY - dotGap - dotRadius
                drawCircle(
                    color = palette.prayerDots[i].copy(alpha = dotAlpha),
                    radius = dotRadius * dotScale,
                    center = Offset(centerX, dotCenterY)
                )
            }
        }
    }
}

/**
 * Full-screen theme-matched cold-start launch overlay running the Five-Pillar Matrix settle animation
 * while initial Room/DataStore & prayer schedule load, then crossfading cleanly into the app.
 */
@Composable
fun NoorLaunchOverlay(
    visible: Boolean,
    isDataReady: Boolean,
    activePrayerIndex: Int?,
    isDarkTheme: Boolean,
    onIntroComplete: () -> Unit,
    modifier: Modifier = Modifier,
    replayKey: Any = Unit,
    subtitle: String? = null,
    onTapDismiss: (() -> Unit)? = null
) {
    val palette = remember(isDarkTheme) { NoorPillarPalettes.forTheme(isDarkTheme) }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = 250)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.launchCanvas)
                .then(
                    if (onTapDismiss != null) {
                        Modifier.clickable(onClick = onTapDismiss)
                    } else {
                        Modifier
                    }
                )
                .testTag("noor_launch_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                NoorPillarLoader(
                    activePrayerIndex = if (isDataReady) activePrayerIndex else null,
                    isDarkTheme = isDarkTheme,
                    settleToNeutral = isDataReady && activePrayerIndex == null,
                    playTriggerKey = Pair(isDataReady, replayKey),
                    introDurationMillis = 900,
                    onIntroComplete = {
                        if (isDataReady) {
                            onIntroComplete()
                        }
                    },
                    modifier = Modifier.size(116.dp)
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "NOOR PRAYER",
                        fontFamily = IbmPlexMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        letterSpacing = 2.6.sp,
                        color = palette.wordmarkInk
                    )

                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle.uppercase(),
                            fontFamily = IbmPlexMonoFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 9.5.sp,
                            letterSpacing = 1.6.sp,
                            color = palette.wordmarkInk.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Adaptive squircle preview tile used inside Settings -> Appearance to showcase the active
 * Five-Pillar icon variant and replay the launch animation on demand.
 */
@Composable
fun NoorFivePillarIconTile(
    activePrayerIndex: Int?,
    isDarkTheme: Boolean,
    dynamicEnabled: Boolean,
    replayTrigger: Int,
    modifier: Modifier = Modifier,
    tileSize: Dp = 56.dp
) {
    val palette = remember(isDarkTheme) { NoorPillarPalettes.forTheme(isDarkTheme) }
    val effectiveIndex = if (dynamicEnabled) activePrayerIndex else null
    val borderColor = if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.09f)

    Box(
        modifier = modifier
            .size(tileSize)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.iconTileBackground)
            .border(0.75.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(6.dp)
            .testTag("settings_icon_preview_tile"),
        contentAlignment = Alignment.Center
    ) {
        NoorPillarLoader(
            activePrayerIndex = effectiveIndex,
            isDarkTheme = isDarkTheme,
            settleToNeutral = effectiveIndex == null,
            playTriggerKey = Pair(replayTrigger, Pair(effectiveIndex, isDarkTheme)),
            introDurationMillis = 780,
            modifier = Modifier.fillMaxSize()
        )
    }
}

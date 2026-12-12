package com.creationers.noorprayer.ui.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.domain.PrayerIconSlot
import com.creationers.noorprayer.domain.TerminologyMode
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AppleSegmentedControl
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.NoorFivePillarIconTile
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.NoorPillarPalettes
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.SwissSectionLabel
import com.creationers.noorprayer.ui.theme.AppThemeMode
import com.creationers.noorprayer.ui.theme.DisplayScaleMode
import com.creationers.noorprayer.ui.theme.HeroCardStyle
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import java.util.Locale

private val THEME_MODE_OPTIONS = listOf(
    AppThemeMode.SYSTEM_AUTO to "Auto",
    AppThemeMode.APPLE_WHITE_LIGHT to "Apple White",
    AppThemeMode.APPLE_OLED_DARK to "OLED Dark"
)

private val HERO_STYLE_OPTIONS = listOf(
    HeroCardStyle.WAVE_CARD to "Wave Card",
    HeroCardStyle.MINIMAL_EDITORIAL to "Minimal"
)

private val DISPLAY_SCALE_OPTIONS = listOf(
    DisplayScaleMode.ADAPTIVE_CAPPED to "Adaptive",
    DisplayScaleMode.FIXED_SCALE to "Fixed Scale"
)

private val TERMINOLOGY_MODE_OPTIONS = listOf(
    TerminologyMode.AUTO to "Auto",
    TerminologyMode.INTERNATIONAL to "International",
    TerminologyMode.SOUTH_ASIAN to "South Asian"
)

private val PREVIEW_SLOT_ROWS = listOf(
    listOf(PrayerIconSlot.FAJR, PrayerIconSlot.DHUHR, PrayerIconSlot.ASR),
    listOf(PrayerIconSlot.MAGHRIB, PrayerIconSlot.ISHA, PrayerIconSlot.DEFAULT)
)

@Composable
internal fun SettingsAppearanceSection(
    uiState: PrayerDashboardUiState,
    onUpdateThemeMode: (AppThemeMode) -> Unit,
    onUpdateHeroCardStyle: (HeroCardStyle) -> Unit,
    onUpdateDisplayScaleMode: (DisplayScaleMode) -> Unit,
    onUpdateTerminologyMode: (TerminologyMode) -> Unit,
    onUpdateDynamicLauncherIconEnabled: (Boolean) -> Unit,
    onReplayFullScreenLaunch: (Int?, Boolean) -> Unit
) {
    val colors = NoorTheme.colors
    val terms = uiState.terms
    var iconPreviewReplayCount by remember { mutableIntStateOf(0) }
    var manualPreviewSlot by remember { mutableStateOf<PrayerIconSlot?>(null) }
    val activePreviewSlot = manualPreviewSlot ?: uiState.activeIconPrayerSlot
    var manualPreviewDark by remember { mutableStateOf<Boolean?>(null) }
    val previewDarkTheme = manualPreviewDark ?: NoorTheme.isDark

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwissSectionLabel(title = "Appearance")
        SwissInsetGroup(modifier = Modifier.testTag("settings_appearance_card")) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppleSegmentedControl(
                    options = THEME_MODE_OPTIONS,
                    selected = uiState.themeMode,
                    onSelect = onUpdateThemeMode,
                    optionTagPrefix = "theme_mode_option",
                    modifier = Modifier.testTag("settings_theme_segmented_control")
                )
                Text(
                    text = "Follows system appearance or locks to warm light or true OLED black.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }

            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Prayer Hero Style",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.Medium
                )
                AppleSegmentedControl(
                    options = HERO_STYLE_OPTIONS,
                    selected = uiState.heroCardStyle,
                    onSelect = onUpdateHeroCardStyle,
                    optionTagPrefix = "hero_style_option",
                    modifier = Modifier.testTag("settings_hero_style_segmented_control")
                )
                Text(
                    text = "Framed card with calm animated solar waves or borderless editorial typography.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }

            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Display & Font Scale",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.Medium
                )
                AppleSegmentedControl(
                    options = DISPLAY_SCALE_OPTIONS,
                    selected = uiState.displayScaleMode,
                    onSelect = onUpdateDisplayScaleMode,
                    optionTagPrefix = "display_scale_option",
                    modifier = Modifier.testTag("settings_display_scale_segmented_control")
                )
                Text(
                    text = "Adaptive caps extreme system scaling cleanly; Fixed Scale locks app typography to 100% ignoring system zoom.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }

            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Regional Terminology",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.Medium
                )
                AppleSegmentedControl(
                    options = TERMINOLOGY_MODE_OPTIONS,
                    selected = uiState.terminologyMode,
                    onSelect = onUpdateTerminologyMode,
                    optionTagPrefix = "terminology_mode_option",
                    modifier = Modifier.testTag("settings_terminology_segmented_control")
                )
                Text(
                    text = "Active: ${terms.adhan} · ${terms.jamaah} · ${terms.dhuhr} · ${terms.jumuah} · ${terms.athkaar}. Auto adapts for Pakistan, India & Bangladesh timezones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }

            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // Enhanced Five-Pillar Preview Studio
            val previewPalette = remember(previewDarkTheme) {
                NoorPillarPalettes.forTheme(previewDarkTheme)
            }
            val isViewingLiveSlot = activePreviewSlot == uiState.activeIconPrayerSlot

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Dynamic Prayer Icon",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (uiState.dynamicLauncherIconEnabled) {
                                val liveSlotLabel = if (uiState.activeIconPrayerSlot == PrayerIconSlot.DEFAULT) {
                                    "Neutral (Sunrise–${terms.dhuhr})"
                                } else {
                                    "${terms.slotDisplayName(uiState.activeIconPrayerSlot)} live"
                                }
                                "$liveSlotLabel · Switches on alarms & app exit"
                            } else {
                                "Static neutral Five-Pillar icon"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Switch(
                        checked = uiState.dynamicLauncherIconEnabled,
                        onCheckedChange = onUpdateDynamicLauncherIconEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.accentGold,
                            uncheckedThumbColor = colors.inkTertiary,
                            uncheckedTrackColor = colors.segmentedTrack,
                            uncheckedBorderColor = colors.hairlineStrong
                        ),
                        modifier = Modifier.testTag("settings_dynamic_icon_toggle")
                    )
                }

                // Enlarged Preview Stage + Local Light/Dark Preview Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.canvasElevated)
                        .border(0.5.dp, colors.hairline, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NoorFivePillarIconTile(
                        activePrayerIndex = activePreviewSlot.pillarIndex,
                        isDarkTheme = previewDarkTheme,
                        dynamicEnabled = true,
                        replayTrigger = iconPreviewReplayCount,
                        tileSize = 72.dp,
                        modifier = Modifier.clickable { iconPreviewReplayCount += 1 }
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            val slotDotColor = activePreviewSlot.pillarIndex?.let { idx ->
                                previewPalette.prayerDots[idx]
                            }
                            if (slotDotColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(slotDotColor)
                                )
                            }
                            AutoSizeSingleLineText(
                                text = terms.slotDisplayName(activePreviewSlot),
                                style = MaterialTheme.typography.titleSmall,
                                maxFontSize = 15.sp,
                                minFontSize = 12.sp,
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (isViewingLiveSlot) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(colors.accentEmerald.copy(alpha = 0.14f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "LIVE",
                                        style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.accentEmerald
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Preview Mode · ${if (previewDarkTheme) "OLED Dark" else "Apple White"}",
                            style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                            color = colors.inkTertiary
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.segmentedTrack)
                                .padding(2.5.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            val lightSelected = !previewDarkTheme
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (lightSelected) colors.segmentedThumb else Color.Transparent)
                                    .clickable {
                                        manualPreviewDark = false
                                        iconPreviewReplayCount += 1
                                    }
                                    .padding(vertical = 5.dp, horizontal = 6.dp)
                                    .testTag("settings_preview_theme_light"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = NoorIcons.LightMode,
                                    contentDescription = "Preview in Light mode",
                                    tint = if (lightSelected) colors.accentGold else colors.inkSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Light",
                                    style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                    fontSize = 10.5.sp,
                                    fontWeight = if (lightSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (lightSelected) colors.inkPrimary else colors.inkSecondary
                                )
                            }

                            val darkSelected = previewDarkTheme
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (darkSelected) colors.segmentedThumb else Color.Transparent)
                                    .clickable {
                                        manualPreviewDark = true
                                        iconPreviewReplayCount += 1
                                    }
                                    .padding(vertical = 5.dp, horizontal = 6.dp)
                                    .testTag("settings_preview_theme_dark"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = NoorIcons.DarkMode,
                                    contentDescription = "Preview in Dark mode",
                                    tint = if (darkSelected) colors.accentGold else colors.inkSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Dark",
                                    style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                    fontSize = 10.5.sp,
                                    fontWeight = if (darkSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (darkSelected) colors.inkPrimary else colors.inkSecondary
                                )
                            }
                        }
                    }
                }

                // 6 Interactive Prayer & Neutral Slot Pills (2 crisp rows of 3)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PREVIEW_SLOT_ROWS.forEach { rowSlots ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowSlots.forEach { slot ->
                                val isSelected = activePreviewSlot == slot
                                val isLive = uiState.activeIconPrayerSlot == slot
                                val dotColor = slot.pillarIndex?.let { previewPalette.prayerDots[it] }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            if (isSelected) colors.segmentedThumb else colors.segmentedTrack.copy(alpha = 0.72f)
                                        )
                                        .border(
                                            width = if (isSelected) 0.9.dp else 0.5.dp,
                                            color = if (isSelected) {
                                                dotColor?.copy(alpha = 0.7f) ?: colors.hairlineStrong
                                            } else {
                                                colors.hairline
                                            },
                                            shape = RoundedCornerShape(9.dp)
                                        )
                                        .clickable {
                                            manualPreviewSlot = slot
                                            iconPreviewReplayCount += 1
                                        }
                                        .padding(horizontal = 8.dp)
                                        .testTag("settings_preview_slot_${slot.name.lowercase(Locale.US)}"),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (dotColor != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .border(1.dp, colors.inkTertiary, CircleShape)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(5.dp))
                                    AutoSizeSingleLineText(
                                        text = terms.slotDisplayName(slot),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxFontSize = 11.5.sp,
                                        minFontSize = 9.sp,
                                        color = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                                        fontWeight = if (isSelected || isLive) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }

                // Dual Replay Controls: Inline Tile Replay + Full-Screen Launch Overlay Replay
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { iconPreviewReplayCount += 1 },
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(0.5.dp, colors.hairlineStrong),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("settings_preview_pillar_animation_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Replay Five-Pillar icon tile animation",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        AutoSizeSingleLineText(
                            text = "Replay Tile",
                            style = MaterialTheme.typography.labelMedium,
                            maxFontSize = 12.sp,
                            minFontSize = 9.5.sp,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Button(
                        onClick = {
                            onReplayFullScreenLaunch(
                                activePreviewSlot.pillarIndex,
                                previewDarkTheme
                            )
                        },
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.inkPrimary,
                            contentColor = colors.surfaceCard
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(38.dp)
                            .testTag("settings_preview_fullscreen_launch_button")
                    ) {
                        Icon(
                            imageVector = NoorIcons.Fullscreen,
                            contentDescription = "Replay full-screen cold-start launch animation",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        AutoSizeSingleLineText(
                            text = "Full-Screen Launch",
                            style = MaterialTheme.typography.labelMedium,
                            maxFontSize = 12.sp,
                            minFontSize = 9.5.sp,
                            color = colors.surfaceCard,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

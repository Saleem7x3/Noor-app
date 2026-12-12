package com.creationers.noorprayer.ui.feature.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.NoorPillarLoader
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.SwissSectionLabel
import com.creationers.noorprayer.ui.theme.IbmPlexMonoFontFamily
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import java.util.Locale

@Composable
internal fun OnboardingLocationStep(
    uiState: PrayerDashboardUiState,
    gpsStatusNote: String?,
    onTriggerGps: () -> Unit,
    onSelectCity: (CityLocation) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onAddCustomLocation: (String, String, Double, Double) -> Unit,
    onRestoreBackupClick: () -> Unit = {},
    isBackupBusy: Boolean = false
) {
    val colors = NoorTheme.colors
    var showCustomCoords by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customCountry by remember { mutableStateOf("") }
    var customLat by remember { mutableStateOf("") }
    var customLon by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf<String?>(null) }

    OnboardingStepHeader(
        title = "Choose Your Location",
        arabicLabel = "الموقع",
        subtitle = "Accurate solar prayer times depend on your exact coordinates. Use live GPS or pick any city worldwide."
    )

    // Returning-user Offline JSON Restore Card
    SwissInsetGroup(
        borderColor = colors.accentGold.copy(alpha = 0.5f),
        modifier = Modifier.testTag("onboarding_restore_backup_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "MIGRATING FROM AN EARLIER NOOR BUILD?",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = IbmPlexMonoFontFamily,
                        letterSpacing = 0.9.sp
                    ),
                    color = colors.accentGold,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Restore your JSON backup to keep your prayer history, streaks, Jama'ah schedules, and preferences — setup is skipped automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
            OutlinedButton(
                onClick = onRestoreBackupClick,
                enabled = !isBackupBusy,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.75.dp, colors.accentGold),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("onboarding_restore_backup_button")
            ) {
                Icon(
                    imageVector = NoorIcons.RestartAlt,
                    contentDescription = null,
                    tint = colors.accentGold,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                AutoSizeSingleLineText(
                    text = "Restore Backup",
                    style = MaterialTheme.typography.labelLarge,
                    maxFontSize = 13.5.sp,
                    minFontSize = 11.sp,
                    color = colors.accentGold,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    // Selected Location Status Card
    SwissInsetGroup(
        borderColor = colors.accentGold.copy(alpha = 0.45f),
        modifier = Modifier.testTag("onboarding_selected_location_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "ACTIVE LOCATION",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = IbmPlexMonoFontFamily,
                        letterSpacing = 0.9.sp
                    ),
                    color = colors.accentGold
                )
                Text(
                    text = uiState.selectedCity.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${uiState.selectedCity.country} · ${
                        String.format(Locale.US, "%.3f°, %.3f°", uiState.selectedCity.latitude, uiState.selectedCity.longitude)
                    }",
                    style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                    color = colors.inkSecondary
                )
            }
            Icon(
                imageVector = if (uiState.selectedCity.isGpsSimulated) NoorIcons.GpsFixed else Icons.Rounded.LocationOn,
                contentDescription = "Selected location",
                tint = colors.accentGold,
                modifier = Modifier.size(22.dp)
            )
        }
    }

    // Option 1: Live GPS
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwissSectionLabel(title = "Automatic GPS")
        SwissInsetGroup {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Use your phone's GPS to detect your exact town and coordinates. If Location is off, you'll be taken straight to Location Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )

                Button(
                    onClick = onTriggerGps,
                    enabled = !uiState.isResolvingGps,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentGold,
                        contentColor = colors.onAccentGold
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("onboarding_use_gps_button")
                ) {
                    if (uiState.isResolvingGps) {
                        NoorPillarLoader(
                            activePrayerIndex = null,
                            isDarkTheme = !NoorTheme.isDark,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Detecting GPS Location...",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Icon(
                            imageVector = NoorIcons.GpsFixed,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoSizeSingleLineText(
                            text = "Use Live GPS Location",
                            style = MaterialTheme.typography.labelLarge,
                            maxFontSize = 14.sp,
                            minFontSize = 11.5.sp,
                            color = colors.onAccentGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (!gpsStatusNote.isNullOrBlank()) {
                    Text(
                        text = gpsStatusNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentGold
                    )
                }
            }
        }
    }

    // Option 2: Manual City Search
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwissSectionLabel(
            title = "Or Select Manually",
            trailingText = "${uiState.sqliteFallbackCityCount} CITIES"
        )

        OutlinedTextField(
            value = uiState.locationSearchQuery,
            onValueChange = onSearchQueryChanged,
            placeholder = {
                Text(
                    text = "Search any city, town, or village...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkTertiary
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search city",
                    tint = colors.inkTertiary
                )
            },
            trailingIcon = {
                if (uiState.isSearchingLocations) {
                    NoorPillarLoader(
                        activePrayerIndex = null,
                        isDarkTheme = NoorTheme.isDark,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.accentGold,
                unfocusedBorderColor = colors.hairlineStrong,
                focusedContainerColor = colors.surfaceCard,
                unfocusedContainerColor = colors.surfaceCard,
                focusedTextColor = colors.inkPrimary,
                unfocusedTextColor = colors.inkPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_city_search_input")
        )

        val visibleResults = remember(uiState.locationSearchResults, uiState.selectedCity) {
            uiState.locationSearchResults.take(10)
        }

        if (visibleResults.isNotEmpty()) {
            SwissInsetGroup {
                visibleResults.forEachIndexed { idx, city ->
                    key(city.id) {
                        val isSelected = city.id == uiState.selectedCity.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCity(city) }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("onboarding_city_item_${city.id}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = city.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) colors.accentGold else colors.inkPrimary,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                                Text(
                                    text = city.country,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected city",
                                    tint = colors.accentGold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < visibleResults.lastIndex) {
                            AppleHairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }
        }

        // Custom coordinates toggle
        Text(
            text = if (showCustomCoords) "Hide custom coordinates" else "+ Enter custom latitude & longitude",
            style = MaterialTheme.typography.labelLarge,
            color = colors.accentGold,
            modifier = Modifier
                .clickable { showCustomCoords = !showCustomCoords }
                .padding(vertical = 4.dp)
                .testTag("onboarding_toggle_custom_coords")
        )

        AnimatedVisibility(visible = showCustomCoords) {
            SwissInsetGroup {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it; customError = null },
                        label = { Text("Town / City Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customCountry,
                        onValueChange = { customCountry = it },
                        label = { Text("Country / Region") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = customLat,
                            onValueChange = { customLat = it; customError = null },
                            label = { Text("Latitude") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customLon,
                            onValueChange = { customLon = it; customError = null },
                            label = { Text("Longitude") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (customError != null) {
                        Text(
                            text = customError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.accentCoral
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val latVal = customLat.trim().toDoubleOrNull()
                            val lonVal = customLon.trim().toDoubleOrNull()
                            if (customName.isBlank() || latVal == null || lonVal == null || latVal !in -65.0..65.0 || lonVal !in -180.0..180.0) {
                                customError = "Enter a valid town name, latitude (-65 to 65), and longitude (-180 to 180)."
                            } else {
                                onAddCustomLocation(customName, customCountry, latVal, lonVal)
                                showCustomCoords = false
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.5.dp, colors.accentGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Custom Coordinates", color = colors.accentGold)
                    }
                }
            }
        }
    }
}

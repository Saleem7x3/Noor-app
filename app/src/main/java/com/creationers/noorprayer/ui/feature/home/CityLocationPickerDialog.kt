package com.creationers.noorprayer.ui.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.ui.components.AppleHairlineDivider
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.NoorPillarLoader
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState
import java.util.Locale

private val QUICK_SEARCH_PLACES = listOf(
    "Abu Dhabi", "Cairo", "Doha", "Dubai", "Istanbul", "Kuala Lumpur", "London", "Madinah", "Makkah"
)

@Composable
internal fun LocationSearchModalDialog(
    uiState: PrayerDashboardUiState,
    onDismiss: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onSelectLocation: (CityLocation) -> Unit,
    onAddCustomLocation: (String, String, Double, Double) -> Unit,
    onUseLiveGps: () -> Unit
) {
    val colors = NoorTheme.colors
    var showCustomCoordEntry by remember { mutableStateOf(false) }
    var customTownName by remember { mutableStateOf("") }
    var customRegion by remember { mutableStateOf("") }
    var customLat by remember { mutableStateOf("21.4225") }
    var customLon by remember { mutableStateOf("39.8262") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp)
                .testTag("location_search_modal"),
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceCard,
            border = BorderStroke(0.5.dp, colors.hairline),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            text = uiState.selectedCity.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${uiState.selectedCity.country} · ${String.format(Locale.US, "%.3f", uiState.selectedCity.latitude)}°, ${String.format(Locale.US, "%.3f", uiState.selectedCity.longitude)}°",
                            style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                            color = colors.accentGold
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close location search",
                            tint = colors.inkTertiary
                        )
                    }
                }

                OutlinedTextField(
                    value = uiState.locationSearchQuery,
                    onValueChange = onQueryChanged,
                    placeholder = {
                        Text(
                            text = "Search city or neighborhood...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkTertiary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.inkTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (uiState.isSearchingLocations) {
                            NoorPillarLoader(
                                activePrayerIndex = null,
                                isDarkTheme = NoorTheme.isDark,
                                modifier = Modifier.size(22.dp)
                            )
                        } else if (uiState.locationSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onQueryChanged("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.inkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.inkPrimary,
                        unfocusedBorderColor = colors.hairline,
                        focusedTextColor = colors.inkPrimary,
                        unfocusedTextColor = colors.inkPrimary,
                        focusedContainerColor = colors.canvas,
                        unfocusedContainerColor = colors.canvas
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("location_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QUICK_SEARCH_PLACES.forEach { place ->
                        Text(
                            text = place,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onQueryChanged(place) }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onUseLiveGps,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.inkPrimary,
                            contentColor = colors.surfaceCard
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(NoorIcons.GpsFixed, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        AutoSizeSingleLineText(
                            text = "Use Live GPS",
                            style = MaterialTheme.typography.labelLarge,
                            maxFontSize = 13.sp,
                            minFontSize = 10.sp,
                            color = colors.surfaceCard
                        )
                    }

                    OutlinedButton(
                        onClick = { showCustomCoordEntry = !showCustomCoordEntry },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.5.dp, colors.hairlineStrong),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        AutoSizeSingleLineText(
                            text = if (showCustomCoordEntry) "Hide Custom" else "Coordinates",
                            style = MaterialTheme.typography.labelLarge,
                            maxFontSize = 13.sp,
                            minFontSize = 10.sp,
                            color = colors.inkPrimary
                        )
                    }
                }

                if (showCustomCoordEntry) {
                    SwissInsetGroup(containerColor = colors.canvas, cornerRadius = 12.dp) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = customTownName,
                                    onValueChange = { customTownName = it },
                                    label = { Text("Town / Area") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = customRegion,
                                    onValueChange = { customRegion = it },
                                    label = { Text("Country") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = customLat,
                                    onValueChange = { customLat = it },
                                    label = { Text("Latitude") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = customLon,
                                    onValueChange = { customLon = it },
                                    label = { Text("Longitude") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = {
                                    val lat = customLat.toDoubleOrNull() ?: 21.4225
                                    val lon = customLon.toDoubleOrNull() ?: 39.8262
                                    val name = customTownName.ifBlank { "Custom Town" }
                                    onAddCustomLocation(name, customRegion, lat, lon)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accentGold,
                                    contentColor = colors.onAccentGold
                                )
                            ) {
                                Text("Save & Select", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                AppleHairlineDivider()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    itemsIndexed(uiState.locationSearchResults, key = { _, it -> it.id }) { idx, city ->
                        val isSelected = city.id == uiState.selectedCity.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectLocation(city) }
                                .padding(vertical = 11.dp, horizontal = 4.dp)
                                .testTag("city_option_${city.id}"),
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
                                    text = "${city.country} · ${String.format(Locale.US, "%.2f", city.latitude)}°, ${String.format(Locale.US, "%.2f", city.longitude)}°",
                                    style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                                    color = colors.inkTertiary,
                                    maxLines = 2
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = colors.accentGold,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        if (idx < uiState.locationSearchResults.lastIndex) {
                            AppleHairlineDivider()
                        }
                    }
                }
            }
        }
    }
}

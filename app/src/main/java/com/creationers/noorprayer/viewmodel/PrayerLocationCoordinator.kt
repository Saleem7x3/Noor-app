package com.creationers.noorprayer.viewmodel

import com.creationers.noorprayer.data.PrayerAlarmDataStore
import com.creationers.noorprayer.data.PrayerRepository
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.LocationResolutionManager
import com.creationers.noorprayer.domain.LocationResolutionResult
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.domain.PrayerTimeCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Encapsulates city selection, worldwide location search, custom coordinates, and GPS/SQLite
 * fallback flows so [PrayerHabitViewModel] stays compact and readable.
 */
internal class PrayerLocationCoordinator(
    private val scope: CoroutineScope,
    private val repository: PrayerRepository,
    private val alarmDataStore: PrayerAlarmDataStore,
    private val locationManager: LocationResolutionManager,
    defaultCity: CityLocation,
    private val getCalcConfig: () -> PrayerCalculationConfig,
    private val getAvailableCities: () -> List<CityLocation>,
    private val onCityActivated: (CityLocation) -> Unit,
    private val onBannerMessage: (String) -> Unit
) {
    private val _selectedCity = MutableStateFlow(defaultCity)
    val selectedCity: StateFlow<CityLocation> = _selectedCity.asStateFlow()

    private val _locationSourceStatus = MutableStateFlow("${defaultCity.name} • MWL")
    val locationSourceStatus: StateFlow<String> = _locationSourceStatus.asStateFlow()

    private val _locationSearchQuery = MutableStateFlow("")
    val locationSearchQuery: StateFlow<String> = _locationSearchQuery.asStateFlow()

    private val _locationSearchResults = MutableStateFlow<List<CityLocation>>(PrayerTimeCalculator.PredefinedCities)
    val locationSearchResults: StateFlow<List<CityLocation>> = _locationSearchResults.asStateFlow()

    private val _isSearchingLocations = MutableStateFlow(false)
    val isSearchingLocations: StateFlow<Boolean> = _isSearchingLocations.asStateFlow()

    private val _isResolvingGps = MutableStateFlow(false)
    val isResolvingGps: StateFlow<Boolean> = _isResolvingGps.asStateFlow()

    private var searchJob: Job? = null
    private var gpsJob: Job? = null

    @Volatile
    private var pendingGpsAfterLocationSettings: Boolean = false

    fun applyInitialCity(city: CityLocation, isGps: Boolean, methodShortCode: String) {
        _selectedCity.value = city
        _locationSourceStatus.value = if (isGps) "GPS • ${city.name}" else "${city.name} • $methodShortCode"
    }

    fun updateStatusForMethodChange(methodShortCode: String) {
        if (!_locationSourceStatus.value.startsWith("GPS")) {
            _locationSourceStatus.value = "${_selectedCity.value.name} • $methodShortCode"
        }
    }

    fun isDeviceLocationEnabled(): Boolean = locationManager.isDeviceLocationEnabled()

    fun markPendingGpsAfterLocationSettings() {
        pendingGpsAfterLocationSettings = true
    }

    fun consumePendingGpsIfEnabled(): Boolean {
        if (pendingGpsAfterLocationSettings && locationManager.isDeviceLocationEnabled()) {
            pendingGpsAfterLocationSettings = false
            requestGpsOrSqliteFallback()
            return true
        }
        return false
    }

    fun updateLocationSearchQuery(query: String) {
        _locationSearchQuery.value = query
        searchJob?.cancel()
        val localList = getAvailableCities()
        if (query.isBlank()) {
            _locationSearchResults.value = localList
            _isSearchingLocations.value = false
            return
        }
        val qLower = query.trim().lowercase(Locale.US)
        _locationSearchResults.value = localList.filter { "${it.name} ${it.country}".lowercase(Locale.US).contains(qLower) }
        searchJob = scope.launch {
            _isSearchingLocations.value = true
            delay(280L)
            _locationSearchResults.value = locationManager.searchLocationsWorldwide(query, localList)
            _isSearchingLocations.value = false
        }
    }

    fun selectCity(city: CityLocation) {
        gpsJob?.cancel()
        _isResolvingGps.value = false
        _selectedCity.value = city
        _locationSourceStatus.value = "${city.name} • ${getCalcConfig().method.shortCode}"
        _locationSearchQuery.value = ""
        onCityActivated(city)
        scope.launch {
            repository.updateSelectedLocation(city, isGps = false)
            alarmDataStore.saveSelectedCitySnapshot(city, isGps = false)
            onBannerMessage(
                "Location updated: ${city.name} (${String.format(Locale.US, "%.2f", city.latitude)}°, ${String.format(Locale.US, "%.2f", city.longitude)}°)"
            )
        }
    }

    fun addAndSelectCustomLocation(townName: String, regionOrCountry: String, latitude: Double, longitude: Double) {
        val tzOffset = PrayerTimeCalculator.estimateTimeZoneOffsetHours(latitude, longitude, regionOrCountry)
        selectCity(
            CityLocation(
                id = "custom_${townName.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "_")}_${(latitude * 100).toInt()}",
                name = townName.trim(),
                country = regionOrCountry.trim().ifEmpty { "Custom Coordinates" },
                latitude = latitude.coerceIn(-65.0, 65.0),
                longitude = longitude.coerceIn(-180.0, 180.0),
                timeZoneOffsetHours = tzOffset
            )
        )
    }

    fun requestGpsOrSqliteFallback() {
        gpsJob?.cancel()
        gpsJob = scope.launch {
            _isResolvingGps.value = true
            try {
                onBannerMessage("Acquiring GPS / Network location fix...")
                val fallbackList = getAvailableCities()
                when (val res = locationManager.resolveLocationWithFallback(fallbackList, _selectedCity.value)) {
                    is LocationResolutionResult.GpsResolved -> {
                        _selectedCity.value = res.cityLocation
                        _locationSourceStatus.value = "GPS • ${res.cityLocation.name}"
                        repository.updateSelectedLocation(res.cityLocation, isGps = true)
                        alarmDataStore.saveSelectedCitySnapshot(res.cityLocation, isGps = true)
                        onCityActivated(res.cityLocation)
                        onBannerMessage(
                            "GPS Locked: ${res.cityLocation.name} (${String.format(Locale.US, "%.2f", res.rawLatitude)}°, ${String.format(Locale.US, "%.2f", res.rawLongitude)}°)"
                        )
                    }
                    is LocationResolutionResult.FallbackSqliteCity -> {
                        _selectedCity.value = res.cityLocation
                        _locationSourceStatus.value = "${res.cityLocation.name} • ${getCalcConfig().method.shortCode}"
                        repository.updateSelectedLocation(res.cityLocation, isGps = false)
                        alarmDataStore.saveSelectedCitySnapshot(res.cityLocation, isGps = false)
                        onCityActivated(res.cityLocation)
                        onBannerMessage(res.reason)
                    }
                }
            } finally {
                _isResolvingGps.value = false
            }
        }
    }
}

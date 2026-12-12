package com.creationers.noorprayer

import android.content.Context
import android.location.LocationManager
import androidx.test.core.app.ApplicationProvider
import com.creationers.noorprayer.domain.AndroidLocationManagerProvider
import com.creationers.noorprayer.domain.CityLocation
import com.creationers.noorprayer.domain.DeviceLocationFix
import com.creationers.noorprayer.domain.DeviceLocationProvider
import com.creationers.noorprayer.domain.LocationResolutionManager
import com.creationers.noorprayer.domain.LocationResolutionResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FossLocationProviderTest {

    private lateinit var context: Context

    private val sampleCities = listOf(
        CityLocation("makkah", "Makkah", "Saudi Arabia", 21.4225, 39.8262, 3.0),
        CityLocation("london", "London", "United Kingdom", 51.5072, -0.1276, 0.0)
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `preferredProvidersForApi uses native FUSED_PROVIDER first on Android 12 and above`() {
        val providers = AndroidLocationManagerProvider.preferredProvidersForApi(sdkInt = 34)
        val providerNames = providers.map { it.first }

        assertEquals(
            listOf(
                LocationManager.FUSED_PROVIDER,
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            ),
            providerNames
        )
    }

    @Test
    fun `preferredProvidersForApi omits FUSED_PROVIDER on API 24 to 30`() {
        val providers = AndroidLocationManagerProvider.preferredProvidersForApi(sdkInt = 29)
        val providerNames = providers.map { it.first }

        assertFalse(providerNames.contains(LocationManager.FUSED_PROVIDER))
        assertEquals(
            listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            ),
            providerNames
        )
    }

    @Test
    fun `resolveLocationWithFallback returns GpsResolved using native DeviceLocationProvider fix`() = runTest {
        val fakeProvider = object : DeviceLocationProvider {
            override fun isLocationEnabled(): Boolean = true
            override suspend fun fetchCurrentLocation(timeoutMs: Long): DeviceLocationFix {
                return DeviceLocationFix(
                    latitude = 21.4225,
                    longitude = 39.8262,
                    providerLabel = "Android Fused Location"
                )
            }
        }

        val manager = LocationResolutionManager(
            context = context,
            locationProvider = fakeProvider,
            permissionChecker = { true }
        )

        val result = manager.resolveLocationWithFallback(
            fallbackCities = sampleCities,
            selectedFallbackCity = sampleCities.last()
        )

        assertTrue("Expected GpsResolved but got $result", result is LocationResolutionResult.GpsResolved)
        val resolved = result as LocationResolutionResult.GpsResolved
        assertEquals(21.4225, resolved.rawLatitude, 0.0001)
        assertEquals(39.8262, resolved.rawLongitude, 0.0001)
        assertEquals("Android Fused Location", resolved.providerLabel)
        assertEquals("Makkah", resolved.cityLocation.name)
    }

    @Test
    fun `resolveLocationWithFallback falls back cleanly when permission denied`() = runTest {
        val fakeProvider = object : DeviceLocationProvider {
            override fun isLocationEnabled(): Boolean = true
            override suspend fun fetchCurrentLocation(timeoutMs: Long): DeviceLocationFix? = null
        }

        val manager = LocationResolutionManager(
            context = context,
            locationProvider = fakeProvider,
            permissionChecker = { false }
        )

        val result = manager.resolveLocationWithFallback(
            fallbackCities = sampleCities,
            selectedFallbackCity = sampleCities.first()
        )

        assertTrue(result is LocationResolutionResult.FallbackSqliteCity)
        val fallback = result as LocationResolutionResult.FallbackSqliteCity
        assertTrue(fallback.reason.contains("permission", ignoreCase = true))
    }

    @Test
    fun `resolveLocationWithFallback falls back cleanly when device location services disabled`() = runTest {
        val fakeProvider = object : DeviceLocationProvider {
            override fun isLocationEnabled(): Boolean = false
            override suspend fun fetchCurrentLocation(timeoutMs: Long): DeviceLocationFix? = null
        }

        val manager = LocationResolutionManager(
            context = context,
            locationProvider = fakeProvider,
            permissionChecker = { true }
        )

        val result = manager.resolveLocationWithFallback(
            fallbackCities = sampleCities,
            selectedFallbackCity = sampleCities.first()
        )

        assertTrue(result is LocationResolutionResult.FallbackSqliteCity)
        val fallback = result as LocationResolutionResult.FallbackSqliteCity
        assertTrue(fallback.reason.contains("Device Location/GPS", ignoreCase = true))
    }

    @Test
    fun `resolveLocationWithFallback falls back cleanly when provider returns null fix`() = runTest {
        val fakeProvider = object : DeviceLocationProvider {
            override fun isLocationEnabled(): Boolean = true
            override suspend fun fetchCurrentLocation(timeoutMs: Long): DeviceLocationFix? = null
        }

        val manager = LocationResolutionManager(
            context = context,
            locationProvider = fakeProvider,
            permissionChecker = { true }
        )

        val result = manager.resolveLocationWithFallback(
            fallbackCities = sampleCities,
            selectedFallbackCity = sampleCities.first()
        )

        assertTrue(result is LocationResolutionResult.FallbackSqliteCity)
        val fallback = result as LocationResolutionResult.FallbackSqliteCity
        assertTrue(fallback.reason.contains("weak indoors", ignoreCase = true))
    }
}

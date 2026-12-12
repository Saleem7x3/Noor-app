package com.creationers.noorprayer.domain

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class DeviceLocationFix(
    val latitude: Double,
    val longitude: Double,
    val providerLabel: String
)

/**
 * Abstraction over device GPS/network location acquisition so Noor Prayer has zero
 * proprietary Google Play Services dependencies and remains 100% F-Droid / FOSS compatible.
 */
interface DeviceLocationProvider {
    fun isLocationEnabled(): Boolean
    suspend fun fetchCurrentLocation(timeoutMs: Long = 5000L): DeviceLocationFix?
}

/**
 * Pure Android SDK [LocationManager] implementation:
 * - API 31+ (Android 12+): uses native [LocationManager.FUSED_PROVIDER] with GPS/Network fallback
 * - API 24-30: uses [LocationManager.GPS_PROVIDER] + [LocationManager.NETWORK_PROVIDER] + passive fallback
 */
class AndroidLocationManagerProvider(
    private val context: Context,
    private val sdkInt: Int = Build.VERSION.SDK_INT
) : DeviceLocationProvider {

    private val locationManager: LocationManager? by lazy {
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    }

    override fun isLocationEnabled(): Boolean {
        val manager = locationManager ?: return false
        return runCatching {
            LocationManagerCompat.isLocationEnabled(manager)
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    override suspend fun fetchCurrentLocation(timeoutMs: Long): DeviceLocationFix? {
        val manager = locationManager ?: return null
        val providers = preferredProvidersForApi(sdkInt)

        // Stage 1: Fresh or most-recent last-known location across preferred providers
        val bestLastKnown = findBestLastKnownLocation(manager, providers)
        if (bestLastKnown != null) {
            val ageMs = System.currentTimeMillis() - bestLastKnown.first.time
            if (ageMs in 0..FRESH_FIX_MAX_AGE_MS) {
                return DeviceLocationFix(
                    latitude = bestLastKnown.first.latitude,
                    longitude = bestLastKnown.first.longitude,
                    providerLabel = bestLastKnown.second
                )
            }
        }

        // Stage 2: Active single-fix request via LocationManagerCompat.getCurrentLocation
        val enabledActiveProviders = providers
            .filter { it.first != LocationManager.PASSIVE_PROVIDER }
            .filter { (provider, _) ->
                runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
            }

        for ((provider, label) in enabledActiveProviders) {
            val activeFix = requestCurrentLocationFromProvider(
                manager = manager,
                provider = provider,
                timeoutMs = timeoutMs
            )
            if (activeFix != null) {
                return DeviceLocationFix(
                    latitude = activeFix.latitude,
                    longitude = activeFix.longitude,
                    providerLabel = label
                )
            }
        }

        // Stage 3: Fallback to any older last-known fix if active GPS signal is weak indoors
        if (bestLastKnown != null) {
            return DeviceLocationFix(
                latitude = bestLastKnown.first.latitude,
                longitude = bestLastKnown.first.longitude,
                providerLabel = "${bestLastKnown.second} (Cached)"
            )
        }

        // Stage 4: Final legacy single update request on API < 30 devices
        val legacyProvider = enabledActiveProviders.firstOrNull() ?: return null
        val legacyFix = requestSingleLegacyUpdate(
            manager = manager,
            provider = legacyProvider.first,
            timeoutMs = timeoutMs.coerceAtMost(4000L)
        )
        return legacyFix?.let {
            DeviceLocationFix(
                latitude = it.latitude,
                longitude = it.longitude,
                providerLabel = legacyProvider.second
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun findBestLastKnownLocation(
        manager: LocationManager,
        providers: List<Pair<String, String>>
    ): Pair<Location, String>? {
        var best: Pair<Location, String>? = null
        for ((provider, label) in providers) {
            val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            if (loc != null && (best == null || loc.time > best.first.time)) {
                best = loc to label
            }
        }
        return best
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestCurrentLocationFromProvider(
        manager: LocationManager,
        provider: String,
        timeoutMs: Long
    ): Location? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(
                    manager,
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { location ->
                    if (cont.isActive) {
                        cont.resume(location)
                    }
                }
            } catch (_: Exception) {
                if (cont.isActive) {
                    cont.resume(null)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLegacyUpdate(
        manager: LocationManager,
        provider: String,
        timeoutMs: Long
    ): Location? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { cont ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit
            }
            cont.invokeOnCancellation {
                runCatching { manager.removeUpdates(listener) }
            }
            try {
                manager.requestLocationUpdates(
                    provider,
                    0L,
                    0f,
                    listener,
                    Looper.getMainLooper()
                )
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    companion object {
        private const val FRESH_FIX_MAX_AGE_MS = 10 * 60 * 1000L

        /**
         * Ordered list of Android native location providers and display labels for the given API level.
         */
        fun preferredProvidersForApi(sdkInt: Int): List<Pair<String, String>> {
            val providers = mutableListOf<Pair<String, String>>()
            if (sdkInt >= Build.VERSION_CODES.S) {
                providers += LocationManager.FUSED_PROVIDER to "Android Fused Location"
            }
            providers += LocationManager.GPS_PROVIDER to "Hardware GPS"
            providers += LocationManager.NETWORK_PROVIDER to "Network Location"
            providers += LocationManager.PASSIVE_PROVIDER to "Cached Location"
            return providers
        }
    }
}

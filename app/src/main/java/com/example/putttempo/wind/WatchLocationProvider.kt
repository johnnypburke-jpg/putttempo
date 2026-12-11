package com.example.putttempo.wind

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Lightweight Wear OS location provider using [LocationManager] (no Play Services required).
 */
class WatchLocationProvider(private val context: Context) {

    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    fun hasLocationPermission(): Boolean {
        val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * Returns a recent cached location if fresh enough (< 15 min), otherwise requests a
     * single current location fix (falling back to any last-known fix if GPS times out).
     */
    @SuppressLint("MissingPermission")
    suspend fun getBestLocation(forceFresh: Boolean = false): Location? {
        if (!hasLocationPermission()) return null

        val lastKnown = getFreshestLastKnownLocation()
        val now = System.currentTimeMillis()
        if (!forceFresh && lastKnown != null && (now - lastKnown.time) < FRESH_CACHE_MS) {
            return lastKnown
        }

        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER)
            ) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }

        for (provider in providers) {
            val fresh = withTimeoutOrNull(FIX_TIMEOUT_MS) {
                requestSingleFix(provider)
            }
            if (fresh != null) return fresh
        }

        return lastKnown
    }

    @SuppressLint("MissingPermission")
    private fun getFreshestLastKnownLocation(): Location? {
        val candidates = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }
        return candidates.maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            runCatching {
                locationManager.getCurrentLocation(
                    provider,
                    signal,
                    context.mainExecutor
                ) { location ->
                    if (cont.isActive) {
                        cont.resume(location)
                    }
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }

    companion object {
        private const val FRESH_CACHE_MS = 15L * 60L * 1000L // 15 minutes
        private const val FIX_TIMEOUT_MS = 8_000L
    }
}

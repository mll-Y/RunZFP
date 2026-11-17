package com.runz.location.gps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import com.runz.core.Fix
import com.runz.core.LocationEvent
import com.runz.core.LocationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/**
 * Real phone GPS. Gets a fix every second, runs it through LocationFilter and sends the result.
 *
 * Uses the built-in LocationManager so we don't need play-services (Fused Location is still an option later).
 * Needs ACCESS_FINE_LOCATION before start() (FR-19, RunService checks it). Only tracks between start() and stop() (NFR-05).
 *
 * @param scope ends with the run (RunService makes it). Must run on the main thread, like the GPS callbacks,
 *  so the filter is never used from two threads at once.
 */
class GpsLocationSource(
    private val context: Context,
    private val scope: CoroutineScope,
    private val filter: LocationFilter = LocationFilter(),
) : LocationSource {
    private val _events = MutableSharedFlow<LocationEvent>(extraBufferCapacity = 16)
    override val events: Flow<LocationEvent> = _events.asSharedFlow()

    private val locationManager = context.getSystemService(LocationManager::class.java)
    private var ticking: Job? = null

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            filter.onFix(location.toFix(), now()).forEach { _events.tryEmit(it) }
        }

        // Android 8-10 crash if these aren't overridden (no default implementation there)
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("still called on older Android")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    override fun start() {
        if (ticking != null) return
        filter.reset(now())

        // checks every second, so we still send Lost when the GPS goes completely quiet (tunnel etc.)
        ticking = scope.launch {
            while (true) {
                delay(1_000)
                filter.onTick(now())?.let { _events.tryEmit(it) }
            }
        }

        // without permission or GPS we just get no fixes, and the tick sends Lost
        if (!hasPermission()) return
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000, 0f, listener, Looper.getMainLooper())
        } catch (e: SecurityException) {
        } catch (e: IllegalArgumentException) { // no GPS on this device
        }
    }

    override fun stop() {
        ticking?.cancel() ?: return
        ticking = null
        locationManager.removeUpdates(listener)
    }

    private fun hasPermission() =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun now() = System.currentTimeMillis()

    private fun Location.toFix(): Fix {
        // GPS clock and phone clock can be seconds apart, so use the fix's age instead of Location.time,
        // otherwise the filter thinks good fixes are stale
        val ageMs = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000
        return Fix(
            lat = latitude,
            lon = longitude,
            accuracyM = if (hasAccuracy()) accuracy else Float.MAX_VALUE, // filter drops these
            speedMps = if (hasSpeed()) speed else null,
            timeMs = now() - ageMs,
        )
    }
}

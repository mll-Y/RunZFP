package com.runz.location.gps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.util.Log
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
 * The real phone location. Gets a position every second and runs it through LocationFilter.
 * Uses GPS and also wifi and phone masts like Google Maps does, so it works inside a building too.
 * Uses the normal Android LocationManager so we dont need Google play services.
 * Needs precise location (FR-19) and only tracks between start() and stop() (NFR-05).
 *
 * @param scope from RunService, has to run on the main thread like the GPS callbacks
 */
class GpsLocationSource(
    context: Context,
    private val scope: CoroutineScope,
    private val filter: LocationFilter = LocationFilter(),
) : LocationSource {
    // app context so RunService doesnt stay in memory after the run
    private val context = context.applicationContext
    private val locationManager = this.context.getSystemService(LocationManager::class.java)

    private val _events = MutableSharedFlow<LocationEvent>(extraBufferCapacity = 16)
    override val events: Flow<LocationEvent> = _events.asSharedFlow()

    private var ticking: Job? = null

    // so changing the phone clock during a run doesnt mess up the times
    private var clockOffsetMs = 0L

    // when the last usable GPS position came in, wifi ones are worse so we skip them then
    private var lastGpsAt = 0L

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            // only a GPS position the filter can use counts, or poor ones (under trees, between tall buildings) would
            // keep out the wifi ones that still work, and the run would pause as signal lost
            if (location.provider == LocationManager.GPS_PROVIDER && location.hasAccuracy() &&
                location.accuracy <= filter.maxAccuracyM
            ) lastGpsAt = now()
            else if (location.provider == LocationManager.NETWORK_PROVIDER && now() - lastGpsAt < 5_000) return
            filter.onFix(location.toFix(), now()).forEach(::send)
        }

        override fun onProviderDisabled(provider: String) {
            // wifi location being off doesnt matter as long as GPS works
            if (provider == LocationManager.NETWORK_PROVIDER) return
            Log.w(TAG, "GPS switched off during the run")
            filter.lostNow()?.let(::send)
        }

        // Android 8-10 crash without these
        override fun onProviderEnabled(provider: String) {}
        @Deprecated("still called on older Android")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    override fun start() {
        if (ticking != null) return
        clockOffsetMs = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        lastGpsAt = 0L
        filter.reset(now())

        // sends Lost when the GPS goes quiet, like in a tunnel
        ticking = scope.launch {
            while (true) {
                delay(5_000)
                filter.onTick(now())?.let(::send)
            }
        }

        if (!hasPermission()) {
            gpsUnavailable("no precise location permission")
            return
        }
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Log.w(TAG, "GPS is switched off") // still ask for updates in case it gets turned on
            filter.lostNow()?.let(::send)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && locationManager.hasProvider(LocationManager.FUSED_PROVIDER)) {
                // Android 12+ mixes GPS, wifi and masts itself, same as Google Maps
                val request = LocationRequest.Builder(1_000).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).build()
                locationManager.requestLocationUpdates(LocationManager.FUSED_PROVIDER, request, context.mainExecutor, listener)
                return
            }
            // older phones, ask both and the listener picks
            val providers = locationManager.allProviders
                .filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }
            if (providers.isEmpty()) {
                gpsUnavailable("this phone has no GPS")
                return
            }
            for (provider in providers) {
                locationManager.requestLocationUpdates(provider, 1_000, 0f, listener, Looper.getMainLooper())
            }
        } catch (e: SecurityException) {
            gpsUnavailable("permission taken away: ${e.message}")
        }
    }

    override fun stop() {
        ticking?.cancel() ?: return
        ticking = null
        locationManager.removeUpdates(listener)
    }

    // nothing is coming anyway so dont wait 45 sec
    private fun gpsUnavailable(why: String) {
        Log.w(TAG, "No GPS: $why")
        filter.lostNow()?.let(::send)
    }

    private fun send(event: LocationEvent) {
        // if its full wait instead of dropping it, a missed Recovered would keep the run paused
        if (!_events.tryEmit(event)) scope.launch { _events.emit(event) }
    }

    private fun hasPermission() =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun now() = clockOffsetMs + SystemClock.elapsedRealtime()

    private fun Location.toFix() = Fix(
        lat = latitude,
        lon = longitude,
        accuracyM = if (hasAccuracy()) accuracy else Float.MAX_VALUE, // filter throws these out
        speedMps = if (hasSpeed()) speed else null,
        // not Location.time because the GPS clock can be off from the phone
        timeMs = clockOffsetMs + elapsedRealtimeNanos / 1_000_000,
    )

    private companion object {
        const val TAG = "GpsLocationSource"
    }
}

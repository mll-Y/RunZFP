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
 * The real phone GPS. Gets a position every second and runs it through LocationFilter.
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

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            filter.onFix(location.toFix(), now()).forEach(::send)
        }

        override fun onProviderDisabled(provider: String) {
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
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000, 0f, listener, Looper.getMainLooper())
        } catch (e: SecurityException) {
            gpsUnavailable("permission taken away: ${e.message}")
        } catch (e: IllegalArgumentException) {
            gpsUnavailable("this phone has no GPS")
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

package com.runz.location.gps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import android.os.Build
import android.os.SystemClock
import com.runz.core.Fix
import com.runz.core.LocationEvent
import com.runz.core.LocationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

/** Gets the phone location every second, runs it through LocationFilter and sends the result to the run. Android 12+ only. */
class GpsLocationSource(context: Context, private val scope: CoroutineScope) : LocationSource {
    private val context = context.applicationContext // not the service, so it can be cleaned up after the run
    private val locationManager = this.context.getSystemService(LocationManager::class.java)
    private val filter = LocationFilter()

    private val _events = MutableSharedFlow<LocationEvent>(extraBufferCapacity = 16)
    override val events: Flow<LocationEvent> = _events

    private var timer: Job? = null

    // Android calls these
    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            filter.onFix(location.toFix(), now()).forEach(::send)
        }

        override fun onProviderDisabled(provider: String) = send(filter.lostNow()) // location turned off
    }

    override fun start() {
        if (timer != null) return
        filter.reset(now())

        // every 5 sec check if the signal is gone, for when no positions come at all (tunnel)
        timer = scope.launch {
            while (true) {
                delay(5_000)
                send(filter.onTick(now()))
            }
        }

        val allowed = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!allowed || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            send(filter.lostNow()) // no permission or older than Android 12, tell the run right away
            return
        }
        try {
            // GPS, wifi and cell towers mixed like Google Maps, so it works inside too
            val request = LocationRequest.Builder(1_000).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).build()
            locationManager.requestLocationUpdates(LocationManager.FUSED_PROVIDER, request, context.mainExecutor, listener)
        } catch (e: Exception) {
            send(filter.lostNow()) // no location on this phone
        }
    }

    override fun stop() {
        timer?.cancel()
        timer = null
        locationManager.removeUpdates(listener)
    }

    private fun send(event: LocationEvent?) {
        if (event != null) _events.tryEmit(event)
    }

    private fun now() = System.currentTimeMillis()

    // Android's Location -> our Fix
    private fun Location.toFix() = Fix(
        lat = latitude,
        lon = longitude,
        accuracyM = if (hasAccuracy()) accuracy else 999f, // unknown accuracy, the filter throws it out
        speedMps = if (hasSpeed()) speed else null,
        timeMs = now() - (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000, // when it was measured
    )
}

package com.runz.location.gps

import android.content.Context
import com.runz.core.LocationEvent
import com.runz.core.LocationSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * The real GPS source. A stub for now: it sends nothing.
 *
 * TODO(Anatoli): read the phone's position here. Project plan: filter out inaccurate or stale fixes,
 *  send LocationEvent.Lost and LocationEvent.Recovered, and add tests for the accuracy thresholds and loss/recovery.
 *  Notes in the Sprint 1 research (gps-language-skeleton.md, section 1):
 *  - The stack proposes Google's Fused Location Provider (not locked yet, see stack.md).
 *  - FR-19: the app needs precise location (ACCESS_FINE_LOCATION). The permissions are declared in
 *    app/src/main/AndroidManifest.xml.
 *  - NFR-09: phone GPS is about 5 m off under open sky and 7 to 13 m in a city, so jumps must be smoothed.
 *  - Logic that needs no Android code (such as the filter) can go in location/gpx or a new plain-Kotlin
 *    module, so it can be tested on a laptop.
 */
class GpsLocationSource(
    @Suppress("unused") private val context: Context,
) : LocationSource {
    private val _events = MutableSharedFlow<LocationEvent>(extraBufferCapacity = 16)
    override val events: Flow<LocationEvent> = _events.asSharedFlow()

    override fun start() {
        // TODO(Anatoli): start location updates.
    }

    override fun stop() {
        // TODO(Anatoli): stop location updates (NFR-05: no tracking outside a run).
    }
}

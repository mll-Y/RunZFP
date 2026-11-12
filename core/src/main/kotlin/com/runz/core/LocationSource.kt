package com.runz.core

import kotlinx.coroutines.flow.Flow

/**
 * One position reading from the phone (a GPS fix).
 *
 * @property accuracyM how far off the reading may be, in metres.
 * @property speedMps speed in metres per second, or null if unknown.
 * @property timeMs when the reading was taken, in milliseconds since 1 Jan 1970 (UTC).
 */
data class Fix(
    val lat: Double,
    val lon: Double,
    val accuracyM: Float,
    val speedMps: Float?,
    val timeMs: Long,
)

/** What a [LocationSource] sends: a new fix, or a note that the signal was lost or came back. */
sealed interface LocationEvent {
    data class Update(val fix: Fix) : LocationEvent
    data object Lost : LocationEvent
    data object Recovered : LocationEvent
}

/**
 * Where positions come from. Agreed between Raf and Anatoli (project plan: "Anatoli for sensor-module interface").
 *
 * Two versions exist:
 * - GpsLocationSource in location/gps: the real phone GPS (Anatoli). A stub for now.
 * - GpxPlaybackSource in location/gpx: plays a recorded GPX route, for tests and demos.
 *
 * NFR-05: start() is called when a run starts and stop() when it ends, so location is tracked only during a run.
 */
interface LocationSource {
    val events: Flow<LocationEvent>
    fun start()
    fun stop()
}

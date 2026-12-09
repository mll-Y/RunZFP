package com.runz.location.gps

import com.runz.core.Fix
import com.runz.core.Geo

/**
 * Knows when the runner stands still, and then keeps them in one spot.
 *
 * A phone that doesn't move still gives positions that wander a few metres and a speed a little above 0. Taken as
 * they come, that looks like walking: the run counts metres nobody ran, the dot drifts on the map, and the chase
 * thinks the runner keeps moving, so its zombies never wait at a distance. So once the runner has stayed put for a
 * few seconds, every position after that is the same spot with speed 0, until they really move off.
 *
 * - With a GPS speed (outside, the usual case): standing still is the speed staying under [stillBelowMps] for
 *   [stillAfterMs] near one spot, and moving off is the speed at [moveAboveMps] or more on two positions in a row.
 *   The speed comes from the satellites' signal and doesn't wander like the position does, so it decides.
 * - Without a speed (Wi-Fi positions inside): only where the positions are tells, so it takes longer to be sure
 *   ([stillAfterNoSpeedMs]), and moving off is two positions in a row outside the spot's circle.
 *
 * The circle around the spot grows with the GPS error: [radiusPerAccuracy] times it, from [minRadiusM] to
 * [maxRadiusM]. Two positions in a row outside it move the runner on too, as long as the GPS speed isn't a standing
 * one (under [stillBelowMps]): a slow walk, slower than [moveAboveMps], still gets them somewhere. While the GPS speed
 * says they stand, it takes two positions in a row [farFactor] times that far away, so the position's wander doesn't
 * count, but a phone that reports 0 while moving still moves on.
 *
 * Before 9 Dec 2026 a slow walk also needed [farFactor] times the circle, up to 50 m. A runner who stopped short of a
 * supply and walked the last 25 m slowly stayed on the spot where they stopped, outside the 25 m pickup radius, even
 * while standing on the supply (real-life test, 9 Dec 2026).
 */
internal class StandingStill(
    private val stillBelowMps: Double = 0.5, // slower than a slow walk (about 1 m/s)
    private val moveAboveMps: Double = 1.0, // a walk or faster
    private val stillAfterMs: Long = 3_000,
    private val stillAfterNoSpeedMs: Long = 10_000, // a walker covers more than the circle in this time
    private val radiusPerAccuracy: Double = 2.0,
    private val minRadiusM: Double = 8.0,
    private val maxRadiusM: Double = 25.0,
    private val farFactor: Double = 2.0,
) {
    /** A place and since when. */
    private class Spot(val lat: Double, val lon: Double, val sinceMs: Long)

    /** Where the runner stands, or null while they move. */
    private var spot: Spot? = null

    /** Where the runner may be stopping, and since when. Null while they move. */
    private var settling: Spot? = null

    /** The GPS speed, smoothed the way the chase smooths it, so one high reading doesn't decide. Null: unknown. */
    private var speedMps: Double? = null

    /** Positions in a row at a walking speed or faster, while standing still. */
    private var fast = 0

    /** Positions in a row outside the spot's circle, while standing still. */
    private var outside = 0

    fun reset() {
        spot = null
        settling = null
        speedMps = null
        fast = 0
        outside = 0
    }

    /** The position to send for [smoothed] (already smoothed): itself while moving, the spot while standing still. */
    fun onFix(smoothed: Fix): Fix {
        val measured = smoothed.speedMps?.toDouble()?.takeIf { it.isFinite() && it >= 0 }
        val speed = measured?.let { now -> speedMps?.let { 0.5 * it + 0.5 * now } ?: now }
        speedMps = speed
        val radius = (radiusPerAccuracy * smoothed.accuracyM).coerceIn(minRadiusM, maxRadiusM)

        val here = spot
        if (here != null) {
            // Moving off takes two positions in a row, so one odd reading doesn't end standing still.
            val away = Geo.distanceM(here.lat, here.lon, smoothed.lat, smoothed.lon)
            fast = if (speed != null && speed >= moveAboveMps) fast + 1 else 0
            val standing = speed != null && speed < stillBelowMps
            outside = if (away > (if (standing) farFactor * radius else radius)) outside + 1 else 0
            if (fast < 2 && outside < 2) return smoothed.copy(lat = here.lat, lon = here.lon, speedMps = 0f)
            spot = null
            fast = 0
            outside = 0
            settling = null
            return smoothed
        }

        val slow = speed == null || speed < stillBelowMps
        val start = settling
        if (!slow) {
            settling = null
            return smoothed
        }
        if (start == null || Geo.distanceM(start.lat, start.lon, smoothed.lat, smoothed.lon) > radius) {
            settling = Spot(smoothed.lat, smoothed.lon, smoothed.timeMs)
            return smoothed
        }
        val needed = if (speed != null) stillAfterMs else stillAfterNoSpeedMs
        if (smoothed.timeMs - start.sinceMs < needed) return smoothed
        spot = Spot(smoothed.lat, smoothed.lon, smoothed.timeMs)
        settling = null
        return smoothed.copy(speedMps = 0f)
    }
}

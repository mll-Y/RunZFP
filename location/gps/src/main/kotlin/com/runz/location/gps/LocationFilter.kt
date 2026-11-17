package com.runz.location.gps

import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.LocationEvent
import kotlin.math.sqrt

/**
 * Drops bad GPS fixes, smooths the rest, and works out when the signal is lost / back.
 * No Android code in here so it can be unit tested. Time is passed in (nowMs) so tests can fake it.
 *
 * A new position is only trusted after [confirmFixes] fixes in a row agree with each other. The first fix after
 * the GPS starts can be way off (an old cached position, on the emulator even another continent), and without
 * this the filter would lock onto it and throw away every real fix as a "jump".
 *
 * The default numbers are guesses for now, tune them after some real runs.
 */
class LocationFilter(
    private val maxAccuracyM: Float = 25f,
    private val maxAgeMs: Long = 10_000,
    private val maxSpeedMps: Double = 12.0, // faster than any runner -> GPS jump
    // Lost pauses the run (RunController), so a short tunnel or underpass shouldn't count
    private val lostAfterMs: Long = 45_000,
    private val confirmFixes: Int = 3,
    private val smoothingMps: Double = 4.0, // higher = follows turns faster but smooths less
) {
    private var startedAt = 0L
    private var lastGoodAt: Long? = null
    private var lastFix: Fix? = null // last accepted raw fix, for the jump check

    // fixes that don't fit lastFix but agree with each other. Enough of them and we move there.
    private var candidate: Fix? = null
    private var candidateCount = 0

    // kalman state
    private var lat = 0.0
    private var lon = 0.0
    private var time = 0L
    private var variance = -1.0 // < 0 means no estimate yet

    var isLost = false
        private set

    fun reset(nowMs: Long) {
        startedAt = nowMs
        lastGoodAt = null
        lastFix = null
        candidate = null
        variance = -1.0
        isLost = false
    }

    /**
     * Returns nothing if the fix was dropped, otherwise an Update (with Recovered first if we were lost).
     * If the position turned out to be wrong and we move to a new one, it sends Lost + Recovered first, so the
     * run doesn't count the jump as distance.
     */
    fun onFix(fix: Fix, nowMs: Long): List<LocationEvent> {
        if (!fix.accuracyM.isFinite() || fix.accuracyM > maxAccuracyM) return emptyList()
        if (nowMs - fix.timeMs > maxAgeMs) return emptyList()

        val last = lastFix
        if (last != null && fix.timeMs <= last.timeMs) return emptyList()

        val events = mutableListOf<LocationEvent>()
        if (last != null && fits(last, fix)) {
            candidate = null
        } else {
            // a jump, or no position yet: only move there once a few fixes agree
            val c = candidate
            candidateCount = if (c != null && fix.timeMs > c.timeMs && fits(c, fix)) candidateCount + 1 else 1
            candidate = fix
            if (candidateCount < confirmFixes) return emptyList()

            candidate = null
            variance = -1.0 // start smoothing again from here
            if (last != null && !isLost) {
                events += LocationEvent.Lost
                isLost = true
            }
        }

        if (isLost) {
            isLost = false
            events += LocationEvent.Recovered
        }
        lastFix = fix
        lastGoodAt = nowMs
        events += LocationEvent.Update(smooth(fix))
        return events
    }

    /** Call this about once a second. Returns Lost (once) if no good fix came in for too long. */
    fun onTick(nowMs: Long): LocationEvent? {
        if (isLost) return null
        if (nowMs - (lastGoodAt ?: startedAt) < lostAfterMs) return null

        isLost = true
        // old position is useless after a gap, start fresh from the next fixes
        lastFix = null
        variance = -1.0
        return LocationEvent.Lost
    }

    // could the runner get from a to b? Subtract both accuracies so normal GPS wobble doesn't count as a jump.
    private fun fits(a: Fix, b: Fix): Boolean {
        val dist = Geo.distanceM(a, b) - a.accuracyM - b.accuracyM
        val seconds = (b.timeMs - a.timeMs) / 1000.0
        return dist / seconds <= maxSpeedMps
    }

    // Simple 1D kalman filter: accurate fixes pull the position a lot, inaccurate ones only a bit.
    private fun smooth(fix: Fix): Fix {
        val acc = fix.accuracyM.toDouble().coerceAtLeast(1.0)

        if (variance < 0) {
            lat = fix.lat
            lon = fix.lon
            variance = acc * acc
        } else {
            val seconds = (fix.timeMs - time) / 1000.0
            variance += seconds * smoothingMps * smoothingMps
            val k = variance / (variance + acc * acc)
            lat += k * (fix.lat - lat)
            lon += k * (fix.lon - lon)
            variance *= 1 - k
        }
        time = fix.timeMs

        return fix.copy(lat = lat, lon = lon, accuracyM = sqrt(variance).toFloat())
    }
}

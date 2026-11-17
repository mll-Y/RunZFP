package com.runz.location.gps

import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.LocationEvent
import kotlin.math.sqrt

/**
 * Drops bad GPS fixes, smooths the rest, and works out when the signal is lost / back.
 * No Android code in here so it can be unit tested. Time is passed in (nowMs) so tests can fake it.
 *
 * The default numbers are guesses for now, tune them after some real runs.
 */
class LocationFilter(
    private val maxAccuracyM: Float = 25f,
    private val maxAgeMs: Long = 10_000,
    private val maxSpeedMps: Double = 12.0, // faster than any runner -> GPS jump
    // Lost pauses the run (RunController), so a short tunnel or underpass shouldn't count
    private val lostAfterMs: Long = 45_000,
    private val smoothingMps: Double = 4.0, // higher = follows turns faster but smooths less
) {
    private var startedAt = 0L
    private var lastGoodAt: Long? = null
    private var lastFix: Fix? = null // last accepted raw fix, for the jump check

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
        variance = -1.0
        isLost = false
    }

    /** Returns nothing if the fix was dropped, otherwise an Update (with Recovered first if we were lost). */
    fun onFix(fix: Fix, nowMs: Long): List<LocationEvent> {
        if (!isGood(fix, nowMs)) return emptyList()

        val events = mutableListOf<LocationEvent>()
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
        // old position is useless after a gap, start fresh from the next fix
        lastFix = null
        variance = -1.0
        return LocationEvent.Lost
    }

    private fun isGood(fix: Fix, nowMs: Long): Boolean {
        if (!fix.accuracyM.isFinite() || fix.accuracyM > maxAccuracyM) return false
        if (nowMs - fix.timeMs > maxAgeMs) return false

        val last = lastFix ?: return true
        if (fix.timeMs <= last.timeMs) return false

        // subtract both accuracies so normal GPS wobble doesn't count as a jump
        val dist = Geo.distanceM(last, fix) - fix.accuracyM - last.accuracyM
        val seconds = (fix.timeMs - last.timeMs) / 1000.0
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

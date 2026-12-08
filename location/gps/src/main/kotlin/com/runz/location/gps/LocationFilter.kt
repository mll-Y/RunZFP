package com.runz.location.gps

import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.LocationEvent
import kotlin.math.sqrt

/**
 * Cleans up the GPS before the run uses it. Bad positions get thrown out, the rest gets smoothed
 * and it figures out when the signal is gone. Standing still gives one spot instead of a wandering position
 * (StandingStill).
 * Waits for 3 positions that agree first because the first one is sometimes way off.
 * Numbers are just guesses for now.
 */
class LocationFilter(
    val maxAccuracyM: Float = 40f, // wifi positions inside are often 20-40m off
    private val maxAgeMs: Long = 10_000,
    private val maxSpeedMps: Double = 12.0, // nobody runs faster than this
    // Lost pauses the run so a short tunnel shouldnt count
    private val lostAfterMs: Long = 45_000,
    private val confirmFixes: Int = 3,
    // more than this apart and they dont count as in a row. Inside a building wifi positions come about every 10 sec
    private val candidateGapMs: Long = 15_000,
    private val smoothingMps: Double = 4.0, // higher follows turns faster but smooths less
) {
    private var startedAt = 0L
    private var lastGoodAt: Long? = null
    private var lastFix: Fix? = null // last good position

    // positions that dont fit lastFix but agree with each other
    private var candidate: Fix? = null
    private var candidateCount = 0

    // for the smoothing
    private var lat = 0.0
    private var lon = 0.0
    private var time = 0L
    private var variance = -1.0 // below 0 means nothing yet

    // standing still: one spot and speed 0 instead of a wandering position
    private val standingStill = StandingStill()

    var isLost = false
        private set

    fun reset(nowMs: Long) {
        startedAt = nowMs
        lastGoodAt = null
        forget()
        isLost = false
    }

    /**
     * Gives back what to send. Nothing if the position is bad, otherwise an Update (with Recovered first
     * if the signal was lost). If the old position was wrong it sends Lost + Recovered first so the jump
     * doesnt count as distance.
     */
    fun onFix(fix: Fix, nowMs: Long): List<LocationEvent> {
        val events = mutableListOf<LocationEvent>()
        // timer doesnt always run when the phone sleeps so check here too
        onTick(nowMs)?.let { events += it }

        if (!fix.accuracyM.isFinite() || fix.accuracyM > maxAccuracyM) return events
        if (nowMs - fix.timeMs > maxAgeMs) return events
        if (fix.timeMs < startedAt) return events // from before the run, probably an old saved one

        val last = lastFix
        if (last != null && fix.timeMs <= last.timeMs) return events

        if (last != null && fits(last, fix)) {
            candidate = null
        } else {
            // jump or no position yet, wait until a few agree
            val c = candidate
            val inARow = c != null && fix.timeMs > c.timeMs && fix.timeMs - c.timeMs <= candidateGapMs && fits(c, fix)
            candidateCount = if (inARow) candidateCount + 1 else 1
            candidate = fix
            if (candidateCount < confirmFixes) return events

            candidate = null
            variance = -1.0 // start smoothing over
            standingStill.reset()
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
        events += LocationEvent.Update(standingStill.onFix(smooth(fix)))
        return events
    }

    /** Call this every few seconds. Gives Lost once if there was no good position for too long. */
    fun onTick(nowMs: Long): LocationEvent? {
        if (nowMs - (lastGoodAt ?: startedAt) < lostAfterMs) return null
        return lostNow()
    }

    /** For when the GPS cant work at all (no permission, turned off). Gives Lost once. */
    fun lostNow(): LocationEvent? {
        if (isLost) return null
        isLost = true
        // old position is no use anymore
        forget()
        return LocationEvent.Lost
    }

    private fun forget() {
        lastFix = null
        candidate = null
        candidateCount = 0
        variance = -1.0
        standingStill.reset()
    }

    // could the runner actually get from a to b
    private fun fits(a: Fix, b: Fix): Boolean {
        val seconds = (b.timeMs - a.timeMs) / 1000.0
        // adding both errors was too loose, big jumps got through
        val noise = sqrt(a.accuracyM * a.accuracyM + b.accuracyM * b.accuracyM)
        // GPS says we're fast so probably a bike, not a jump (FR-21)
        val measured = b.speedMps?.let { it * 1.5 + 2 } ?: 0.0
        val limit = maxOf(maxSpeedMps, measured)
        return Geo.distanceM(a, b) - noise <= limit * seconds
    }

    // simple kalman filter, good positions count more than bad ones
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

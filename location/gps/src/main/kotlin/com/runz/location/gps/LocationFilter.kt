package com.runz.location.gps

import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.LocationEvent

/** Throws out bad positions and tells the run when the signal is lost or back. */
class LocationFilter {
    private var startedAt = 0L // when the run started
    private var lastGoodAt = 0L // when the last good position came in
    private var last: Fix? = null // last good position, null at the start and after losing signal
    private var candidate: Fix? = null // at the start: the position we are checking
    private var inARow = 0 // how many positions in a row agreed with each other
    private var shown: Fix? = null // the smoothed position the run gets
    private var isLost = false

    fun reset(nowMs: Long) {
        startedAt = nowMs
        lastGoodAt = nowMs
        last = null
        candidate = null
        isLost = false
    }

    fun onFix(fix: Fix, nowMs: Long): List<LocationEvent> {
        // too inaccurate, too old or from before the run
        if (fix.accuracyM > 40 || nowMs - fix.timeMs > 10_000 || fix.timeMs < startedAt) return emptyList()

        val prev = last
        if (prev == null) {
            // the first position can be way off, so wait for 3 in a row that agree
            val c = candidate
            inARow = if (c != null && fix.timeMs - c.timeMs <= 15_000 && possible(c, fix)) inARow + 1 else 1
            candidate = fix
            if (inARow < 3) return emptyList()
        } else if (!possible(prev, fix)) {
            return emptyList() // GPS jump
        }

        // move halfway to the new position, so the GPS wobble gets smaller
        val s = shown
        shown = if (prev == null || s == null) fix else fix.copy(lat = (s.lat + fix.lat) / 2, lon = (s.lon + fix.lon) / 2)
        last = fix
        lastGoodAt = nowMs

        val events = mutableListOf<LocationEvent>()
        if (isLost) {
            isLost = false
            events += LocationEvent.Recovered
        }
        events += LocationEvent.Update(shown!!)
        return events
    }

    /** Called every 5 sec. Lost after 45 sec without a good position, so a short tunnel doesnt pause the run. */
    fun onTick(nowMs: Long): LocationEvent? = if (nowMs - lastGoodAt >= 45_000) lostNow() else null

    /** Signal is gone, forget the old position so the next good ones start fresh. Gives Lost only once. */
    fun lostNow(): LocationEvent? {
        if (isLost) return null
        isLost = true
        last = null
        candidate = null
        return LocationEvent.Lost
    }

    // could a runner get from a to b? Faster than 12 m/s is a GPS jump,
    // unless the GPS measured that speed itself (bike or car, the chase freezes then, FR-21)
    private fun possible(a: Fix, b: Fix): Boolean {
        val seconds = (b.timeMs - a.timeMs) / 1000.0
        if (seconds <= 0) return false // same or older position
        val speed = Geo.distanceM(a, b) / seconds
        return speed <= 12 || (b.speedMps ?: 0f) > 12
    }
}

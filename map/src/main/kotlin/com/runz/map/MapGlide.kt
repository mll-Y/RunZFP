package com.runz.map

import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.Zombie

/**
 * The dots move smoothly from one GPS position to the next instead of jumping (Rafiq, 27 Nov 2026). RunMap moves
 * each dot part of the way, [MS] long, from where it shows to where it is now. Plain Kotlin, so it's tested on a
 * laptop (MapGlideTest).
 */
internal object MapGlide {
    /** How long a dot takes to get to its new place: a little under the second between two GPS positions. */
    const val MS = 900

    /** Farther than this, a dot jumps straight there (the signal came back somewhere else, for example). */
    const val JUMP_M = 150.0

    /** The runner [t] (0 to 1) of the way from [from] to [to]. Everything but the place is [to]'s. */
    fun runner(from: Fix?, to: Fix?, t: Float): Fix? {
        if (to == null || from == null) return to
        if (Geo.distanceM(from, to) > JUMP_M) return to
        return to.copy(lat = between(from.lat, to.lat, t), lon = between(from.lon, to.lon, t))
    }

    /**
     * Each zombie [t] of the way from where it was in [from] to where it is in [to], matched by id. A new zombie
     * shows in its place straight away, and one that's gone is gone.
     */
    fun zombies(from: List<Zombie>, to: List<Zombie>, t: Float): List<Zombie> {
        val before = from.associateBy { it.id }
        return to.map { now ->
            val was = before[now.id]
            if (was == null || Geo.distanceM(was.lat, was.lon, now.lat, now.lon) > JUMP_M) {
                now
            } else {
                now.copy(lat = between(was.lat, now.lat, t), lon = between(was.lon, now.lon, t))
            }
        }
    }

    private fun between(a: Double, b: Double, t: Float): Double = a + (b - a) * t.coerceIn(0f, 1f)
}

package com.runz.core

import kotlin.math.roundToLong

/**
 * Pace and speed, worked out in one place, so the summary, the leaderboard and the server all use the same numbers.
 *
 * Only pace is sent and kept (`avgPaceSecondsPerKm` on the server). Speed is never stored: wherever it's shown,
 * it's worked out from pace, so the two can never disagree (Rafiq, 17 Nov 2026).
 */
object Pace {
    /**
     * Seconds per kilometre, rounded to a whole second, like the server's `avgPaceSecondsPerKm`.
     * Null when there's no pace: no distance or no time.
     */
    fun secondsPerKm(durationS: Long, distanceM: Double): Long? {
        if (durationS <= 0 || distanceM <= 0.0) return null
        return (durationS * 1000.0 / distanceM).roundToLong()
    }

    /** Kilometres per hour from a pace: 3600 ÷ pace. 0 when there's no pace. */
    fun speedKmh(secondsPerKm: Long?): Double =
        if (secondsPerKm == null || secondsPerKm <= 0) 0.0 else 3600.0 / secondsPerKm
}

/** This run's pace in seconds per kilometre, or null when it has no distance or no time. */
val RunSummary.paceSecondsPerKm: Long? get() = Pace.secondsPerKm(durationS, distanceM)

/** This run's speed in km/h, worked out from its pace. 0 when it has no pace. */
val RunSummary.speedKmh: Double get() = Pace.speedKmh(paceSecondsPerKm)

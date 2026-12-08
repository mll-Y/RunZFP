package com.runz.map

/**
 * The red pulse around the runner, as on runz.site: a soft red glow, and two thin red rings that keep growing out from
 * the runner and fading, the second half a ripple behind the first. Plain Kotlin, tested on a laptop (MapPulseTest).
 *
 * The ripples come quicker as the nearest zombie comes closer, in step with the warning beeps (RunCues in app/: 100,
 * 60 and 35 m), so the map shows the danger the phone sounds (Rafiq, 8 Dec 2026).
 */
object MapPulse {
    /** How big a ring starts and ends, as a share of [RING_DP], and how strong: runz.site's `scale(.4)` to `scale(2.4)`. */
    private const val FROM = 0.4f
    private const val TO = 2.4f
    private const val START_OPACITY = 0.9f

    /** A ring at size 1, in dp. At its biggest it's 2.4 times this. */
    const val RING_DP = 30f

    /** How long one ripple takes, in milliseconds, by how close the nearest zombie is (null: none yet). */
    fun periodMs(nearestM: Double?): Long = when {
        nearestM == null || nearestM > 100.0 -> 2_400 // runz.site's pace: nothing near
        nearestM >= 60.0 -> 1_600
        nearestM >= 35.0 -> 1_100
        else -> 700 // inside the largest catch zone
    }

    /** One ring at a moment of its ripple. */
    data class Ring(val radiusDp: Float, val opacity: Float)

    /**
     * The ring [phase] of the way through its ripple (0 to 1): it grows and fades, quickly at first and slower at the
     * end, like runz.site's `ease-out`.
     */
    fun ring(phase: Float): Ring {
        val t = phase.coerceIn(0f, 1f)
        val eased = 1f - (1f - t) * (1f - t)
        return Ring(RING_DP * (FROM + (TO - FROM) * eased), START_OPACITY * (1f - eased))
    }
}

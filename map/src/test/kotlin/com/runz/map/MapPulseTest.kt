package com.runz.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The red pulse around the runner, as on runz.site, quicker as zombies come closer (Rafiq, 8 Dec 2026). */
class MapPulseTest {
    @Test
    fun theRipplesComeQuickerAsTheNearestZombieComesCloser() {
        assertEquals(2_400L, MapPulse.periodMs(null)) // runz.site's pace
        assertEquals(2_400L, MapPulse.periodMs(150.0))
        assertEquals(1_600L, MapPulse.periodMs(100.0)) // the beeps start at 100 m
        assertEquals(1_100L, MapPulse.periodMs(59.9))
        assertEquals(700L, MapPulse.periodMs(34.9)) // inside the largest catch zone
    }

    @Test
    fun aRingGrowsFromAQuarterToMoreThanTwiceItsSizeAndFadesOut() {
        val start = MapPulse.ring(0f)
        assertEquals(MapPulse.RING_DP * 0.4f, start.radiusDp, 0.01f)
        assertEquals(0.9f, start.opacity, 0.001f)
        val end = MapPulse.ring(1f)
        assertEquals(MapPulse.RING_DP * 2.4f, end.radiusDp, 0.01f)
        assertEquals(0f, end.opacity, 0.001f)
        // Ease-out: past halfway in size before halfway in time.
        assertTrue(MapPulse.ring(0.5f).radiusDp > MapPulse.RING_DP * 1.4f)
    }
}

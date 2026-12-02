package com.runz.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaceTest {
    @Test
    fun matchesTheServersDemoRuns() {
        // Divs's demo runs on the server (17 Nov 2026): durationSeconds, distanceMeters, avgPaceSecondsPerKm
        assertEquals(429L, Pace.secondsPerKm(1_800, 4_200.0))
        assertEquals(457L, Pace.secondsPerKm(2_100, 4_600.0))
        assertEquals(484L, Pace.secondsPerKm(1_500, 3_100.0))
    }

    @Test
    fun fiveMinutesPerKmIs12KmPerHour() {
        assertEquals(300L, Pace.secondsPerKm(1_500, 5_000.0))
        assertEquals(12.0, Pace.speedKmh(300), 1e-9)
    }

    @Test
    fun noDistanceOrNoTimeMeansNoPaceAndSpeed0() {
        assertNull(Pace.secondsPerKm(600, 0.0))
        assertNull(Pace.secondsPerKm(0, 1_000.0))
        assertEquals(0.0, Pace.speedKmh(null), 0.0)
    }

    @Test
    fun hardlyMovingGivesNoPace() {
        // Berk's run at his desk, 2 Dec 2026: about 6 minutes and 21 m of GPS drift showed as "285:00 /km".
        assertNull(Pace.secondsPerKm(359, 21.0))
        assertEquals(0.0, Pace.speedKmh(Pace.secondsPerKm(359, 21.0)), 0.0)
    }

    @Test
    fun aSlowWalkStillHasAPace() {
        assertEquals(1_200L, Pace.secondsPerKm(1_200, 1_000.0)) // 20:00 /km, 3 km/h
        assertEquals(1_800L, Pace.secondsPerKm(1_800, 1_000.0)) // 30:00 /km, the slowest that counts
        assertNull(Pace.secondsPerKm(1_801, 1_000.0))
    }

    @Test
    fun aRunSummaryHasPaceAndSpeedFromTheSameFormula() {
        val run = RunSummary(startedAtMs = 0, durationS = 1_500, distanceM = 5_000.0, escaped = true, zombiesEscaped = 3)
        assertEquals(300L, run.paceSecondsPerKm)
        assertEquals(12.0, run.speedKmh, 1e-9)

        val standingStill = run.copy(distanceM = 0.0)
        assertNull(standingStill.paceSecondsPerKm)
        assertEquals(0.0, standingStill.speedKmh, 0.0)
    }
}

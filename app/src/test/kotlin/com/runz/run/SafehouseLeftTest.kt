package com.runz.run

import com.runz.core.ChaseTarget
import com.runz.core.Difficulty
import com.runz.core.Fix
import com.runz.core.Geo
import org.junit.Assert.assertEquals
import org.junit.Test

/** Distance's HUD counts down the straight line to the safehouse, not the distance run. */
class SafehouseLeftTest {
    private val runner = Fix(51.4416, 5.4697, accuracyM = 8f, speedMps = null, timeMs = 0)

    @Test
    fun beforeTheFirstPositionItShowsHowFarTheSafehouseWillBe() {
        assertEquals(300.0, safehouseLeftM(target = null, runner = null, difficulty = Difficulty.Normal), 0.0)
        assertEquals(300.0, safehouseLeftM(target = null, runner = runner, difficulty = Difficulty.Hard), 0.0)
    }

    @Test
    fun thenItsTheStraightLineFromTheRunnerToTheSafehouse() {
        val safehouse = ChaseTarget("Safehouse", 51.4440, 5.4697)
        val expected = Geo.distanceM(runner.lat, runner.lon, safehouse.lat, safehouse.lon)

        assertEquals(expected, safehouseLeftM(safehouse, runner, Difficulty.Easy), 1e-9)
        assertEquals(267.0, expected, 1.0) // about 267 m north
    }
}

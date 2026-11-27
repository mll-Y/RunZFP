package com.runz.map

import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.Zombie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** The dots move smoothly from one GPS position to the next instead of jumping. */
class MapGlideTest {
    private fun fix(northM: Double, timeMs: Long = 0): Fix {
        val (lat, lon) = Geo.moveM(52.0, 5.0, eastM = 0.0, northM = northM)
        return Fix(lat, lon, accuracyM = 5f, speedMps = 3f, timeMs = timeMs)
    }

    private fun zombie(id: Int, northM: Double): Zombie {
        val (lat, lon) = Geo.moveM(52.0, 5.0, eastM = 0.0, northM = northM)
        return Zombie(id, lat, lon)
    }

    @Test
    fun theRunnerMovesPartOfTheWay() {
        val from = fix(0.0)
        val to = fix(4.0, timeMs = 1_000)
        assertEquals(0.0, Geo.distanceM(from, MapGlide.runner(from, to, 0f)!!), 0.01)
        assertEquals(1.0, Geo.distanceM(from, MapGlide.runner(from, to, 0.25f)!!), 0.01)
        assertEquals(to, MapGlide.runner(from, to, 1f))
        assertEquals(1_000L, MapGlide.runner(from, to, 0.5f)!!.timeMs) // all but the place is the new position's
    }

    @Test
    fun theRunnerJumpsWhenTheNewPlaceIsFarAway() {
        val to = fix(500.0)
        assertSame(to, MapGlide.runner(fix(0.0), to, 0.1f))
    }

    @Test
    fun withNothingBeforeOrNothingNowThereIsNothingToMove() {
        val to = fix(4.0)
        assertSame(to, MapGlide.runner(null, to, 0.5f))
        assertNull(MapGlide.runner(fix(0.0), null, 0.5f))
    }

    @Test
    fun eachZombieMovesFromWhereItWasMatchedById() {
        val from = listOf(zombie(1, 0.0), zombie(2, 100.0))
        val to = listOf(zombie(2, 90.0), zombie(1, 8.0), zombie(3, 50.0))

        val half = MapGlide.zombies(from, to, 0.5f)

        assertEquals(listOf(2, 1, 3), half.map { it.id })
        assertEquals(5.0, Geo.distanceM(half[0].lat, half[0].lon, to[0].lat, to[0].lon), 0.01) // 95 m: halfway from 100 to 90
        assertEquals(4.0, Geo.distanceM(half[1].lat, half[1].lon, from[0].lat, from[0].lon), 0.01) // 4 m: halfway from 0 to 8
        assertEquals(to[2], half[2]) // a new zombie shows in its place straight away
    }

    @Test
    fun aZombieThatMovedFarJumps() {
        val to = listOf(zombie(1, 400.0))
        assertEquals(to, MapGlide.zombies(listOf(zombie(1, 0.0)), to, 0.2f))
    }
}

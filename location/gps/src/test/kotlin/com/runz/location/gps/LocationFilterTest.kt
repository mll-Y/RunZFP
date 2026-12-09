package com.runz.location.gps

import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.LocationEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LocationFilterTest {
    private val filter = LocationFilter().apply { reset(nowMs = 0) }

    // fake position, metres away from 52.0 N 5.0 E
    private fun fix(
        timeMs: Long,
        northM: Double = 0.0,
        eastM: Double = 0.0,
        accuracyM: Float = 5f,
        speedMps: Float? = null,
    ): Fix {
        val (lat, lon) = Geo.moveM(52.0, 5.0, eastM, northM)
        return Fix(lat, lon, accuracyM, speedMps, timeMs)
    }

    private fun send(f: Fix) = filter.onFix(f, nowMs = f.timeMs)

    private fun updates(events: List<LocationEvent>) = events.filterIsInstance<LocationEvent.Update>()

    // stand still for 3 sec so the filter trusts the position
    private fun warmUp() {
        send(fix(1_000))
        send(fix(2_000))
        assertEquals(1, send(fix(3_000)).size)
    }

    // Start and accuracy

    @Test
    fun firstPositionNeedsThreeFixesThatAgree() {
        assertTrue(send(fix(1_000)).isEmpty())
        assertTrue(send(fix(2_000, northM = 3.0)).isEmpty())
        val out = updates(send(fix(3_000, northM = 6.0))).single().fix
        assertEquals(6.0, Geo.distanceM(52.0, 5.0, out.lat, out.lon), 0.01)
    }

    @Test
    fun wrongFirstFixIsForgotten() {
        // like on the emulator, first one is on another continent
        send(fix(1_000, northM = 8_000_000.0))
        assertTrue(send(fix(2_000)).isEmpty())
        assertTrue(send(fix(3_000)).isEmpty())
        val events = send(fix(4_000))
        assertEquals(1, events.size) // just the update
        val out = updates(events).single().fix
        assertEquals(0.0, Geo.distanceM(52.0, 5.0, out.lat, out.lon), 0.01)
    }

    @Test
    fun fixFromBeforeTheRunIsDropped() {
        filter.reset(nowMs = 10_000)
        // old saved positions from before the run, even 3 that agree shouldnt count
        assertTrue(filter.onFix(fix(7_000), nowMs = 10_100).isEmpty())
        assertTrue(filter.onFix(fix(8_000), nowMs = 10_100).isEmpty())
        assertTrue(filter.onFix(fix(9_000), nowMs = 10_100).isEmpty())
    }

    @Test
    fun oldCandidatesDontCountAfterAGap() {
        // 2 positions, 30 sec nothing, then it should count from 1 again
        send(fix(1_000))
        send(fix(2_000))
        assertTrue(send(fix(32_000)).isEmpty())
        assertTrue(send(fix(33_000)).isEmpty())
        assertEquals(1, send(fix(34_000)).size)
    }

    @Test
    fun slowPositionsInsideStillWork() {
        // inside the wifi position only comes every 10 sec
        assertTrue(send(fix(1_000)).isEmpty())
        assertTrue(send(fix(11_000)).isEmpty())
        assertEquals(1, send(fix(21_000)).size)
    }

    @Test
    fun fixAtTheAccuracyLimitPasses() {
        warmUp()
        assertEquals(1, send(fix(4_000, accuracyM = 40f)).size)
    }

    @Test
    fun inaccurateFixIsDropped() {
        warmUp()
        assertTrue(send(fix(4_000, accuracyM = 41f)).isEmpty())
    }

    @Test
    fun fixWithUnknownAccuracyIsDropped() {
        warmUp()
        assertTrue(send(fix(4_000, accuracyM = Float.MAX_VALUE)).isEmpty())
        assertTrue(send(fix(4_000, accuracyM = Float.NaN)).isEmpty())
    }

    @Test
    fun staleFixIsDropped() {
        warmUp()
        assertTrue(filter.onFix(fix(4_000), nowMs = 15_000).isEmpty())
        assertEquals(1, filter.onFix(fix(5_000), nowMs = 15_000).size) // exactly 10 sec old is still ok
    }

    @Test
    fun repeatedOrOlderFixIsDropped() {
        warmUp()
        assertTrue(filter.onFix(fix(3_000, northM = 1.0), nowMs = 3_100).isEmpty())
        assertTrue(filter.onFix(fix(2_500, northM = 1.0), nowMs = 3_100).isEmpty())
    }

    // Jumps

    @Test
    fun normalRunningPasses() {
        // 5 min at 3 m/s, only the first 2 get held back
        var passed = 0
        for (s in 1..300) passed += updates(send(fix(s * 1_000L, northM = 3.0 * s))).size
        assertEquals(298, passed)
    }

    @Test
    fun gpsJumpIsDropped() {
        warmUp()
        // 500m in 1 sec
        assertTrue(send(fix(4_000, northM = 500.0)).isEmpty())
        // next normal one still works
        assertEquals(1, send(fix(5_000, northM = 6.0)).size)
    }

    @Test
    fun twoInaccurateFixesDontHideAJump() {
        // used to get through with two 25m positions
        send(fix(1_000, accuracyM = 25f))
        send(fix(2_000, accuracyM = 25f))
        send(fix(3_000, accuracyM = 25f))
        assertTrue(send(fix(4_000, northM = 55.0, accuracyM = 25f, speedMps = 3f)).isEmpty())
    }

    @Test
    fun fastTravelIsNotAJumpWhenTheGpsMeasuresTheSpeed() {
        // car at 25 m/s, should freeze the chase (FR-21) and not count as losing signal
        warmUp()
        for (s in 4..60) {
            val events = send(fix(s * 1_000L, northM = 25.0 * (s - 3), speedMps = 25f))
            assertEquals(listOf(LocationEvent.Update::class), events.map { it::class })
        }
    }

    @Test
    fun fastWithoutMeasuredSpeedIsStillAJump() {
        warmUp()
        assertTrue(send(fix(4_000, northM = 25.0)).isEmpty())
    }

    @Test
    fun movesOnWhenTheOldPositionWasWrong() {
        warmUp()
        // 3 positions 5km away that agree, so the old one was wrong
        assertTrue(send(fix(4_000, northM = 5_000.0)).isEmpty())
        assertTrue(send(fix(5_000, northM = 5_003.0)).isEmpty())
        val events = send(fix(6_000, northM = 5_006.0))
        // Lost + Recovered so the 5km doesnt count as distance
        assertEquals(LocationEvent.Lost, events[0])
        assertEquals(LocationEvent.Recovered, events[1])
        val out = updates(events).single().fix
        assertEquals(5_006.0, Geo.distanceM(52.0, 5.0, out.lat, out.lon), 0.1)
    }

    // Lost and Recovered

    @Test
    fun lostOnceAfter45SecondsWithoutAGoodFix() {
        warmUp()
        assertNull(filter.onTick(nowMs = 47_999))
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 48_000))
        assertNull(filter.onTick(nowMs = 49_000)) // only once
        assertTrue(filter.isLost)
    }

    @Test
    fun lostEvenIfTheTickDidntRun() {
        // phone asleep so no timer, the next position should still give Lost
        warmUp()
        assertEquals(listOf(LocationEvent.Lost), send(fix(60_000)))
        send(fix(61_000))
        assertEquals(LocationEvent.Recovered, send(fix(62_000)).first())
    }

    @Test
    fun lostRightAwayWhenTheGpsCantWork() {
        warmUp()
        assertEquals(LocationEvent.Lost, filter.lostNow())
        assertNull(filter.lostNow()) // only once
        assertNull(filter.onTick(nowMs = 60_000))
    }

    @Test
    fun lostWhenNoFixComesAtAllAfterStart() {
        assertNull(filter.onTick(nowMs = 44_000))
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 45_000))
    }

    @Test
    fun shortTunnelIsNotLost() {
        // 30 sec without signal shouldnt pause the run
        warmUp()
        for (s in 4..33) assertNull(filter.onTick(nowMs = s * 1_000L))
        assertEquals(1, send(fix(33_000, northM = 90.0)).size) // just the update
    }

    @Test
    fun badFixesDoNotKeepTheSignalAlive() {
        warmUp()
        val events = (4..48).flatMap { s -> send(fix(s * 1_000L, accuracyM = 50f)) }
        assertEquals(listOf(LocationEvent.Lost), events)
    }

    @Test
    fun recoveredWhenTheSignalIsBack() {
        warmUp()
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 48_000))
        // 2km away is a jump normally but after losing signal we start over anyway
        assertTrue(send(fix(61_000, northM = 2_000.0)).isEmpty())
        assertTrue(send(fix(62_000, northM = 2_003.0)).isEmpty())
        val events = send(fix(63_000, northM = 2_006.0))
        assertEquals(listOf(LocationEvent.Recovered::class, LocationEvent.Update::class), events.map { it::class })
        val out = updates(events).single().fix
        assertEquals(2_006.0, Geo.distanceM(52.0, 5.0, out.lat, out.lon), 0.1)
        assertTrue(!filter.isLost)
    }

    @Test
    fun noLostWhileGoodFixesKeepComing() {
        for (s in 1..60) {
            send(fix(s * 1_000L, northM = 3.0 * s))
            assertNull(filter.onTick(nowMs = s * 1_000L))
        }
    }

    @Test
    fun resetClearsLost() {
        filter.onTick(nowMs = 45_000)
        filter.reset(nowMs = 50_000)
        assertTrue(!filter.isLost)
        send(fix(50_500))
        send(fix(51_500))
        assertEquals(1, send(fix(52_500)).size) // no Recovered after a reset
    }

    // Smoothing

    @Test
    fun smoothingCalmsSidewaysJitter() {
        // running north, GPS wobbles 8m left and right
        var worstRawM = 0.0
        var worstSmoothM = 0.0
        for (s in 1..60) {
            val wobble = if (s % 2 == 0) 8.0 else -8.0
            val out = updates(send(fix(s * 1_000L, northM = 3.0 * s, eastM = wobble))).singleOrNull()?.fix ?: continue
            if (s > 10) { // let it settle first
                val (east, _) = Geo.offsetM(52.0, 5.0, out.lat, out.lon)
                worstRawM = maxOf(worstRawM, abs(wobble))
                worstSmoothM = maxOf(worstSmoothM, abs(east))
            }
        }
        assertTrue("smoothed wobble $worstSmoothM m should be under half of $worstRawM m", worstSmoothM < worstRawM / 2)
    }

    @Test
    fun smoothingKeepsUpWithTheRunner() {
        // smoothed position shouldnt be too far behind
        var last: Fix? = null
        for (s in 1..60) updates(send(fix(s * 1_000L, northM = 3.0 * s))).singleOrNull()?.let { last = it.fix }
        val (_, north) = Geo.offsetM(52.0, 5.0, last!!.lat, last!!.lon)
        assertEquals(180.0, north, 5.0)
    }

    // Standing still

    // a phone lying still: the position wobbles up to 3 m and the GPS speed reads a little above 0
    private val wobbleM = listOf(0.0 to 0.0, 2.0 to -1.0, -1.5 to 2.5, 3.0 to 1.0, -2.0 to -3.0, 0.5 to 2.0)
    private val stillSpeeds = listOf(0.1f, 0.3f, 0.0f, 0.45f, 0.2f, 0.05f)

    private fun standStill(fromS: Int, toS: Int, northM: Double = 0.0, withSpeed: Boolean = true): List<Fix> =
        (fromS..toS).mapNotNull { s ->
            val (n, e) = wobbleM[s % wobbleM.size]
            val speed = if (withSpeed) stillSpeeds[s % stillSpeeds.size] else null
            updates(send(fix(s * 1_000L, northM = northM + n, eastM = e, speedMps = speed))).singleOrNull()?.fix
        }

    private fun metres(fixes: List<Fix>) = fixes.zipWithNext { a, b -> Geo.distanceM(a, b) }.sum()

    @Test
    fun standingStillGivesOneSpotWithSpeedZero() {
        val out = standStill(1, 120)
        val held = out.drop(8) // it takes a few seconds to be sure
        assertTrue(held.all { it.speedMps == 0f })
        assertEquals(1, held.map { it.lat to it.lon }.distinct().size)
        assertEquals(0.0, metres(held), 0.0) // two minutes at a traffic light add no distance
        val (east, north) = Geo.offsetM(52.0, 5.0, held.first().lat, held.first().lon)
        assertTrue("the spot is ${north}m N ${east}m E of where they stand", Math.hypot(north, east) < 3.0)
    }

    @Test
    fun oneHighSpeedReadingDoesntEndStandingStill() {
        val before = standStill(1, 20).last()
        val odd = updates(send(fix(21_000, speedMps = 2.0f))).single().fix
        val after = standStill(22, 30)
        assertEquals(before.lat to before.lon, odd.lat to odd.lon)
        assertTrue((after + odd).all { it.lat == before.lat && it.lon == before.lon && it.speedMps == 0f })
    }

    @Test
    fun movingOffIsFollowedWithinTwoOrThreePositions() {
        for ((mps, within) in listOf(2.5 to 2, 1.5 to 3)) {
            val filter = LocationFilter().apply { reset(nowMs = 0) }
            fun go(s: Int, northM: Double, speed: Float) =
                updates(filter.onFix(fix(s * 1_000L, northM = northM, speedMps = speed), nowMs = s * 1_000L)).single().fix
            for (s in 1..20) updates(filter.onFix(fix(s * 1_000L, speedMps = 0.1f), nowMs = s * 1_000L))
            val spot = go(21, 0.0, 0.1f)
            assertEquals(0f, spot.speedMps)
            val off = (1..within).map { go(21 + it, mps * it, mps.toFloat()) }
            assertTrue("$mps m/s: moving again within $within positions", off.last().lat > spot.lat && off.last().speedMps!! > 0f)
        }
    }

    @Test
    fun aSteadyWalkIsNeverHeld() {
        val out = (1..60).mapNotNull { s ->
            updates(send(fix(s * 1_000L, northM = 1.2 * s, speedMps = 1.2f))).singleOrNull()?.fix
        }
        assertTrue(out.none { it.speedMps == 0f })
        assertTrue(out.zipWithNext().all { (a, b) -> b.lat > a.lat })
    }

    @Test
    fun aWalkerWithoutAGpsSpeedIsNeverHeld() {
        val out = (1..60).mapNotNull { s -> updates(send(fix(s * 1_000L, northM = 1.2 * s))).singleOrNull()?.fix }
        assertTrue(out.zipWithNext().all { (a, b) -> b.lat > a.lat })
    }

    @Test
    fun withoutAGpsSpeedStandingStillTakesLongerAndLeavingTheCircleMovesOn() {
        val out = standStill(1, 40, withSpeed = false)
        assertTrue(out.take(9).zipWithNext().any { (a, b) -> a.lat != b.lat || a.lon != b.lon }) // not sure yet
        val held = out.drop(14)
        assertEquals(1, held.map { it.lat to it.lon }.distinct().size)
        assertEquals(0f, held.last().speedMps)

        // then they walk off north at 1.5 m/s, still without a GPS speed
        val walk = (1..15).map { s -> updates(send(fix((40 + s) * 1_000L, northM = 1.5 * s))).single().fix }
        val firstMove = walk.indexOfFirst { it.lat != held.last().lat }
        assertTrue("moving again after ${firstMove + 1} positions", firstMove in 0..11)
        assertTrue(walk.drop(firstMove).zipWithNext().all { (a, b) -> b.lat > a.lat })
    }

    // Real-life test, 9 Dec 2026: the runner stopped short of a supply, walked the last bit slowly, and stood on it,
    // but the run kept them where they had stopped, outside the 25 m pickup radius, so it was never picked up.
    @Test
    fun aSlowWalkAfterStoppingIsFollowed() {
        val filter = LocationFilter().apply { reset(nowMs = 0) }
        var s = 0
        fun at(northM: Double, speed: Float) =
            updates(filter.onFix(fix(++s * 1_000L, northM = northM, accuracyM = 15f, speedMps = speed), nowMs = s * 1_000L))
                .singleOrNull()?.fix
        repeat(3) { at(0.0, 0f) }
        repeat(10) { at(0.0, 0f) } // stops to look at the phone: held on that spot
        var north = 0.0
        while (north < 25.0) { north += 0.6; at(north, 0.6f) } // walks 25 m slowly to the supply
        val standing = (1..10).mapNotNull { at(25.0, 0f) }.last()
        val (_, reportedNorth) = Geo.offsetM(52.0, 5.0, standing.lat, standing.lon)
        assertTrue("shown ${25.0 - reportedNorth} m short of where they stand", 25.0 - reportedNorth < 5.0)
    }

    @Test
    fun aSlowGpsDriftWhileStandingStillDoesntMoveTheSpot() {
        val spot = standStill(1, 20).last()
        // the position drifts 12 m over 40 s while the GPS speed stays near 0
        val drifted = (1..40).map { s ->
            updates(send(fix((20 + s) * 1_000L, northM = 0.3 * s, speedMps = 0.1f))).single().fix
        }
        assertTrue(drifted.all { it.lat == spot.lat && it.lon == spot.lon })
    }
}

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

    // fake fix, offset in metres from 52.0 N 5.0 E
    private fun fix(timeMs: Long, northM: Double = 0.0, eastM: Double = 0.0, accuracyM: Float = 5f): Fix {
        val (lat, lon) = Geo.moveM(52.0, 5.0, eastM, northM)
        return Fix(lat, lon, accuracyM, speedMps = null, timeMs = timeMs)
    }

    private fun send(f: Fix) = filter.onFix(f, nowMs = f.timeMs)

    private fun updates(events: List<LocationEvent>) = events.filterIsInstance<LocationEvent.Update>()

    // standing at the start for 3 s, so the filter trusts the position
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
        // like the emulator: the first fix is on another continent, then the real ones come
        send(fix(1_000, northM = 8_000_000.0))
        assertTrue(send(fix(2_000)).isEmpty())
        assertTrue(send(fix(3_000)).isEmpty())
        val events = send(fix(4_000))
        assertEquals(1, events.size) // just the update, nothing was lost
        val out = updates(events).single().fix
        assertEquals(0.0, Geo.distanceM(52.0, 5.0, out.lat, out.lon), 0.01)
    }

    @Test
    fun fixAtTheAccuracyLimitPasses() {
        warmUp()
        assertEquals(1, send(fix(4_000, accuracyM = 25f)).size)
    }

    @Test
    fun inaccurateFixIsDropped() {
        warmUp()
        assertTrue(send(fix(4_000, accuracyM = 26f)).isEmpty())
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
        assertEquals(1, filter.onFix(fix(5_000), nowMs = 15_000).size) // exactly 10 s old still counts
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
        // 5 min at 3 m/s: only the first 2 fixes are held back for the start
        var passed = 0
        for (s in 1..300) passed += updates(send(fix(s * 1_000L, northM = 3.0 * s))).size
        assertEquals(298, passed)
    }

    @Test
    fun gpsJumpIsDropped() {
        warmUp()
        // 500 m in 1 s
        assertTrue(send(fix(4_000, northM = 500.0)).isEmpty())
        // next normal fix still works
        assertEquals(1, send(fix(5_000, northM = 6.0)).size)
    }

    @Test
    fun movesOnWhenTheOldPositionWasWrong() {
        warmUp()
        // three fixes 5 km away that agree with each other: the old position was the wrong one
        assertTrue(send(fix(4_000, northM = 5_000.0)).isEmpty())
        assertTrue(send(fix(5_000, northM = 5_003.0)).isEmpty())
        val events = send(fix(6_000, northM = 5_006.0))
        // Lost + Recovered so the run doesn't count the 5 km as distance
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
    fun lostWhenNoFixComesAtAllAfterStart() {
        assertNull(filter.onTick(nowMs = 44_000))
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 45_000))
    }

    @Test
    fun shortTunnelIsNotLost() {
        // 30 s without signal, then it comes back: the run shouldn't pause for that
        warmUp()
        for (s in 4..33) assertNull(filter.onTick(nowMs = s * 1_000L))
        assertEquals(1, send(fix(33_000, northM = 90.0)).size) // just the update, no Recovered
    }

    @Test
    fun badFixesDoNotKeepTheSignalAlive() {
        warmUp()
        for (s in 4..48) send(fix(s * 1_000L, accuracyM = 50f))
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 48_000))
    }

    @Test
    fun recoveredWhenTheSignalIsBack() {
        warmUp()
        filter.onTick(nowMs = 48_000)
        // 180 m further after a minute without signal, shouldnt count as a jump
        assertTrue(send(fix(61_000, northM = 180.0)).isEmpty())
        assertTrue(send(fix(62_000, northM = 183.0)).isEmpty())
        val events = send(fix(63_000, northM = 186.0))
        assertEquals(2, events.size)
        assertEquals(LocationEvent.Recovered, events[0])
        val out = updates(events).single().fix
        assertEquals(186.0, Geo.distanceM(52.0, 5.0, out.lat, out.lon), 0.1)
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
        // running north, GPS wobbles 8 m left/right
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
        // smoothed position shouldnt lag too far behind
        var last: Fix? = null
        for (s in 1..60) updates(send(fix(s * 1_000L, northM = 3.0 * s))).singleOrNull()?.let { last = it.fix }
        val (_, north) = Geo.offsetM(52.0, 5.0, last!!.lat, last!!.lon)
        assertEquals(180.0, north, 5.0)
    }
}

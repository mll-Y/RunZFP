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

    private fun updates(events: List<LocationEvent>) = events.filterIsInstance<LocationEvent.Update>()

    @Test
    fun firstGoodFixPassesUnchanged() {
        val events = filter.onFix(fix(1_000), nowMs = 1_000)
        assertEquals(1, events.size)
        val out = (events.single() as LocationEvent.Update).fix
        assertEquals(52.0, out.lat, 1e-9)
        assertEquals(5.0, out.lon, 1e-9)
    }

    @Test
    fun fixAtTheAccuracyLimitPasses() {
        assertEquals(1, filter.onFix(fix(1_000, accuracyM = 25f), nowMs = 1_000).size)
    }

    @Test
    fun inaccurateFixIsDropped() {
        assertTrue(filter.onFix(fix(1_000, accuracyM = 26f), nowMs = 1_000).isEmpty())
    }

    @Test
    fun fixWithUnknownAccuracyIsDropped() {
        assertTrue(filter.onFix(fix(1_000, accuracyM = Float.MAX_VALUE), nowMs = 1_000).isEmpty())
        assertTrue(filter.onFix(fix(1_000, accuracyM = Float.NaN), nowMs = 1_000).isEmpty())
    }

    @Test
    fun staleFixIsDropped() {
        assertTrue(filter.onFix(fix(1_000), nowMs = 12_000).isEmpty())
        assertEquals(1, filter.onFix(fix(2_000), nowMs = 12_000).size) // exactly 10 s old still counts
    }

    @Test
    fun repeatedOrOlderFixIsDropped() {
        filter.onFix(fix(5_000), nowMs = 5_000)
        assertTrue(filter.onFix(fix(5_000, northM = 1.0), nowMs = 5_100).isEmpty())
        assertTrue(filter.onFix(fix(4_000, northM = 1.0), nowMs = 5_100).isEmpty())
    }

    @Test
    fun normalRunningPasses() {
        // 5 min at 3 m/s, nothing should be dropped
        var passed = 0
        for (s in 1..300) passed += updates(filter.onFix(fix(s * 1_000L, northM = 3.0 * s), nowMs = s * 1_000L)).size
        assertEquals(300, passed)
    }

    @Test
    fun gpsJumpIsDropped() {
        filter.onFix(fix(1_000), nowMs = 1_000)
        // 500 m in 1 s
        assertTrue(filter.onFix(fix(2_000, northM = 500.0), nowMs = 2_000).isEmpty())
        // next normal fix still works
        assertEquals(1, filter.onFix(fix(3_000, northM = 6.0), nowMs = 3_000).size)
    }

    @Test
    fun lostOnceAfter45SecondsWithoutAGoodFix() {
        filter.onFix(fix(1_000), nowMs = 1_000)
        assertNull(filter.onTick(nowMs = 45_999))
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 46_000))
        assertNull(filter.onTick(nowMs = 47_000)) // only once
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
        filter.onFix(fix(1_000), nowMs = 1_000)
        for (s in 2..31) assertNull(filter.onTick(nowMs = s * 1_000L))
        val events = filter.onFix(fix(31_000, northM = 90.0), nowMs = 31_000)
        assertEquals(1, events.size) // just the update, no Recovered
    }

    @Test
    fun badFixesDoNotKeepTheSignalAlive() {
        filter.onFix(fix(1_000), nowMs = 1_000)
        for (s in 2..46) filter.onFix(fix(s * 1_000L, accuracyM = 50f), nowMs = s * 1_000L)
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 46_000))
    }

    @Test
    fun recoveredComesBeforeTheNextGoodFix() {
        filter.onFix(fix(1_000), nowMs = 1_000)
        filter.onTick(nowMs = 46_000)
        // 180 m further after a minute without signal, shouldnt count as a jump
        val events = filter.onFix(fix(61_000, northM = 180.0), nowMs = 61_000)
        assertEquals(2, events.size)
        assertEquals(LocationEvent.Recovered, events[0])
        val out = (events[1] as LocationEvent.Update).fix
        assertEquals(180.0, Geo.distanceM(52.0, 5.0, out.lat, out.lon), 0.1)
        assertTrue(!filter.isLost)
    }

    @Test
    fun noLostWhileGoodFixesKeepComing() {
        for (s in 1..60) {
            filter.onFix(fix(s * 1_000L, northM = 3.0 * s), nowMs = s * 1_000L)
            assertNull(filter.onTick(nowMs = s * 1_000L))
        }
    }

    @Test
    fun resetClearsLost() {
        filter.onTick(nowMs = 45_000)
        filter.reset(nowMs = 50_000)
        assertTrue(!filter.isLost)
        assertEquals(1, filter.onFix(fix(50_500), nowMs = 50_500).size)
    }

    @Test
    fun smoothingCalmsSidewaysJitter() {
        // running north, GPS wobbles 8 m left/right
        var worstRawM = 0.0
        var worstSmoothM = 0.0
        for (s in 1..60) {
            val wobble = if (s % 2 == 0) 8.0 else -8.0
            val out = updates(filter.onFix(fix(s * 1_000L, northM = 3.0 * s, eastM = wobble), nowMs = s * 1_000L))
                .single().fix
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
        for (s in 1..60) last = updates(filter.onFix(fix(s * 1_000L, northM = 3.0 * s), nowMs = s * 1_000L)).single().fix
        val (_, north) = Geo.offsetM(52.0, 5.0, last!!.lat, last.lon)
        assertEquals(180.0, north, 5.0)
    }
}

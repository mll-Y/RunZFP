package com.runz.location.gps

import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.LocationEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationFilterTest {
    private val filter = LocationFilter().apply { reset(nowMs = 0) }

    // fake position, metres away from 52.0 N 5.0 E
    private fun fix(timeMs: Long, northM: Double = 0.0, eastM: Double = 0.0, accuracyM: Float = 5f, speedMps: Float? = null): Fix {
        val (lat, lon) = Geo.moveM(52.0, 5.0, eastM, northM)
        return Fix(lat, lon, accuracyM, speedMps, timeMs)
    }

    private fun send(f: Fix) = filter.onFix(f, nowMs = f.timeMs)

    // stand still for 3 sec so the filter trusts the position
    private fun warmUp() {
        send(fix(1_000))
        send(fix(2_000))
        assertEquals(1, send(fix(3_000)).size)
    }

    // the start

    @Test
    fun firstPositionNeedsThreeInARow() {
        assertTrue(send(fix(1_000)).isEmpty())
        assertTrue(send(fix(2_000, northM = 3.0)).isEmpty())
        assertEquals(1, send(fix(3_000, northM = 6.0)).size)
    }

    @Test
    fun wrongFirstPositionIsForgotten() {
        // like on the emulator, first one is on another continent
        send(fix(1_000, northM = 8_000_000.0))
        send(fix(2_000))
        send(fix(3_000))
        val events = send(fix(4_000))
        assertEquals(1, events.size)
        assertEquals(52.0, (events[0] as LocationEvent.Update).fix.lat, 0.001)
    }

    @Test
    fun positionFromBeforeTheRunIsDropped() {
        filter.reset(nowMs = 10_000)
        assertTrue(filter.onFix(fix(7_000), nowMs = 10_000).isEmpty())
        assertTrue(filter.onFix(fix(8_000), nowMs = 10_000).isEmpty())
        assertTrue(filter.onFix(fix(9_000), nowMs = 10_000).isEmpty())
    }

    @Test
    fun slowPositionsInsideStillWork() {
        // inside the wifi position only comes every 10 sec
        assertTrue(send(fix(1_000)).isEmpty())
        assertTrue(send(fix(11_000)).isEmpty())
        assertEquals(1, send(fix(21_000)).size)
    }

    @Test
    fun tooFarApartStartsCountingAgain() {
        send(fix(1_000))
        send(fix(2_000))
        assertTrue(send(fix(20_000)).isEmpty()) // 18 sec later, counts as 1 again
        assertTrue(send(fix(21_000)).isEmpty())
        assertEquals(1, send(fix(22_000)).size)
    }

    // bad positions

    @Test
    fun accuracyLimitIs40m() {
        warmUp()
        assertEquals(1, send(fix(4_000, accuracyM = 40f)).size)
        assertTrue(send(fix(5_000, accuracyM = 41f)).isEmpty())
    }

    @Test
    fun unknownAccuracyIsDropped() {
        warmUp()
        assertTrue(send(fix(4_000, accuracyM = 999f)).isEmpty())
    }

    @Test
    fun oldPositionIsDropped() {
        warmUp()
        assertTrue(filter.onFix(fix(4_000), nowMs = 15_000).isEmpty())
        assertEquals(1, filter.onFix(fix(5_000), nowMs = 15_000).size) // exactly 10 sec old is still ok
    }

    @Test
    fun sameOrOlderPositionIsDropped() {
        warmUp()
        assertTrue(send(fix(3_000, northM = 1.0)).isEmpty())
        assertTrue(send(fix(2_500)).isEmpty())
    }

    // jumps

    @Test
    fun normalRunningPasses() {
        // 5 min at 3 m/s, only the first 2 get held back
        val passed = (1..300).count { s -> send(fix(s * 1_000L, northM = 3.0 * s)).isNotEmpty() }
        assertEquals(298, passed)
    }

    @Test
    fun gpsJumpIsDropped() {
        warmUp()
        assertTrue(send(fix(4_000, northM = 500.0)).isEmpty())
        assertEquals(1, send(fix(5_000, northM = 3.0)).size) // next normal one still works
    }

    @Test
    fun carIsNotAJumpWhenTheGpsMeasuresTheSpeed() {
        // car at 25 m/s, the chase freezes for that (FR-21)
        warmUp()
        for (s in 4..10) assertEquals(1, send(fix(s * 1_000L, northM = 25.0 * (s - 3), speedMps = 25f)).size)
    }

    @Test
    fun fastWithoutMeasuredSpeedIsAJump() {
        warmUp()
        assertTrue(send(fix(4_000, northM = 25.0)).isEmpty())
    }

    // signal lost and back

    @Test
    fun lostAfter45Sec() {
        assertNull(filter.onTick(nowMs = 44_000))
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 45_000))
    }

    @Test
    fun shortTunnelIsNotLost() {
        warmUp()
        assertNull(filter.onTick(nowMs = 33_000))
        assertEquals(1, send(fix(33_000, northM = 30.0)).size) // just the update
    }

    @Test
    fun lostOnlyOnce() {
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 45_000))
        assertNull(filter.onTick(nowMs = 50_000))
        assertNull(filter.lostNow())
    }

    @Test
    fun lostRightAwayWhenTheGpsCantWork() {
        warmUp()
        assertEquals(LocationEvent.Lost, filter.lostNow())
    }

    @Test
    fun badPositionsDontKeepTheSignalAlive() {
        warmUp()
        for (s in 4..48) send(fix(s * 1_000L, accuracyM = 50f))
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 48_000))
    }

    @Test
    fun recoveredWhenTheSignalIsBack() {
        warmUp()
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 48_000))
        // 2km away, after losing signal thats just the new start
        send(fix(60_000, northM = 2_000.0))
        send(fix(61_000, northM = 2_003.0))
        val events = send(fix(62_000, northM = 2_006.0))
        assertEquals(LocationEvent.Recovered, events[0])
        assertTrue(events[1] is LocationEvent.Update)
    }

    @Test
    fun stuckOnAWrongPositionFixesItselfAfter45Sec() {
        warmUp()
        // real positions 5km away all look like jumps
        for (s in 4..47) assertTrue(send(fix(s * 1_000L, northM = 5_000.0)).isEmpty())
        assertEquals(LocationEvent.Lost, filter.onTick(nowMs = 48_000))
        send(fix(48_000, northM = 5_000.0))
        send(fix(49_000, northM = 5_000.0))
        val events = send(fix(50_000, northM = 5_000.0))
        assertEquals(LocationEvent.Recovered, events[0])
        val (lat, _) = Geo.moveM(52.0, 5.0, 0.0, 5_000.0)
        assertEquals(lat, (events[1] as LocationEvent.Update).fix.lat, 0.0001)
    }

    @Test
    fun resetClearsLost() {
        filter.onTick(nowMs = 45_000)
        filter.reset(nowMs = 50_000)
        filter.onFix(fix(51_000), nowMs = 51_000)
        filter.onFix(fix(52_000), nowMs = 52_000)
        assertEquals(1, filter.onFix(fix(53_000), nowMs = 53_000).size) // no Recovered
    }

    // smoothing

    @Test
    fun smoothingMakesTheWobbleSmaller() {
        warmUp()
        // standing still, GPS wobbles 6m left and right
        var worst = 0.0
        for (s in 4..20) {
            val events = send(fix(s * 1_000L, eastM = if (s % 2 == 0) 6.0 else -6.0))
            val shown = (events.single() as LocationEvent.Update).fix
            if (s > 8) worst = maxOf(worst, Geo.distanceM(52.0, 5.0, shown.lat, shown.lon))
        }
        assertTrue("wobble $worst", worst < 4.5)
    }
}

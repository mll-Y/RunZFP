package com.runz.map

import com.runz.core.Fix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapCameraTest {
    private fun fix(lat: Double, lon: Double) = Fix(lat, lon, 5f, 3f, 0)

    @Test
    fun noRouteNoArea() {
        assertNull(MapCamera.bounds(emptyList()))
    }

    @Test
    fun theAreaHoldsTheWholeRoute() {
        val bounds = MapCamera.bounds(listOf(fix(52.0, 5.0), fix(52.01, 5.02), fix(51.995, 5.01)))!!
        assertEquals(51.995, bounds.south, 1e-9)
        assertEquals(52.01, bounds.north, 1e-9)
        assertEquals(5.0, bounds.west, 1e-9)
        assertEquals(5.02, bounds.east, 1e-9)
    }

    @Test
    fun aShortRouteGetsTheSmallestAreaAroundItsMiddle() {
        val bounds = MapCamera.bounds(listOf(fix(52.0, 5.0), fix(52.0002, 5.0)))!!
        assertEquals(MapCamera.MIN_SPAN_DEG, bounds.north - bounds.south, 1e-9)
        assertEquals(MapCamera.MIN_SPAN_DEG, bounds.east - bounds.west, 1e-9)
        assertEquals(52.0001, (bounds.north + bounds.south) / 2, 1e-9)
        assertEquals(5.0, (bounds.east + bounds.west) / 2, 1e-9)
    }

    @Test
    fun theMapStartsOnTheRunnerOrWhereThePhoneLastWasOrTheCountry() {
        val runner = fix(52.1, 5.1)
        val lastKnown = fix(51.4, 5.5)
        assertEquals(MapCamera.View(52.1, 5.1, MapCamera.RUN_ZOOM), MapCamera.start(runner, lastKnown))
        assertEquals(MapCamera.View(51.4, 5.5, MapCamera.RUN_ZOOM), MapCamera.start(null, lastKnown))
        assertEquals(
            MapCamera.View(MapCamera.START_LAT, MapCamera.START_LON, MapCamera.START_ZOOM),
            MapCamera.start(null, null),
        )
    }

    private val onTheRun = MapCamera.Look(MapCamera.Home.Runner)

    @Test
    fun aRunStartsFollowingTheRunnerAtTheRunZoom() {
        assertTrue(onTheRun.follows)
        assertFalse(onTheRun.away)
        assertEquals(MapCamera.RUN_ZOOM, onTheRun.zoom, 1e-9)
    }

    @Test
    fun draggingWithOneFingerLooksAroundAndStopsFollowing() {
        val looking = onTheRun.touched(MapCamera.Touch.Drag)
        assertTrue(looking.away)
        assertFalse(looking.follows)
    }

    @Test
    fun pinchingOrTwistingKeepsFollowingTheRunner() {
        assertTrue(onTheRun.touched(MapCamera.Touch.Other).follows)
    }

    @Test
    fun aPinchWhileFollowingBecomesTheRunnersZoom() {
        assertEquals(17.5, onTheRun.settled(17.5).zoom, 1e-9)
    }

    @Test
    fun zoomingWhileLookingAroundDoesNotChangeTheRunnersZoom() {
        val looking = onTheRun.settled(14.0).touched(MapCamera.Touch.Drag).settled(11.0)
        assertEquals(14.0, looking.zoom, 1e-9)
    }

    @Test
    fun theButtonGoesBackToFollowingAtTheRunnersZoom() {
        val back = onTheRun.settled(14.0).touched(MapCamera.Touch.Drag).settled(11.0).back()
        assertTrue(back.follows)
        assertFalse(back.away)
        assertEquals(14.0, back.zoom, 1e-9)
    }

    @Test
    fun onTheSummaryAnyTouchMovesOffTheWholeRouteAndTheButtonBringsItBack() {
        val summary = MapCamera.Look(MapCamera.Home.Route)
        assertFalse(summary.follows)
        assertTrue(summary.touched(MapCamera.Touch.Other).away)
        assertTrue(summary.touched(MapCamera.Touch.Drag).away)
        assertFalse(summary.touched(MapCamera.Touch.Drag).back().away)
    }

    @Test
    fun theCreateGameBoxHasNothingToGoBackTo() {
        val box = MapCamera.Look(MapCamera.Home.None)
        assertFalse(box.follows)
        assertFalse(box.touched(MapCamera.Touch.Drag).away)
        assertFalse(box.touched(MapCamera.Touch.Other).away)
    }
}

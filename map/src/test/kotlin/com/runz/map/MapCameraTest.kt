package com.runz.map

import com.runz.core.Fix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}

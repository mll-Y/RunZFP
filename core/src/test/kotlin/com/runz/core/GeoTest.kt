package com.runz.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoTest {
    @Test
    fun oneDegreeOfLatitudeIsAbout111Km() {
        assertEquals(111_195.0, Geo.distanceM(52.0, 5.0, 53.0, 5.0), 1.0)
    }

    @Test
    fun moveThenOffsetGivesTheSameMetres() {
        val (lat, lon) = Geo.moveM(52.0, 5.0, eastM = 30.0, northM = -40.0)
        val (east, north) = Geo.offsetM(52.0, 5.0, lat, lon)
        assertEquals(30.0, east, 0.01)
        assertEquals(-40.0, north, 0.01)
        assertEquals(50.0, Geo.distanceM(52.0, 5.0, lat, lon), 0.05)
    }
}

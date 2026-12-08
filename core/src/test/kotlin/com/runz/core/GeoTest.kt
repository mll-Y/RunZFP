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

    @Test
    fun theArrowPointsTheCompassWayToTheTarget() {
        fun towards(eastM: Double, northM: Double): Double {
            val (lat, lon) = Geo.moveM(52.0, 5.0, eastM, northM)
            return Geo.bearingDeg(52.0, 5.0, lat, lon)
        }
        assertEquals(0.0, towards(0.0, 300.0), 0.1) // north
        assertEquals(90.0, towards(300.0, 0.0), 0.1) // east
        assertEquals(180.0, towards(0.0, -300.0), 0.1) // south
        assertEquals(270.0, towards(-300.0, 0.0), 0.1) // west
        assertEquals(45.0, towards(1_000.0, 1_000.0), 0.1) // north-east
    }
}

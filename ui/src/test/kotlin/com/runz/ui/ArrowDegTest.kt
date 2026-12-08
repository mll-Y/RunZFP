package com.runz.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ArrowDegTest {
    @Test
    fun onANorthUpMapTheArrowPointsTheCompassWay() {
        assertEquals(45f, arrowDeg(45.0, 0f), 1e-4f)
    }

    @Test
    fun theArrowTurnsBackAsFarAsTheMapIsTurned() {
        // The goal is due east. With the map turned 90 degrees, east is straight up on the screen.
        assertEquals(0f, arrowDeg(90.0, 90f), 1e-4f)
    }

    @Test
    fun theArrowStaysBetween0And360AcrossNorth() {
        assertEquals(350f, arrowDeg(10.0, 20f), 1e-4f)
        assertEquals(10f, arrowDeg(350.0, 340f), 1e-4f)
        assertEquals(0f, arrowDeg(360.0, 0f), 1e-4f)
    }
}

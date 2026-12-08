package com.runz.map

import com.runz.map.MapPointers.Point
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two pointers to the goal on a 1000 by 2000 pixel map (Rafiq, 8 Dec 2026). */
class MapPointersTest {
    private val width = 1000f
    private val height = 2000f

    private fun place(runner: Point?, goal: Point?) =
        MapPointers.place(width, height, runner, goal, arrowInset = 100f, markerInset = 20f)

    @Test
    fun aGoalOffToTheRightPutsBothPointersOnTheRightEdgePointingRight() {
        val placed = place(runner = Point(500f, 1000f), goal = Point(5000f, 1000f))!!
        assertFalse(placed.goalOnMap)
        assertEquals(Point(900f, 1000f), placed.arrow.at)
        assertEquals(90f, placed.arrow.angleDeg, 0.01f)
        assertEquals(Point(980f, 1000f), placed.marker.at)
        assertEquals(90f, placed.marker.angleDeg, 0.01f)
    }

    @Test
    fun whileTheMapFollowsTheRunnerBothPointersPointTheSameWay() {
        // The runner in the middle, the goal up and to the left.
        val placed = place(runner = Point(500f, 1000f), goal = Point(-1500f, -1000f))!!
        assertEquals(315f, placed.arrow.angleDeg, 0.01f)
        assertEquals(placed.arrow.angleDeg, placed.marker.angleDeg, 0.01f)
    }

    @Test
    fun scrollingMovesTheArrowButTheMarkerStaysAboutTheRunner() {
        // The runner scrolled the map so they're near its bottom; the goal is far up and a little to the right.
        val placed = place(runner = Point(500f, 1900f), goal = Point(900f, -2100f))!!
        // The arrow: from the middle (500, 1000) towards the goal, so it leads the scrolling there.
        assertEquals(616.1f, placed.arrow.at.x, 0.5f) // 500 + 400 * (900 / 3100)
        assertEquals(100f, placed.arrow.at.y, 0.5f)
        // The marker: from the runner, on the top edge where the line from them to the goal leaves the map.
        assertEquals(20f, placed.marker.at.y, 0.5f)
        assertEquals(5.71f, placed.marker.angleDeg, 0.01f) // atan(400 / 4000)
    }

    @Test
    fun withTheRunnerScrolledOffTheMapTheMarkerStartsFromTheMiddleInTheirDirection() {
        val placed = place(runner = Point(500f, 5000f), goal = Point(500f, -3000f))!!
        assertEquals(Point(500f, 20f), placed.marker.at) // straight up from the middle
        assertEquals(0f, placed.marker.angleDeg, 0.01f)
    }

    @Test
    fun aGoalOnTheMapFadesThePointersOut() {
        assertTrue(place(runner = Point(500f, 1000f), goal = Point(700f, 400f))!!.goalOnMap)
    }

    @Test
    fun noGoalOrNoMapSizeMeansNoPointers() {
        assertNull(place(runner = Point(500f, 1000f), goal = null)) // Endless
        assertNull(MapPointers.place(0f, 0f, null, Point(1f, 1f), arrowInset = 100f, markerInset = 20f))
    }

    @Test
    fun beforeTheFirstFixTheMarkerFollowsTheArrow() {
        val placed = place(runner = null, goal = Point(500f, 9000f))!!
        assertEquals(180f, placed.arrow.angleDeg, 0.01f)
        assertEquals(180f, placed.marker.angleDeg, 0.01f)
    }

    @Test
    fun anglesGoClockwiseFromStraightUp() {
        assertEquals(0f, MapPointers.angleDeg(Point(0f, -1f)), 0.01f)
        assertEquals(90f, MapPointers.angleDeg(Point(1f, 0f)), 0.01f)
        assertEquals(180f, MapPointers.angleDeg(Point(0f, 1f)), 0.01f)
        assertEquals(270f, MapPointers.angleDeg(Point(-1f, 0f)), 0.01f)
    }
}

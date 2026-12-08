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

    private val all = MapPointers.Area(0f, 0f, width, height)

    private fun place(runner: Point?, goal: Point?) =
        MapPointers.place(all, runner, goal, arrowInset = 100f, markerInset = 20f)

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
        assertNull(MapPointers.place(MapPointers.Area(0f, 0f, 0f, 0f), null, Point(1f, 1f), arrowInset = 100f, markerInset = 20f))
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

    @Test
    fun theMarkerLiesFlatAlongItsEdgeAndStopsShortOfTheCorner() {
        // The line from the runner to the goal leaves the map on its right edge, 40 px below the top-right corner.
        val placed = MapPointers.place(
            all, runner = Point(500f, 1000f), goal = Point(1800f, -1600f),
            arrowInset = 100f, markerInset = 20f, markerCornerGap = 60f,
        )!!
        assertEquals(90f, placed.marker.edgeDeg) // on the right edge, lying flat along it
        assertEquals(980f, placed.marker.at.x, 0.01f)
        assertEquals(80f, placed.marker.at.y, 0.01f) // 20 + 60: slid down, away from the corner
        assertEquals(26.57f, placed.marker.angleDeg, 0.01f) // the tip still points the exact way: atan(1300 / 2600)
    }

    @Test
    fun eachEdgeHasItsOwnFlatAngle() {
        val middle = Point(500f, 1000f)
        fun edgeOf(goal: Point) = place(runner = middle, goal = goal)!!.marker.edgeDeg
        assertEquals(0f, edgeOf(Point(500f, -5000f)))
        assertEquals(90f, edgeOf(Point(9000f, 1000f)))
        assertEquals(180f, edgeOf(Point(500f, 9000f)))
        assertEquals(270f, edgeOf(Point(-9000f, 1000f)))
    }

    @Test
    fun aGoalJustOffTheEdgeWithItsNameShowingCountsAsOnTheMap() {
        val justAbove = Point(500f, -10f)
        assertFalse(place(runner = Point(500f, 1000f), goal = justAbove)!!.goalOnMap)
        val placed = MapPointers.place(
            all, Point(500f, 1000f), justAbove, arrowInset = 100f, markerInset = 20f, goalShows = all.inset(-30f),
        )!!
        assertTrue(placed.goalOnMap)
    }

    @Test
    fun aGoalHiddenUnderTheBottomBarStillHasItsPointers() {
        // The bottom 250 px are covered by the run's buttons; the goal is 20 px under their top edge.
        val area = MapPointers.Area(0f, 0f, width, height - 250f)
        val placed = MapPointers.place(area, Point(500f, 1000f), Point(900f, 1770f), arrowInset = 100f, markerInset = 20f)!!
        assertFalse(placed.goalOnMap)
        // Just above the buttons, but with half its icon behind them: still not shown, when the map asks for a clear icon.
        val clear = area.copy(bottom = area.bottom - 40f)
        val halfHidden = MapPointers.place(
            area, Point(500f, 1000f), Point(900f, 1730f), arrowInset = 100f, markerInset = 20f, goalShows = clear,
        )!!
        assertFalse(halfHidden.goalOnMap)
    }

    @Test
    fun underTheScreensTextAndButtonsThePointersStayInTheUncoveredPart() {
        // The top 300 px are covered by the run's text and the bottom 250 px by its buttons.
        val area = MapPointers.Area(0f, 300f, width, height - 250f)
        val placed = MapPointers.place(area, Point(500f, 1025f), Point(500f, -5000f), arrowInset = 100f, markerInset = 20f)!!
        assertEquals(400f, placed.arrow.at.y, 0.01f) // 300 + 100, below the text
        assertEquals(320f, placed.marker.at.y, 0.01f)
        // The goal hidden under the text at the top still counts as off the map.
        assertFalse(MapPointers.place(area, Point(500f, 1025f), Point(500f, 100f), arrowInset = 100f, markerInset = 20f)!!.goalOnMap)
    }
}

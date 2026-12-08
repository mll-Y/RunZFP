package com.runz.map

import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

/**
 * Where the two pointers to the goal (the next supply, the warehouse or the safehouse) sit on the run map, worked out
 * on the screen. Plain Kotlin with no Android code, so it can be tested on a laptop (MapPointersTest).
 *
 * - The arrow is about what's on the screen: it sits on the map's edge, on the line from the middle of the map to the
 *   goal, and points along it. Scroll the way it points and the goal comes into view.
 * - The edge marker is about the runner: it sits where the line from them to the goal leaves the map, so it moves as
 *   they move or turn. When the runner is scrolled off the map, it starts from the middle, still in their direction.
 *
 * While the map follows the runner they're in its middle, so both point the same way. Both fade out while the goal is
 * on the map (Rafiq, 8 Dec 2026).
 *
 * Screen points are pixels from the map's top-left corner, with y growing downwards, as the map reports them. They
 * already take the map's turn into account, so a twisted map needs nothing extra. The map fills the whole run screen
 * behind its text and buttons, so all of this happens in the [Area] that's left uncovered.
 */
object MapPointers {
    data class Point(val x: Float, val y: Float)

    /** The part of the map that isn't covered by the screen's text or buttons, in pixels from its top-left corner. */
    data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val middle get() = Point((left + right) / 2, (top + bottom) / 2)

        /** The area shrunk by [by] on every side. */
        fun inset(by: Float) = Area(left + by, top + by, right - by, bottom - by)

        fun contains(point: Point) = point.x in left..right && point.y in top..bottom
    }

    /**
     * One pointer: where its middle sits, which way it points ([angleDeg]), and which edge of the map it's on
     * ([edgeDeg]: 0 the top, 90 the right, 180 the bottom, 270 the left), both clockwise from straight up. The edge
     * marker lies flat along its edge, and only its tip points the exact way.
     */
    data class Pointer(val at: Point, val angleDeg: Float, val edgeDeg: Float)

    /** Both pointers, and whether the goal is on the map now, which fades them out. */
    data class Placed(val arrow: Pointer, val marker: Pointer, val goalOnMap: Boolean)

    /**
     * @param area the part of the map that shows: the pointers stay in it, and "the middle" is its middle.
     * @param runner where the runner is on the screen, also when that's off the map, or null before the first fix.
     * @param goal where the goal is on the screen, also when that's off the map, or null when there's none (Endless).
     * @param arrowInset how far in from the map's edge the arrow's middle sits; [markerInset] the same for the marker.
     * @param markerCornerGap how far the marker's middle stays from the corners, so the whole of it stays on the map:
     *  near a corner it stops there, still pointing the exact way.
     * @param goalShows where the goal counts as on the map, so the pointers fade out: [area] by default. The run map
     *  widens it a little at the screen's own edges, where the goal's icon and name already show, but not under the
     *  screen's text or buttons, where it's hidden.
     * @return null when there's no goal or no map size yet.
     */
    fun place(
        area: Area,
        runner: Point?,
        goal: Point?,
        arrowInset: Float,
        markerInset: Float,
        markerCornerGap: Float = 0f,
        goalShows: Area = area,
    ): Placed? {
        if (goal == null || area.right <= area.left || area.bottom <= area.top) return null
        val middle = area.middle
        val arrow = edge(middle, towards(middle, goal), area.inset(arrowInset)) ?: return null
        // From the runner while they're on the map, else from the middle, but always in the runner's direction.
        val from = runner?.takeIf { area.contains(it) } ?: middle
        val marker = edge(from, towards(runner ?: middle, goal), area.inset(markerInset), markerCornerGap) ?: arrow
        return Placed(arrow, marker, goalOnMap = goalShows.contains(goal))
    }

    private fun towards(from: Point, to: Point) = Point(to.x - from.x, to.y - from.y)


    /**
     * Where a line from [from] in [direction] leaves [area], which way it points, and which edge that is. Along its
     * edge it stays [cornerGap] from the corners. Null when there's no direction (the goal is exactly there) or the
     * area is empty.
     */
    internal fun edge(from: Point, direction: Point, area: Area, cornerGap: Float = 0f): Pointer? {
        if (direction.x == 0f && direction.y == 0f) return null
        val (left, top, right, bottom) = area
        if (left >= right || top >= bottom) return null
        val x = from.x.coerceIn(left, right)
        val y = from.y.coerceIn(top, bottom)
        val toSide = when {
            direction.x > 0 -> (right - x) / direction.x
            direction.x < 0 -> (left - x) / direction.x
            else -> Float.POSITIVE_INFINITY
        }
        val toTopOrBottom = when {
            direction.y > 0 -> (bottom - y) / direction.y
            direction.y < 0 -> (top - y) / direction.y
            else -> Float.POSITIVE_INFINITY
        }
        val t = min(toSide, toTopOrBottom)
        val at = Point(x + direction.x * t, y + direction.y * t)
        return if (toSide <= toTopOrBottom) {
            val y2 = slide(at.y, top + cornerGap, bottom - cornerGap)
            Pointer(Point(at.x, y2), angleDeg(direction), edgeDeg = if (direction.x > 0) 90f else 270f)
        } else {
            val x2 = slide(at.x, left + cornerGap, right - cornerGap)
            Pointer(Point(x2, at.y), angleDeg(direction), edgeDeg = if (direction.y > 0) 180f else 0f)
        }
    }

    /** [value] kept between [low] and [high], or the middle of the two when they cross (a very small map). */
    private fun slide(value: Float, low: Float, high: Float): Float =
        if (low > high) (low + high) / 2 else value.coerceIn(low, max(low, high))

    /** Clockwise from straight up, 0 up to 360. On the screen y grows downwards, so up is minus y. */
    internal fun angleDeg(direction: Point): Float =
        ((Math.toDegrees(atan2(direction.x.toDouble(), -direction.y.toDouble())) + 360.0) % 360.0).toFloat()
}

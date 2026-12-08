package com.runz.map

import com.runz.core.Fix

/**
 * Where the map looks. Plain Kotlin with no Android code, so it can be tested on a laptop (MapCameraTest).
 */
object MapCamera {
    /** Where the map starts when there is no runner yet: the whole of the Netherlands. */
    const val START_LAT = 52.2
    const val START_LON = 5.3
    const val START_ZOOM = 6.5

    /** How close the map is during a run: about a few streets around the runner. */
    const val RUN_ZOOM = 16.0

    /** Where the map looks: a place and a zoom. */
    data class View(val lat: Double, val lon: Double, val zoom: Double)

    /**
     * Where the map starts: on the [runner]; before the first GPS position of a run, where the phone last knew it
     * was ([startAt]), so the run screen doesn't open on the whole country; or else the whole of the Netherlands.
     */
    fun start(runner: Fix?, startAt: Fix?): View =
        (runner ?: startAt)?.let { View(it.lat, it.lon, RUN_ZOOM) } ?: View(START_LAT, START_LON, START_ZOOM)

    /**
     * The smallest area the summary zooms to, in degrees (about 200 m), so a very short route isn't shown at the
     * closest zoom.
     */
    const val MIN_SPAN_DEG = 0.002

    /** The edges of an area: south and north are latitudes, west and east longitudes. */
    data class Bounds(val south: Double, val west: Double, val north: Double, val east: Double)

    /**
     * The area around the whole [route], for the summary, at least [MIN_SPAN_DEG] wide and high.
     * Null when there is no route to show.
     */
    fun bounds(route: List<Fix>): Bounds? {
        if (route.isEmpty()) return null
        var south = route.minOf { it.lat }
        var north = route.maxOf { it.lat }
        var west = route.minOf { it.lon }
        var east = route.maxOf { it.lon }
        if (north - south < MIN_SPAN_DEG) {
            val middle = (north + south) / 2
            south = middle - MIN_SPAN_DEG / 2
            north = middle + MIN_SPAN_DEG / 2
        }
        if (east - west < MIN_SPAN_DEG) {
            val middle = (east + west) / 2
            west = middle - MIN_SPAN_DEG / 2
            east = middle + MIN_SPAN_DEG / 2
        }
        return Bounds(south, west, north, east)
    }

    /**
     * What the map's button brings it back to (Rafiq, 8 Dec 2026: "people want to be able to look around"): the
     * runner during a run, the whole route on the summary, and nothing in the Create Game box, which has no button.
     */
    enum class Home { Runner, Route, None }

    /** What a finger did on the map: a drag with one finger, or anything else (a pinch, a twist, a double tap). */
    enum class Touch { Drag, Other }

    /**
     * Where the map looks, against its [home]: [away] once a finger moved it off, and [zoom], how close the runner
     * likes the map while it follows them.
     */
    data class Look(val home: Home, val away: Boolean = false, val zoom: Double = RUN_ZOOM) {
        /** The map moves along with the runner. */
        val follows: Boolean get() = home == Home.Runner && !away

        /**
         * After a [touch]. During a run only a one-finger drag looks around. A pinch, a twist or a double tap zooms
         * or turns the map around the runner and it keeps following, so they don't have to find themselves again
         * (NFR-07). On the summary, any touch moves the map off the whole route.
         */
        fun touched(touch: Touch): Look = when (home) {
            Home.Runner -> if (touch == Touch.Drag) copy(away = true) else this
            Home.Route -> copy(away = true)
            Home.None -> this
        }

        /** The finger let go with the map at [zoomNow]. While the map follows the runner, that's their zoom now. */
        fun settled(zoomNow: Double): Look = if (follows) copy(zoom = zoomNow) else this

        /** The button: back on the runner at their zoom, or the whole route again. */
        fun back(): Look = copy(away = false)
    }
}

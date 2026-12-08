package com.runz.core

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Small distance helpers shared by the modules. Distances are in metres. */
object Geo {
    /** Mean radius of the Earth in metres. */
    const val EARTH_RADIUS_M = 6_371_008.8

    /** Straight-line distance over the Earth's surface between two points (the haversine formula). */
    fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun distanceM(a: Fix, b: Fix): Double = distanceM(a.lat, a.lon, b.lat, b.lon)

    /**
     * Where a point lies seen from an origin, in metres east and metres north.
     * Good enough for the short distances of a chase (a few hundred metres).
     */
    fun offsetM(originLat: Double, originLon: Double, lat: Double, lon: Double): Pair<Double, Double> {
        val east = Math.toRadians(lon - originLon) * EARTH_RADIUS_M * cos(Math.toRadians(originLat))
        val north = Math.toRadians(lat - originLat) * EARTH_RADIUS_M
        return east to north
    }

    /**
     * The compass direction from the first point to the second, in degrees: 0 is north, 90 east, 180 south and
     * 270 west. For the arrow to the next supply or the safehouse.
     */
    fun bearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val from = Math.toRadians(lat1)
        val to = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(to)
        val x = cos(from) * sin(to) - sin(from) * cos(to) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    /** The point that lies [eastM] metres east and [northM] metres north of an origin. */
    fun moveM(originLat: Double, originLon: Double, eastM: Double, northM: Double): Pair<Double, Double> {
        val lat = originLat + Math.toDegrees(northM / EARTH_RADIUS_M)
        val lon = originLon + Math.toDegrees(eastM / (EARTH_RADIUS_M * cos(Math.toRadians(originLat))))
        return lat to lon
    }
}

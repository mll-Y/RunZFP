package com.runz.chase

import java.util.Locale

/** A point on the map. */
internal data class LatLon(val lat: Double, val lon: Double)

/**
 * The prototype's geo helpers, ported as they are: its Earth radius, JavaScript's rounding, and StrictMath, the same
 * maths library Node.js uses. So the port computes the same numbers as Denzel's JavaScript (PrototypeParityTest).
 */
internal object ChaseGeo {
    private const val R = 6_371_000.0

    fun toRad(a: Double) = a * Math.PI / 180
    fun toDeg(a: Double) = a * 180 / Math.PI
    fun norm360(a: Double) = ((a % 360) + 360) % 360
    fun angleDiff(a: Double, b: Double) = ((norm360(a) - norm360(b) + 540) % 360) - 180

    /** JavaScript's Math.round: to the nearest whole number, halves up. */
    fun jsRound(x: Double): Double {
        val f = StrictMath.floor(x)
        return if (x - f >= 0.5) f + 1 else f
    }

    fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = toRad(lat2 - lat1)
        val dLon = toRad(lon2 - lon1)
        val a = StrictMath.pow(StrictMath.sin(dLat / 2), 2.0) +
            StrictMath.cos(toRad(lat1)) * StrictMath.cos(toRad(lat2)) * StrictMath.pow(StrictMath.sin(dLon / 2), 2.0)
        return R * 2 * StrictMath.atan2(StrictMath.sqrt(a), StrictMath.sqrt(1 - a))
    }

    fun bearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val y = StrictMath.sin(toRad(lon2 - lon1)) * StrictMath.cos(toRad(lat2))
        val x = StrictMath.cos(toRad(lat1)) * StrictMath.sin(toRad(lat2)) -
            StrictMath.sin(toRad(lat1)) * StrictMath.cos(toRad(lat2)) * StrictMath.cos(toRad(lon2 - lon1))
        return norm360(toDeg(StrictMath.atan2(y, x)))
    }

    /** The point [meters] away from a start point, in the direction [bearing] (degrees clockwise from north). */
    fun destination(lat: Double, lon: Double, bearing: Double, meters: Double): LatLon {
        val d = meters / R
        val b = toRad(bearing)
        val p1 = toRad(lat)
        val l1 = toRad(lon)
        val p2 = StrictMath.asin(StrictMath.sin(p1) * StrictMath.cos(d) + StrictMath.cos(p1) * StrictMath.sin(d) * StrictMath.cos(b))
        val l2 = l1 + StrictMath.atan2(
            StrictMath.sin(b) * StrictMath.sin(d) * StrictMath.cos(p1),
            StrictMath.cos(d) - StrictMath.sin(p1) * StrictMath.sin(p2),
        )
        return LatLon(toDeg(p2), toDeg(l2))
    }

    /** Mixes two directions: [w] is the weight of the new one. */
    fun blendAngle(oldA: Double, newA: Double, w: Double): Double {
        val x = (1 - w) * StrictMath.cos(toRad(oldA)) + w * StrictMath.cos(toRad(newA))
        val y = (1 - w) * StrictMath.sin(toRad(oldA)) + w * StrictMath.sin(toRad(newA))
        return norm360(toDeg(StrictMath.atan2(y, x)))
    }

    /** A number with a fixed number of decimals, the same on every phone language (for the zombies' explanations). */
    fun fmt(x: Double, decimals: Int): String = String.format(Locale.ROOT, "%.${decimals}f", x)
}

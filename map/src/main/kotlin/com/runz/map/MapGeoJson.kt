package com.runz.map

import com.runz.core.ChaseTarget
import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.Zombie
import kotlin.math.cos
import kotlin.math.sin

/**
 * Turns the run into GeoJSON, the text format MapLibre draws from.
 * Plain Kotlin with no Android code, so it can be tested on a laptop (MapGeoJsonTest).
 *
 * GeoJSON writes each point as [longitude, latitude]: longitude first, the other way round from how we say it.
 */
object MapGeoJson {
    const val EMPTY = """{"type":"FeatureCollection","features":[]}"""

    /** One point for the runner, or nothing yet. */
    fun runner(runner: Fix?): String = points(listOfNotNull(runner?.let { it.lat to it.lon }))

    /** One point per zombie. */
    fun zombies(zombies: List<Zombie>): String = points(zombies.map { it.lat to it.lon })

    /**
     * The place the runner is heading for (the next supply, the warehouse or the safehouse) with its name for the
     * label, or nothing.
     */
    fun target(target: ChaseTarget?): String {
        if (target == null) return EMPTY
        val properties = """{"name":${text(target.name)}}"""
        val point = """{"type":"Point","coordinates":${position(target.lat, target.lon)}}"""
        return """{"type":"FeatureCollection","features":[{"type":"Feature","properties":$properties,"geometry":$point}]}"""
    }

    /** The route as one line. A line needs at least two points, so before that there is nothing to draw. */
    fun route(route: List<Fix>): String {
        if (route.size < 2) return EMPTY
        val coordinates = route.joinToString(",") { position(it.lat, it.lon) }
        return """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[$coordinates]}}"""
    }

    /**
     * The catch zone: a circle [radiusM] metres around the runner, as a closed ring of [CIRCLE_POINTS] points. In
     * metres, so it's the zone's real size at every zoom. Nothing before the first fix or without a zone.
     */
    fun catchZone(runner: Fix?, radiusM: Double?): String {
        if (runner == null || radiusM == null || !(radiusM > 0)) return EMPTY
        val ring = (0..CIRCLE_POINTS).joinToString(",") { i ->
            val angle = 2 * Math.PI * (i % CIRCLE_POINTS) / CIRCLE_POINTS
            val (lat, lon) = Geo.moveM(runner.lat, runner.lon, radiusM * sin(angle), radiusM * cos(angle))
            position(lat, lon)
        }
        return """{"type":"Feature","properties":{},"geometry":{"type":"Polygon","coordinates":[[$ring]]}}"""
    }

    /** Enough points that the circle looks round on a phone. */
    private const val CIRCLE_POINTS = 48

    private fun points(points: List<Pair<Double, Double>>): String {
        val features = points.joinToString(",") { (lat, lon) ->
            """{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":${position(lat, lon)}}}"""
        }
        return """{"type":"FeatureCollection","features":[$features]}"""
    }

    private fun position(lat: Double, lon: Double) = "[$lon,$lat]"

    /** [value] as a JSON string, with quotes and backslashes escaped. */
    private fun text(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

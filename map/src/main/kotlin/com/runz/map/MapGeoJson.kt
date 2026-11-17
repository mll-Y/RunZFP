package com.runz.map

import com.runz.core.Fix
import com.runz.core.Zombie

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

    /** The route as one line. A line needs at least two points, so before that there is nothing to draw. */
    fun route(route: List<Fix>): String {
        if (route.size < 2) return EMPTY
        val coordinates = route.joinToString(",") { position(it.lat, it.lon) }
        return """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[$coordinates]}}"""
    }

    private fun points(points: List<Pair<Double, Double>>): String {
        val features = points.joinToString(",") { (lat, lon) ->
            """{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":${position(lat, lon)}}}"""
        }
        return """{"type":"FeatureCollection","features":[$features]}"""
    }

    private fun position(lat: Double, lon: Double) = "[$lon,$lat]"
}

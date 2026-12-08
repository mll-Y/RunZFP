package com.runz.map

import com.runz.core.ChaseTarget
import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.Zombie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapGeoJsonTest {
    private fun fix(lat: Double, lon: Double) = Fix(lat, lon, accuracyM = 5f, speedMps = null, timeMs = 0)

    @Test
    fun longitudeComesFirst() {
        // 52 N, 5 E is in the Netherlands. Swapped, it would be in the sea off Somalia.
        assertEquals(
            """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":[5.0,52.0]}}]}""",
            MapGeoJson.runner(fix(52.0, 5.0)),
        )
    }

    @Test
    fun beforeTheFirstFixThereIsNoRunner() {
        assertEquals(MapGeoJson.EMPTY, MapGeoJson.runner(null))
    }

    @Test
    fun oneDotPerZombie() {
        val json = MapGeoJson.zombies(listOf(Zombie(0, 52.0, 5.0), Zombie(1, 52.001, 5.002)))
        assertEquals(2, Regex("\"Point\"").findAll(json).count())
        assert("[5.002,52.001]" in json)
    }

    @Test
    fun aRouteNeedsTwoPointsToBeALine() {
        assertEquals(MapGeoJson.EMPTY, MapGeoJson.route(emptyList()))
        assertEquals(MapGeoJson.EMPTY, MapGeoJson.route(listOf(fix(52.0, 5.0))))
        assertEquals(
            """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[[5.0,52.0],[5.001,52.002]]}}""",
            MapGeoJson.route(listOf(fix(52.0, 5.0), fix(52.002, 5.001))),
        )
    }

    @Test
    fun theNextGoalIsOnePointWithItsName() {
        assertEquals(
            """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"name":"Supply 2"},"geometry":{"type":"Point","coordinates":[5.01,52.0]}}]}""",
            MapGeoJson.target(ChaseTarget("Supply 2", lat = 52.0, lon = 5.01)),
        )
        assertEquals(MapGeoJson.EMPTY, MapGeoJson.target(null)) // endless has no goal
    }

    @Test
    fun aQuoteInTheNameCantBreakTheGeoJson() {
        val json = MapGeoJson.target(ChaseTarget("Joe's \"safe\" house", lat = 52.0, lon = 5.0))
        assertTrue(json, json.contains(""""name":"Joe's \"safe\" house""""))
    }

    @Test
    fun theCatchZoneIsACircleOfItsRealSizeAroundTheRunner() {
        val runner = fix(52.0, 5.0)
        val json = MapGeoJson.catchZone(runner, 25.0)
        val points = Regex("""\[(-?[0-9.E-]+),(-?[0-9.E-]+)]""").findAll(json).map {
            it.groupValues[2].toDouble() to it.groupValues[1].toDouble() // [lon,lat]
        }.toList()
        assertTrue("\"Polygon\"" in json)
        assertTrue(points.size > 30) // round enough
        assertEquals(points.first(), points.last()) // a closed ring
        for ((lat, lon) in points) assertEquals(25.0, Geo.distanceM(52.0, 5.0, lat, lon), 0.1)
    }

    @Test
    fun noCatchZoneBeforeTheChaseKnowsIt() {
        assertEquals(MapGeoJson.EMPTY, MapGeoJson.catchZone(null, 25.0))
        assertEquals(MapGeoJson.EMPTY, MapGeoJson.catchZone(fix(52.0, 5.0), null))
    }
}

package com.runz.map

import com.runz.core.Fix
import com.runz.core.Zombie
import org.junit.Assert.assertEquals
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
}

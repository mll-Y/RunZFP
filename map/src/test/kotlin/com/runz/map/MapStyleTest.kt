package com.runz.map

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The map's style is a file in the app, so the map never opens without one. */
class MapStyleTest {
    @Test
    fun theStyleTheMapAsksForIsInTheApp() {
        assertTrue(MapStyle.TILES.startsWith("asset://"))
        val file = File("src/main/assets", MapStyle.TILES.removePrefix("asset://"))
        assertTrue("${file.path} is missing", file.isFile)
        assertTrue("the style has no fade between changes", file.readText().contains("\"transition\""))
    }
}

package com.runz.location.gpx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GpxReaderTest {
    @Test
    fun readsTheSampleRoute() {
        val fixes = SampleRoutes.load()
        assertEquals(300, fixes.size)
        assertEquals(52.0, fixes.first().lat, 1e-9)
        assertEquals(5.0, fixes.first().lon, 1e-9)
        assertEquals(1_000L, fixes[1].timeMs - fixes[0].timeMs)
        assertNull(fixes.first().speedMps)
        assertEquals(3.0f, fixes[1].speedMps!!, 0.01f)
    }

    @Test
    fun pointsWithoutTimeAreOneSecondApart() {
        val gpx = """
            <gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">
              <rte><rtept lat="1.0" lon="2.0"/><rtept lat="1.0001" lon="2.0"/></rte>
            </gpx>
        """.trimIndent()
        val fixes = GpxReader.read(gpx.byteInputStream())
        assertEquals(2, fixes.size)
        assertEquals(1_000L, fixes[1].timeMs - fixes[0].timeMs)
    }
}

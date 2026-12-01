package com.runz.run

import com.runz.core.Fix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The last known place is read only when the runner has allowed the map (Ilias, #35: only collect what you need). */
class StartSpotTest {
    private val spot = Fix(52.0, 5.0, accuracyM = 10f, speedMps = null, timeMs = 0)

    @Test
    fun withoutTheMapThePlaceIsNotRead() {
        var reads = 0
        assertNull(startSpotIfMapAllowed(mapAllowed = false) { reads++; spot })
        assertEquals(0, reads)
    }

    @Test
    fun withTheMapThePlaceIsRead() {
        assertEquals(spot, startSpotIfMapAllowed(mapAllowed = true) { spot })
    }
}

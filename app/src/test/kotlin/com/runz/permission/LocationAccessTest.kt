package com.runz.permission

import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-19: a run starts only with precise location. */
class LocationAccessTest {
    @Test
    fun onlyFineLocationCountsAsPrecise() {
        assertEquals(LocationAccess.Precise, locationAccess(fine = true, coarse = true))
        assertEquals(LocationAccess.Precise, locationAccess(fine = true, coarse = false))
        assertEquals(LocationAccess.ApproximateOnly, locationAccess(fine = false, coarse = true))
        assertEquals(LocationAccess.None, locationAccess(fine = false, coarse = false))
    }
}

package com.runz.data.privacy

import com.runz.core.Fix
import com.runz.core.RunSummary
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * One example privacy test. The project plan asks for tests "ensuring GPS routes are never uploaded or stored".
 * This one checks that the thing we store, RunSummary, has no field that could hold positions.
 *
 * TODO(Ellia): own and extend the privacy and security tests (consent, deletion, invalid or unauthorised
 *  submissions). Privacy tests live in a "privacy" test package in data and in app.
 */
class RunSummaryHasNoRouteTest {
    @Test
    fun runSummaryHasNoFieldForPositions() {
        val fields = RunSummary::class.java.declaredFields.filterNot { it.isSynthetic }
        for (field in fields) {
            assertNotEquals("${field.name} holds a GPS fix", Fix::class.java, field.type)
            assertFalse("${field.name} could hold a list of positions", Collection::class.java.isAssignableFrom(field.type))
            assertFalse("${field.name} could hold an array of positions", field.type.isArray)
            val name = field.name.lowercase()
            assertFalse("${field.name} looks like a position", listOf("lat", "lon", "route", "track", "path").any { it in name })
        }
    }
}

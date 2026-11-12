package com.runz.chase

import com.runz.core.Difficulty
import com.runz.location.gpx.SampleRoutes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Example of a trace test: a recorded route goes through the chase, fix by fix, with no phone.
 * TODO(Denzel): the trace simulator from the project plan (walking, jogging, pauses, GPS jumps)
 *  can follow this pattern with its own GPX files in chase/src/test/resources/.
 */
class TracePlaybackExampleTest {
    @Test
    fun aRunnerAt3MetresPerSecondEscapesTheFakeZombies() {
        val route = SampleRoutes.load() // made-up route at 3 m/s; the fake zombies walk at 2 m/s
        val engine = SimpleChaseEngine()
        engine.start(route.first(), Difficulty.Normal)

        val states = route.map { engine.onFix(it) }

        assertFalse(states.any { it.caught })
        assertTrue(states.last().nearestM!! > 80.0)
    }
}

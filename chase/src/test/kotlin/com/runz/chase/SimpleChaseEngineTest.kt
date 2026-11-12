package com.runz.chase

import com.runz.core.Difficulty
import com.runz.core.Fix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleChaseEngineTest {
    private fun fixAt(seconds: Int) = Fix(52.0, 5.0, 5f, 0f, seconds * 1_000L)

    @Test
    fun aRunnerWhoStandsStillGetsCaught() {
        val engine = SimpleChaseEngine()
        engine.start(fixAt(0), Difficulty.Normal)
        // 80 m away at 2 m/s, caught within 20 m: after about 30 seconds.
        assertFalse(engine.onFix(fixAt(25)).caught)
        assertTrue(engine.onFix(fixAt(31)).caught)
    }

    @Test
    fun zombiesDoNotMoveWhilePaused() {
        val engine = SimpleChaseEngine()
        engine.start(fixAt(0), Difficulty.Normal)
        val before = engine.onFix(fixAt(1)).nearestM!!

        engine.pause()
        assertEquals(before, engine.onFix(fixAt(60)).nearestM!!, 1e-9)

        engine.resume()
        // The first fix after resuming only restarts the clock; the paused minute is not counted.
        assertEquals(before, engine.onFix(fixAt(61)).nearestM!!, 1e-9)
        assertEquals(before - 2.0, engine.onFix(fixAt(62)).nearestM!!, 0.01)
    }
}

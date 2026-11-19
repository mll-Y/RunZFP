package com.runz.ui

import com.runz.core.ChaseState
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-07: the hearts show the lives left, and a lost life stays lost. */
class RedHeartsTest {
    private fun chase(livesLeft: Int, caught: Boolean = false) =
        ChaseState(zombies = emptyList(), nearestM = 50.0, caught = caught, livesLeft = livesLeft)

    @Test
    fun allHeartsBeforeTheFirstFix() {
        assertEquals(3, redHearts(null))
    }

    @Test
    fun oneHeartGoesPerLifeLost() {
        assertEquals(3, redHearts(chase(livesLeft = 3)))
        assertEquals(2, redHearts(chase(livesLeft = 2)))
        assertEquals(1, redHearts(chase(livesLeft = 1)))
        assertEquals(0, redHearts(chase(livesLeft = 0)))
    }

    @Test
    fun aHeartStaysGreyAfterTheCatchIsOver() {
        // The fix of the catch, and the fixes after it, when the zombie has backed off again.
        assertEquals(2, redHearts(chase(livesLeft = 2, caught = true)))
        assertEquals(2, redHearts(chase(livesLeft = 2, caught = false)))
    }

    @Test
    fun neverMoreHeartsThanThereAreOrFewerThanNone() {
        assertEquals(3, redHearts(chase(livesLeft = 5)))
        assertEquals(0, redHearts(chase(livesLeft = -1)))
    }
}

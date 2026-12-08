package com.runz.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-07: right after a catch, the run screen says so, with the lives left. */
class CaughtTextTest {
    @Test
    fun itSaysHowManyLivesAreLeft() {
        assertEquals("Caught! 2 lives left", caughtText(2))
        assertEquals("Caught! 1 life left", caughtText(1))
    }

    @Test
    fun theLastLifeEndsTheRunSoTheSummarySaysThatOne() {
        assertEquals("Caught!", caughtText(0))
        assertEquals("Caught!", caughtText(null))
    }
}

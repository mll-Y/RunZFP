package com.runz.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GameModeTest {
    @Test
    fun endlessIsScoredByTheTimeSurvivedInSeconds() {
        val run = RunSummary(startedAtMs = 0, durationS = 1_500, distanceM = 5_000.0, escaped = false, zombiesEscaped = 0)
        assertEquals(1_500L, run.score(GameMode.Endless))
    }

    @Test
    fun endlessHasItsOwnBoardOnTheServer() {
        assertEquals("endless", GameMode.Endless.id)
    }
}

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

    /** The server drops a score with any other board name (Divs, 8 Dec 2026). */
    @Test
    fun everyModeUsesABoardNameTheServerTakes() {
        assertEquals(setOf("endless", "safehouse", "supply_run"), GameMode.entries.map { it.id }.toSet())
        assertEquals("safehouse", GameMode.Distance.id)
        assertEquals("supply_run", GameMode.SupplyRun.id)
    }
}

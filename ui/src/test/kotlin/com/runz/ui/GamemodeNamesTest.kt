package com.runz.ui

import com.runz.core.Difficulty
import com.runz.core.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The screens name the game modes their own way. These join those names to the game modes a run starts in. */
class GamemodeNamesTest {
    @Test
    fun eachPlayableNameStartsItsGameMode() {
        assertEquals(GameMode.Endless, gameModeFor("Endless Survival"))
        assertEquals(GameMode.Endless, gameModeFor("Survival")) // Home's Create Game button opens on this one
        assertEquals(GameMode.SupplyRun, gameModeFor("Supply Run"))
        assertEquals(GameMode.Distance, gameModeFor("Safe house"))
    }

    @Test
    fun aNameWithNoGameModeYetStartsNothing() {
        assertNull(gameModeFor("Horde escape"))
    }

    @Test
    fun everyGameModeHasANameThatLeadsBackToIt() {
        GameMode.entries.forEach { mode -> assertEquals(mode, gameModeFor(gamemodeName(mode))) }
    }

    @Test
    fun theThreeDifficultyNames() {
        assertEquals(Difficulty.Easy, difficultyFor("easy"))
        assertEquals(Difficulty.Normal, difficultyFor("medium"))
        assertEquals(Difficulty.Hard, difficultyFor("hard"))
    }
}

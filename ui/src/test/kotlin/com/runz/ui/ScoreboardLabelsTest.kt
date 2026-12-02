package com.runz.ui

import com.runz.core.GameMode
import org.junit.Assert.assertEquals
import org.junit.Test

/** Each game mode has its own board with its own kind of score, so a board says which one it is. */
class ScoreboardLabelsTest {
    @Test
    fun theHeadingNamesTheGameMode() {
        assertEquals("Scoreboard · Endless Survival", scoreboardTitle(GameMode.Endless))
        assertEquals("Scoreboard · Supply Run", scoreboardTitle(GameMode.SupplyRun))
        assertEquals("Scoreboard · Safe house", scoreboardTitle(GameMode.Distance))
        assertEquals("Scoreboard", scoreboardTitle(null)) // in a preview, with no board
    }

    @Test
    fun theBoardSaysWhatItsScoresCount() {
        assertEquals("seconds survived", scoreMeaning(GameMode.Endless))
        assertEquals("metres run", scoreMeaning(GameMode.Distance))
        assertEquals("metres run", scoreMeaning(GameMode.SupplyRun))
    }

    @Test
    fun eachScoreShowsWithItsUnit() {
        assertEquals("358 s", scoreText(358, GameMode.Endless))
        assertEquals("21 m", scoreText(21, GameMode.Distance))
        assertEquals("140 m", scoreText(140, GameMode.SupplyRun))
        assertEquals("358", scoreText(358, null))
    }
}

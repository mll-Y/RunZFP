package com.runz.leaderboard

import com.runz.core.GameMode
import com.runz.core.LeaderboardEntry
import com.runz.ui.Scoreboard
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-15: what Home's Scoreboard box shows for each state of the board. */
class ScoreboardTest {
    private val board = listOf(LeaderboardEntry(1, "swift-otter-42", 1_800), LeaderboardEntry(2, "swift otter", 900))

    @Test
    fun aLoadedBoardIsShownInTheServersOrderWithTheRunnersName() {
        assertEquals(
            Scoreboard.Board(board, yourName = "swift otter"),
            LeaderboardState.Loaded(GameMode.Endless, board).toScoreboard("swift otter"),
        )
        assertEquals(
            Scoreboard.Board(board, yourName = null),
            LeaderboardState.Loaded(GameMode.Endless, board).toScoreboard(null),
        )
    }

    @Test
    fun loadingAndNotReachableAreSaidAsSuch() {
        assertEquals(Scoreboard.Loading, LeaderboardState.Loading(GameMode.Endless).toScoreboard("swift otter"))
        assertEquals(Scoreboard.Unavailable, LeaderboardState.Failed(GameMode.Endless).toScoreboard("swift otter"))
    }
}

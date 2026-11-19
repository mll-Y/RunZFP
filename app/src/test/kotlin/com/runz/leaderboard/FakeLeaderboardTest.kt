package com.runz.leaderboard

import com.runz.core.GameMode
import com.runz.core.LeaderboardEntry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FakeLeaderboardTest {
    private val leaderboard = FakeLeaderboard()

    @Test
    fun theBestScoreComesFirstWithItsRank() = runTest {
        val top = leaderboard.top(GameMode.Endless, 10)
        assertEquals(listOf("SlowAndSteady", "NightOwl", "ZombieDodger", "Sprinter22", "Rookie"), top.map { it.displayName })
        assertEquals(listOf(1, 2, 3, 4, 5), top.map { it.rank })
        assertEquals(LeaderboardEntry(rank = 1, displayName = "SlowAndSteady", score = 2_400), top.first())
    }

    @Test
    fun givesNoMoreThanTheLimit() = runTest {
        assertEquals(listOf("SlowAndSteady", "NightOwl"), leaderboard.top(GameMode.Endless, 2).map { it.displayName })
    }

    @Test
    fun keepsOnlyEachPlayersBestScoreLikeTheServer() = runTest {
        leaderboard.submit("Rookie", 300, GameMode.Endless) // lower than Rookie's 420: changes nothing
        assertEquals(420L, leaderboard.top(GameMode.Endless, 10).single { it.displayName == "Rookie" }.score)

        leaderboard.submit("Rookie", 3_000, GameMode.Endless) // a new best: now first
        assertEquals(LeaderboardEntry(rank = 1, displayName = "Rookie", score = 3_000), leaderboard.top(GameMode.Endless, 10).first())

        leaderboard.submit("NewRunner", 600, GameMode.Endless) // a new player joins the board
        assertEquals(6, leaderboard.top(GameMode.Endless, 10).size)
    }
}

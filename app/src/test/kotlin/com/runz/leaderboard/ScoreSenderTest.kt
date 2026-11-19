package com.runz.leaderboard

import com.runz.core.GameMode
import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
import com.runz.core.RunSummary
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Sending a finished run's score. Each test uses its own TestScope, which fails the test if a send crashes. */
class ScoreSenderTest {
    private val run = RunSummary(startedAtMs = 0, durationS = 1_500, distanceM = 4_000.0, escaped = false, zombiesEscaped = 0)

    @Test
    fun sendsTheTimeSurvivedUnderTheRunnersDisplayName() = runTest {
        val board = FakeLeaderboard(sample = emptyMap())
        ScoreSender(board, displayName = { "Raf" }, scope = this).send(run)
        runCurrent()

        assertEquals(listOf(LeaderboardEntry(rank = 1, displayName = "Raf", score = 1_500)), board.top(GameMode.Endless, 10))
    }

    @Test
    fun sendsNothingWithoutADisplayName() = runTest {
        val board = FakeLeaderboard(sample = emptyMap())
        ScoreSender(board, displayName = { null }, scope = this).send(run)
        ScoreSender(board, displayName = { "  " }, scope = this).send(run)
        runCurrent()

        assertTrue(board.top(GameMode.Endless, 10).isEmpty())
    }

    @Test
    fun aSendThatFailsDoesntCrash() = runTest {
        val offline = object : Leaderboard {
            override suspend fun top(mode: GameMode, limit: Int): List<LeaderboardEntry> = throw IOException("no route to host")
            override suspend fun submit(displayName: String, score: Long, mode: GameMode) = throw IOException("no route to host")
        }
        ScoreSender(offline, displayName = { "Raf" }, scope = this).send(run)
        runCurrent() // if the IOException got out, runTest would fail here
    }
}

package com.runz.leaderboard

import com.runz.core.GameMode
import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
import com.runz.core.RunSummary
import com.runz.ui.ShareStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Sharing a finished run's score: the summary's "share run data" button. Each test uses its own TestScope, which
 * fails the test if a send crashes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScoreSenderTest {
    private val run = RunSummary(startedAtMs = 0, durationS = 1_500, distanceM = 4_000.0, escaped = false, zombiesEscaped = 0)

    /** A leaderboard that counts what it's sent, and can be switched off like a server that can't be reached. */
    private class CountingBoard(var online: Boolean = true) : Leaderboard {
        val sent = mutableListOf<Triple<String, Long, GameMode>>()
        override suspend fun top(mode: GameMode, limit: Int): List<LeaderboardEntry> = emptyList()
        override suspend fun submit(displayName: String, score: Long, mode: GameMode) {
            if (!online) throw IOException("no route to host")
            sent += Triple(displayName, score, mode)
        }
    }

    @Test
    fun sendsTheTimeSurvivedUnderTheRunnersDisplayName() = runTest {
        val board = FakeLeaderboard(sample = emptyMap())
        val scores = ScoreSender(board, displayName = { "Raf" }, scope = this)
        assertTrue(scores.share(run))
        runCurrent()

        assertEquals(listOf(LeaderboardEntry(rank = 1, displayName = "Raf", score = 1_500)), board.top(GameMode.Endless, 10))
        assertEquals(ScoreSender.Share(run.runId, ShareStatus.Shared), scores.latest.value)
    }

    @Test
    fun nothingIsSentUntilTheRunnerShares() = runTest {
        val board = CountingBoard()
        val scores = ScoreSender(board, displayName = { "Raf" }, scope = this)
        runCurrent()

        assertTrue(board.sent.isEmpty())
        assertNull(scores.latest.value)
        assertEquals(ShareStatus.Ready, shareStatus(run, "Raf", scores.latest.value))
    }

    @Test
    fun sendsNothingWithoutADisplayName() = runTest {
        val board = CountingBoard()
        assertFalse(ScoreSender(board, displayName = { null }, scope = this).share(run))
        assertFalse(ScoreSender(board, displayName = { "  " }, scope = this).share(run))
        runCurrent()

        assertTrue(board.sent.isEmpty())
        // The button then asks for a name instead.
        assertEquals(ShareStatus.NeedsName, shareStatus(run, null, latest = null))
        assertEquals(ShareStatus.NeedsName, shareStatus(run, "  ", latest = null))
    }

    @Test
    fun aRunIsSentOnlyOnce() = runTest {
        val board = CountingBoard()
        val scores = ScoreSender(board, displayName = { "Raf" }, scope = this)

        assertTrue(scores.share(run))
        assertFalse(scores.share(run)) // a second tap while it's being sent
        assertEquals(ShareStatus.Sending, shareStatus(run, "Raf", scores.latest.value))
        runCurrent()
        assertFalse(scores.share(run)) // and once it's sent
        runCurrent()

        assertEquals(listOf(Triple("Raf", 1_500L, GameMode.Endless)), board.sent)
        assertEquals(ShareStatus.Shared, shareStatus(run, "Raf", scores.latest.value))
    }

    @Test
    fun aSendThatFailsDoesntCrashAndCanBeTriedAgain() = runTest {
        val board = CountingBoard(online = false)
        val scores = ScoreSender(board, displayName = { "Raf" }, scope = this)

        scores.share(run)
        runCurrent() // if the IOException got out, runTest would fail here
        assertEquals(ShareStatus.Failed, shareStatus(run, "Raf", scores.latest.value))

        board.online = true
        assertTrue(scores.share(run)) // the runner taps again
        runCurrent()
        assertEquals(listOf(Triple("Raf", 1_500L, GameMode.Endless)), board.sent)
        assertEquals(ShareStatus.Shared, shareStatus(run, "Raf", scores.latest.value))
    }

    @Test
    fun theNextRunStartsUnshared() = runTest {
        val scores = ScoreSender(CountingBoard(), displayName = { "Raf" }, scope = this)
        scores.share(run)
        runCurrent()

        val next = run.copy(runId = "the-next-run", durationS = 90)
        assertEquals(ShareStatus.Ready, shareStatus(next, "Raf", scores.latest.value))
        assertEquals(ShareStatus.Shared, shareStatus(run, "Raf", scores.latest.value))
    }

    @Test
    fun aSlowSendOfAnOlderRunDoesntChangeTheNewRunsStatus() = runTest {
        val firstAnswer = CompletableDeferred<Unit>()
        val board = object : Leaderboard {
            var calls = 0
            override suspend fun top(mode: GameMode, limit: Int): List<LeaderboardEntry> = emptyList()
            override suspend fun submit(displayName: String, score: Long, mode: GameMode) {
                if (calls++ == 0) firstAnswer.await() // the first run's send hangs until the server answers
            }
        }
        val scores = ScoreSender(board, displayName = { "Raf" }, scope = this)
        val next = run.copy(runId = "the-next-run", durationS = 90)

        scores.share(run)
        runCurrent()
        scores.share(next) // play again, finish, share: before the first send is back
        runCurrent()
        firstAnswer.complete(Unit)
        runCurrent()

        assertEquals(ScoreSender.Share("the-next-run", ShareStatus.Shared), scores.latest.value)
    }

    @Test
    fun aSharedRunStaysSharedWhenTheNameIsRemoved() {
        val latest = ScoreSender.Share(run.runId, ShareStatus.Shared)
        assertEquals(ShareStatus.Shared, shareStatus(run, null, latest))
    }
}

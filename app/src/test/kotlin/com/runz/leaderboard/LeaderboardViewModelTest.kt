package com.runz.leaderboard

import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
import com.runz.core.Score
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** The leaderboard screen's data, on a laptop. The view model runs on a test dispatcher in place of the main thread. */
@OptIn(ExperimentalCoroutinesApi::class)
class LeaderboardViewModelTest {
    private lateinit var main: TestDispatcher

    @Before
    fun useTestMain() {
        main = StandardTestDispatcher()
        Dispatchers.setMain(main)
    }

    @After
    fun resetTheMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun opensRankedByTimeSurvived() = runTest(main) {
        val viewModel = LeaderboardViewModel(FakeLeaderboard())
        assertEquals(LeaderboardState.Loading(Score.TimeSurvived), viewModel.state.value)

        runCurrent()
        val state = viewModel.state.value as LeaderboardState.Loaded
        assertEquals(Score.TimeSurvived, state.score)
        assertEquals("SlowAndSteady", state.entries.first().nickname)
    }

    @Test
    fun anotherScoreLoadsThatRanking() = runTest(main) {
        val viewModel = LeaderboardViewModel(FakeLeaderboard())
        runCurrent()

        viewModel.show(Score.Distance)
        assertEquals(LeaderboardState.Loading(Score.Distance), viewModel.state.value)
        runCurrent()
        val state = viewModel.state.value as LeaderboardState.Loaded
        assertEquals(Score.Distance, state.score)
        assertEquals("NightOwl", state.entries.first().nickname)
    }

    @Test
    fun saysSoWhenTheServerCantBeReachedAndCanTryAgain() = runTest(main) {
        val server = FlakyLeaderboard(failures = 1)
        val viewModel = LeaderboardViewModel(server)
        runCurrent()
        assertEquals(LeaderboardState.Failed(Score.TimeSurvived), viewModel.state.value)

        viewModel.show(Score.TimeSurvived) // try again
        runCurrent()
        assertEquals(LeaderboardState.Loaded(Score.TimeSurvived, emptyList()), viewModel.state.value)
    }

    @Test
    fun onlyTheLatestScoreIsShown() = runTest(main) {
        val slow = SlowLeaderboard()
        val viewModel = LeaderboardViewModel(slow)
        runCurrent()

        viewModel.show(Score.Escaped)
        viewModel.show(Score.Distance) // tapped another tab before Escaped came back
        runCurrent()
        slow.answer(Score.TimeSurvived, listOf(entry("Old")))
        slow.answer(Score.Escaped, listOf(entry("Old")))
        slow.answer(Score.Distance, listOf(entry("New")))
        runCurrent()

        assertEquals(LeaderboardState.Loaded(Score.Distance, listOf(entry("New"))), viewModel.state.value)
    }

    private fun entry(nickname: String) = LeaderboardEntry(nickname, timeSurvivedS = 60, escaped = false, distanceM = 100.0)

    /** Fails the first [failures] times, like a server that can't be reached without the VPN. */
    private class FlakyLeaderboard(private var failures: Int) : Leaderboard {
        override suspend fun top(score: Score, limit: Int): List<LeaderboardEntry> {
            if (failures-- > 0) throw IOException("no route to host")
            return emptyList()
        }
    }

    /** Answers only when the test says so, one answer per score. */
    private class SlowLeaderboard : Leaderboard {
        private val answers = Score.entries.associateWith { CompletableDeferred<List<LeaderboardEntry>>() }

        fun answer(score: Score, entries: List<LeaderboardEntry>) {
            answers.getValue(score).complete(entries)
        }

        override suspend fun top(score: Score, limit: Int): List<LeaderboardEntry> = answers.getValue(score).await()
    }
}

package com.runz.leaderboard

import com.runz.core.GameMode
import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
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
    fun opensOnTheEndlessBoard() = runTest(main) {
        val viewModel = LeaderboardViewModel(FakeLeaderboard())
        assertEquals(LeaderboardState.Loading(GameMode.Endless), viewModel.state.value)

        runCurrent()
        val state = viewModel.state.value as LeaderboardState.Loaded
        assertEquals(GameMode.Endless, state.mode)
        assertEquals(LeaderboardEntry(rank = 1, displayName = "SlowAndSteady", score = 2_400), state.entries.first())
    }

    @Test
    fun saysSoWhenTheServerCantBeReachedAndCanTryAgain() = runTest(main) {
        val server = FlakyLeaderboard(failures = 1)
        val viewModel = LeaderboardViewModel(server)
        runCurrent()
        assertEquals(LeaderboardState.Failed(GameMode.Endless), viewModel.state.value)

        viewModel.show(GameMode.Endless) // try again
        runCurrent()
        assertEquals(LeaderboardState.Loaded(GameMode.Endless, emptyList()), viewModel.state.value)
    }

    @Test
    fun onlyTheLatestLoadIsShown() = runTest(main) {
        val slow = SlowLeaderboard()
        val viewModel = LeaderboardViewModel(slow) // the first load
        runCurrent()
        viewModel.show(GameMode.Endless) // "try again" tapped while the first load is still going
        runCurrent()

        slow.loads.last().complete(listOf(entry("New"))) // the latest load answers first
        slow.loads.first().complete(listOf(entry("Old"))) // the first one answers late
        runCurrent()

        assertEquals(LeaderboardState.Loaded(GameMode.Endless, listOf(entry("New"))), viewModel.state.value)
    }

    private fun entry(name: String) = LeaderboardEntry(rank = 1, displayName = name, score = 60)

    /** Fails the first [failures] times, like a server that can't be reached without internet. */
    private class FlakyLeaderboard(private var failures: Int) : Leaderboard {
        override suspend fun top(mode: GameMode, limit: Int): List<LeaderboardEntry> {
            if (failures-- > 0) throw IOException("no route to host")
            return emptyList()
        }

        override suspend fun submit(displayName: String, score: Long, mode: GameMode) = Unit
    }

    /** Answers each load only when the test says so, through [loads]: one per load that reached the server. */
    private class SlowLeaderboard : Leaderboard {
        val loads = mutableListOf<CompletableDeferred<List<LeaderboardEntry>>>()

        override suspend fun top(mode: GameMode, limit: Int): List<LeaderboardEntry> =
            CompletableDeferred<List<LeaderboardEntry>>().also { loads += it }.await()

        override suspend fun submit(displayName: String, score: Long, mode: GameMode) = Unit
    }
}

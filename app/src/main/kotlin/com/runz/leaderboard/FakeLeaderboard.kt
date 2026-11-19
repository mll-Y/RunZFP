package com.runz.leaderboard

import com.runz.core.GameMode
import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A fake Leaderboard with made-up runners, until the app talks to Divs's server. Like the server, it ranks by score,
 * best first, and keeps only each player's best score per game mode. (The server knows a player by their device,
 * the fake by their display name.)
 */
class FakeLeaderboard(sample: Map<String, Long> = SAMPLE) : Leaderboard {
    private val lock = Mutex()
    private val boards = mutableMapOf(GameMode.Endless to sample.toMutableMap())

    override suspend fun top(mode: GameMode, limit: Int): List<LeaderboardEntry> = lock.withLock {
        boards[mode].orEmpty().entries
            .sortedByDescending { it.value }
            .take(limit)
            .mapIndexed { index, (name, score) -> LeaderboardEntry(rank = index + 1, displayName = name, score = score) }
    }

    override suspend fun submit(displayName: String, score: Long, mode: GameMode) {
        lock.withLock {
            val board = boards.getOrPut(mode) { mutableMapOf() }
            board[displayName] = maxOf(score, board[displayName] ?: score)
        }
    }

    companion object {
        /** Made-up display names and endless scores (seconds survived), not real runners. */
        val SAMPLE = mapOf(
            "SlowAndSteady" to 2_400L,
            "NightOwl" to 1_920L,
            "ZombieDodger" to 1_500L,
            "Sprinter22" to 1_140L,
            "Rookie" to 420L,
        )
    }
}

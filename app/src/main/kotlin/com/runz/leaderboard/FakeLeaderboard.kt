package com.runz.leaderboard

import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
import com.runz.core.Score

/**
 * A fake Leaderboard with made-up runners, so the leaderboard screen can be built before Divs's endpoint is ready.
 * The real order comes from the server. For Escaped the fake puts the escaped runs first, then the longest time.
 */
class FakeLeaderboard(private val entries: List<LeaderboardEntry> = SAMPLE) : Leaderboard {
    override suspend fun top(score: Score, limit: Int): List<LeaderboardEntry> {
        val order = when (score) {
            Score.TimeSurvived -> compareByDescending<LeaderboardEntry> { it.timeSurvivedS }
            Score.Escaped -> compareByDescending<LeaderboardEntry> { it.escaped }.thenByDescending { it.timeSurvivedS }
            Score.Distance -> compareByDescending<LeaderboardEntry> { it.distanceM }
        }
        return entries.sortedWith(order).take(limit)
    }

    companion object {
        /** Made-up nicknames and scores, not real runners. */
        val SAMPLE = listOf(
            LeaderboardEntry("NightOwl", timeSurvivedS = 1_920, escaped = true, distanceM = 5_400.0),
            LeaderboardEntry("Sprinter22", timeSurvivedS = 1_140, escaped = false, distanceM = 4_100.0),
            LeaderboardEntry("SlowAndSteady", timeSurvivedS = 2_400, escaped = false, distanceM = 4_800.0),
            LeaderboardEntry("ZombieDodger", timeSurvivedS = 1_500, escaped = true, distanceM = 3_900.0),
            LeaderboardEntry("Rookie", timeSurvivedS = 420, escaped = false, distanceM = 950.0),
        )
    }
}

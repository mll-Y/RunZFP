package com.runz.core

/**
 * What the leaderboard is ranked by (FR-15). Which one a game mode uses is still open (Denzel's game modes,
 * Divs's server), so the app can show any of the three.
 */
enum class Score {
    /** The longest time survived first. */
    TimeSurvived,

    /** The runs that escaped first. */
    Escaped,

    /** The longest distance first. */
    Distance,
}

/**
 * One line on the leaderboard. Scores only, never a route or a position (Ellia's rules), and all three scores are
 * always there, whichever one it's ranked by.
 *
 * @property nickname set by the runner. Setting it is how the runner agrees to be on the leaderboard
 *  (Rafiq, 17 Nov 2026), so a runner without a nickname isn't on it.
 * @property timeSurvivedS running time in seconds, without pauses, the same as RunSummary.durationS.
 */
data class LeaderboardEntry(
    val nickname: String,
    val timeSurvivedS: Long,
    val escaped: Boolean,
    val distanceM: Double,
)

/** The leaderboard on the server. Owner: Divs. Until his endpoint is ready, the app uses FakeLeaderboard (app/). */
interface Leaderboard {
    /**
     * The best [limit] entries ranked by [score], best first. The server decides the order.
     * May throw when the server can't be reached (for example without the VPN), and the screen then says so.
     */
    suspend fun top(score: Score, limit: Int): List<LeaderboardEntry>
}

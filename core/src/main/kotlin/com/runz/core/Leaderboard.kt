package com.runz.core

/**
 * One line on a leaderboard, as Divs's server gives it: already ranked, best first.
 * A display name and a score only, never a route or a position (Ellia's rules).
 *
 * @property displayName set by the runner. Setting it is how the runner agrees to be on the leaderboard
 *  (Rafiq, 17 Nov 2026), so a runner without one isn't on it.
 * @property score the number for this board's game mode, worked out on the phone (see [GameMode]).
 */
data class LeaderboardEntry(
    val rank: Int,
    val displayName: String,
    val score: Long,
)

/**
 * The leaderboards on Divs's server (FR-15): one board per game mode, with one score per player on each.
 * Owners: Raf and Divs. Until the app talks to the server, it uses FakeLeaderboard (app/).
 *
 * Both calls may throw when the server can't be reached, for example without the VPN.
 */
interface Leaderboard {
    /** The best [limit] entries on [mode]'s board, in the server's order. */
    suspend fun top(mode: GameMode, limit: Int): List<LeaderboardEntry>

    /**
     * Sends [score] to [mode]'s board under [displayName]. The server keeps each player's best score per game mode,
     * so every finished run can be sent without checking whether it's a new best.
     */
    suspend fun submit(displayName: String, score: Long, mode: GameMode)
}

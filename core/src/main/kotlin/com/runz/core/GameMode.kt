package com.runz.core

/**
 * A game mode, with the name of its board on the server's leaderboard (one board per game mode, Divs's server).
 * Denzel's prototype (chase/prototype) has three: DISTANCE, ENDLESS and SUPPLY_RUN. Only endless is in the MVP.
 *
 * @property id the board's name on the server, Denzel's name in lower case.
 */
enum class GameMode(val id: String) {
    /** Endless survival: no timer, and only being caught too many times ends it. */
    Endless("endless"),
}

/**
 * The score this run puts on [mode]'s board. It's worked out on the phone, and the server takes it as it is.
 *
 * Endless: time survived in whole seconds, without pauses, the time the run summary shows.
 * TODO(Denzel): the score is a game rule, so check this one and give one for each mode you add.
 */
fun RunSummary.score(mode: GameMode): Long = when (mode) {
    GameMode.Endless -> durationS
}

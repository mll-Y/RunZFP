package com.runz.core

/**
 * A game mode, with the name of its board on the server's leaderboard (one board per game mode, Divs's server).
 * Denzel's prototype has three: distance, endless and supply run.
 *
 * @property id the board's name on the server, Denzel's name in lower case.
 */
enum class GameMode(val id: String) {
    /** Reach the selected distance before losing all lives. */
    Distance("distance"),
    /** Endless survival: no timer, and only being caught too many times ends it. */
    Endless("endless"),
    /** Collect the supply caches (3, 5 or 10, by difficulty), then reach the warehouse. */
    SupplyRun("supply_run"),
}

/**
 * The score this run puts on [mode]'s board. It's worked out on the phone, and the server takes it as it is.
 *
 * Endless: time survived in whole seconds. Distance and Supply Run: metres travelled.
 */
fun RunSummary.score(mode: GameMode): Long = when (mode) {
    GameMode.Distance -> distanceM.toLong()
    GameMode.Endless -> durationS
    GameMode.SupplyRun -> distanceM.toLong()
}

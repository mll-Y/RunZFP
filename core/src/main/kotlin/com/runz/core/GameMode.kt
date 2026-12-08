package com.runz.core

/**
 * A game mode, with the name of its board on the server's leaderboard (one board per game mode, Divs's server).
 * Denzel's prototype has three: distance (now the safehouse), endless and supply run.
 *
 * @property id the board's name on the server. The server takes only "endless", "safehouse" and "supply_run" and
 *  drops a score with any other name (Divs, 8 Dec 2026, after Ilias's security tests).
 */
enum class GameMode(val id: String) {
    /**
     * Reach the safehouse, 300 m from the start, before losing all lives (Denzel, 7 Dec 2026). Its board is
     * "safehouse": until 8 Dec 2026 it was "distance", which the server now drops.
     */
    Distance("safehouse"),
    /** Endless survival: no timer, and only being caught too many times ends it. */
    Endless("endless"),
    /** Collect the 5 supply caches (1, 2 or 5 km from the start, by difficulty), then reach the warehouse. */
    SupplyRun("supply_run"),
}

/**
 * The score this run puts on [mode]'s board. It's worked out on the phone, and the server takes it as it is.
 *
 * Endless: time survived in whole seconds. Distance and Supply Run: metres travelled. Distance still counts the
 * metres run now that it ends at a safehouse 300 m away (Rafiq, 7 Dec 2026).
 */
fun RunSummary.score(mode: GameMode): Long = when (mode) {
    GameMode.Distance -> distanceM.toLong()
    GameMode.Endless -> durationS
    GameMode.SupplyRun -> distanceM.toLong()
}

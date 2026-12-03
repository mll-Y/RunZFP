package com.runz.chase

/**
 * The chase's fixed limits, ported from Denzel's prototype (`SAFE` in chase/prototype/zombie-ai-js/runz-chase-engine.js).
 * Only the ones endless uses.
 */
internal object Safe {
    const val RUN_MAX_KMH = 22.0 // FR-21: faster than this for PAUSE_DEBOUNCE_S = bike or car, so the chase freezes
    const val RESUME_BELOW_KMH = 18.0 // and goes on below this, so it doesn't flicker around the limit
    const val PAUSE_DEBOUNCE_S = 5.0
    const val ZOMBIE_ABS_MAX_KMH = 16.0 // no zombie is ever faster than this
    const val MIN_SPAWN_DIST_M = 80.0 // never spawn on top of the runner
    const val MAX_SPAWN_DIST_M = 200.0
    const val STOPPED_BELOW_KMH = 1.5 // the runner is waiting, at a traffic light for example
    const val STOPPED_AFTER_S = 5.0
    const val HOLD_DIST_M = 35.0 // while the runner stands still, zombies stop this far away
    const val MAX_JUMP_M = 50.0 // a fix this far from the last one AND faster than MAX_JUMP_KMH is a GPS glitch
    const val MAX_JUMP_KMH = 40.0
    const val JUMP_ACCEPT_FIXES = 3 // a jump counts as real once this many fixes in a row agree
    const val MAX_GPS_ACCURACY_M = 40.0 // a worse fix freezes everything (no unfair catches)
    const val CATCH_MIN_M = 20.0 // NFR-09: catch zone = 2.5 x GPS accuracy, between 20 and 35 m
    const val CATCH_MAX_M = 35.0
    const val CATCH_ACCURACY_FACTOR = 2.5
    const val CATCH_CONFIRM_UPDATES = 2 // inside the zone on 2 fixes in a row (ignores a single GPS jump)
    const val RETREAT_DIST_M = 80.0
    const val LIVES = 3 // FR-07: 3 catches end the run
    const val FAR_DESPAWN_M = 400.0 // zombies this far away are removed (new ones keep coming from other sides)
    const val IDLE_KMH = 2.5 // idle zombies shamble toward the runner
}

/** One game mode's setup (Denzel's `DIFFICULTY` levels and `ENDLESS_CONFIG`). */
internal data class ChaseConfig(
    val graceS: Double,
    val baseKmH: Double,
    val maxKmH: Double,
    val boostPer100m: Double,
    val aggroM: Double,
    val loseMarginM: Double,
    val searchS: Double,
    val startZombies: Int,
    val maxZombies: Int,
    val spawnEveryS: Double,
    val lookaheadS: Double,
    val minConfidence: Double,
    val goalM: Double? = null,
)

internal fun configFor(difficulty: com.runz.core.Difficulty): ChaseConfig = when (difficulty) {
    com.runz.core.Difficulty.Easy -> ChaseConfig(30.0, 5.0, 9.0, 2.0, 30.0, 30.0, 15.0, 1, 3, 150.0, 4.0, 0.6, 1_000.0)
    com.runz.core.Difficulty.Normal -> ChaseConfig(20.0, 7.0, 12.0, 4.0, 70.0, 20.0, 20.0, 1, 5, 100.0, 8.0, 0.45, 1_500.0)
    com.runz.core.Difficulty.Hard -> ChaseConfig(5.0, 9.0, 15.0, 6.0, 100.0, 20.0, 30.0, 2, 8, 60.0, 15.0, 0.3, 2_000.0)
}

/**
 * Endless has no difficulty choice and no timer: one fixed setup that gets harder the longer you survive
 * (one more zombie every 90 s up to 12, and zombies gain up to +3 km/h over 30 minutes).
 */
internal val ENDLESS = ChaseConfig(
    graceS = 20.0, baseKmH = 7.0, maxKmH = 12.0, boostPer100m = 4.0, aggroM = 70.0, loseMarginM = 25.0, searchS = 20.0,
    startZombies = 1, maxZombies = 12, spawnEveryS = 90.0, lookaheadS = 10.0, minConfidence = 0.4,
)

/**
 * How many supplies a Supply Run has, by difficulty (Denzel's `SUPPLY_COUNT_MAX`, 3 Dec 2026). Until then always 5.
 * The app also shows it in the run's HUD before the chase has its first position.
 */
fun supplyCountFor(difficulty: com.runz.core.Difficulty): Int = when (difficulty) {
    com.runz.core.Difficulty.Easy -> 3
    com.runz.core.Difficulty.Normal -> 5
    com.runz.core.Difficulty.Hard -> 10
}

internal const val CHECKPOINT_MIN_M = 150.0
internal const val CHECKPOINT_MAX_M = 400.0
internal const val WAREHOUSE_MIN_M = 300.0
internal const val WAREHOUSE_MAX_M = 600.0
internal const val PICKUP_MIN_M = 25.0
internal const val PICKUP_MAX_M = 40.0

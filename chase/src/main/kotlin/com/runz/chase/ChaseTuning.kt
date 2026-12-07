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
    const val INITIAL_SPAWN_MIN_M = 50.0 // the opening wave comes closer; later zombies keep the range above
    const val INITIAL_SPAWN_MAX_M = 120.0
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
    const val IDLE_KMH = 4.5 // idle zombies shamble toward the runner
}

/**
 * One game mode's setup (Denzel's `DIFFICULTY` levels and `ENDLESS_CONFIG`).
 *
 * @property goalM Distance: how far from the start the safehouse is. Null in endless.
 * @property supplyDistanceM Supply Run: how far from the start each supply is. Null in endless.
 * @property openingBonus extra zombies in the opening wave, on top of [startZombies].
 */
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
    val supplyDistanceM: Double? = null,
    val openingBonus: Int = 0,
)

/** Distance and Supply Run, by difficulty: Denzel's `DIFFICULTY` levels as his script has them on 7 Dec 2026. */
internal fun configFor(difficulty: com.runz.core.Difficulty): ChaseConfig = when (difficulty) {
    com.runz.core.Difficulty.Easy -> ChaseConfig(
        graceS = 30.0, baseKmH = 8.0, maxKmH = 14.0, boostPer100m = 2.0, aggroM = 30.0, loseMarginM = 30.0, searchS = 15.0,
        startZombies = 2, maxZombies = 10, spawnEveryS = 60.0, lookaheadS = 4.0, minConfidence = 0.6,
        goalM = SAFEHOUSE_M, supplyDistanceM = 1_000.0, openingBonus = 1,
    )
    com.runz.core.Difficulty.Normal -> ChaseConfig(
        graceS = 20.0, baseKmH = 10.0, maxKmH = 16.0, boostPer100m = 4.0, aggroM = 80.0, loseMarginM = 20.0, searchS = 20.0,
        startZombies = 3, maxZombies = 20, spawnEveryS = 30.0, lookaheadS = 8.0, minConfidence = 0.45,
        goalM = SAFEHOUSE_M, supplyDistanceM = 2_000.0, openingBonus = 1,
    )
    com.runz.core.Difficulty.Hard -> ChaseConfig(
        graceS = 5.0, baseKmH = 12.0, maxKmH = 20.0, boostPer100m = 6.0, aggroM = 130.0, loseMarginM = 20.0, searchS = 30.0,
        startZombies = 4, maxZombies = 30, spawnEveryS = 15.0, lookaheadS = 15.0, minConfidence = 0.3,
        goalM = SAFEHOUSE_M, supplyDistanceM = 5_000.0, openingBonus = 1,
    )
}

/** How far from the start the safehouse is, on every difficulty (Denzel, 7 Dec 2026). */
private const val SAFEHOUSE_M = 300.0

/**
 * How far from the start the safehouse is (Distance). The app shows it in the run's HUD before the chase has its
 * first position.
 */
fun safehouseDistanceFor(difficulty: com.runz.core.Difficulty): Double = checkNotNull(configFor(difficulty).goalM)

/**
 * How long the zombies back off after a catch, in seconds of running time (Denzel's `graceS`). The app's sound and
 * vibration cues stay quiet meanwhile (FR-18).
 */
fun graceSecondsFor(gameMode: com.runz.core.GameMode, difficulty: com.runz.core.Difficulty): Double =
    if (gameMode == com.runz.core.GameMode.Endless) ENDLESS.graceS else configFor(difficulty).graceS

/**
 * Endless has no difficulty choice and no timer: one fixed setup that gets harder the longer you survive
 * (an opening wave of three, then from 1 minute one more zombie every 30 s with no limit, and zombies gain up to
 * +3 km/h over 30 minutes). Denzel's `ENDLESS_CONFIG`, 7 Dec 2026.
 */
internal val ENDLESS = ChaseConfig(
    graceS = 60.0, baseKmH = 10.0, maxKmH = 18.0, boostPer100m = 4.0, aggroM = 30.0, loseMarginM = 25.0, searchS = 20.0,
    startZombies = 2, maxZombies = Int.MAX_VALUE, spawnEveryS = 30.0, lookaheadS = 15.0, minConfidence = 0.4,
    openingBonus = 1,
)

/**
 * How many supplies a Supply Run has (Denzel's `SUPPLY_COUNT_MAX`): 5 on every difficulty since 7 Dec 2026, 3, 5 and
 * 10 from 3 Dec. The app also shows it in the run's HUD before the chase has its first position.
 */
@Suppress("UNUSED_PARAMETER") // Denzel's table is by difficulty; today every level has the same number
fun supplyCountFor(difficulty: com.runz.core.Difficulty): Int = 5

internal const val WAREHOUSE_MIN_M = 300.0
internal const val WAREHOUSE_MAX_M = 600.0
internal const val PICKUP_MIN_M = 25.0
internal const val PICKUP_MAX_M = 40.0

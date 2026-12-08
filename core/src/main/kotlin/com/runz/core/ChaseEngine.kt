package com.runz.core

/** One zombie (a red dot on the screen) and where it is. */
data class Zombie(val id: Int, val lat: Double, val lon: Double)

/** How a chase ended. The chase decides it, and the run then ends by itself. */
enum class ChaseOutcome {
    /** The runner reached the goal: the safehouse in Distance, the warehouse in Supply Run. */
    Escaped,

    /** The runner lost their last life (Denzel: 3 lives). After the last life the run ends (Rafiq, 17 Nov 2026). */
    OutOfLives,
}

/**
 * The chase after one fix.
 *
 * The fields after [caught] have defaults, so a chase that doesn't use them yet keeps compiling.
 *
 * @property nearestM distance to the nearest zombie in metres, or null if there are no zombies.
 * @property caught true on the fix where a zombie caught the runner and they lost a life (FR-07), false on every
 *  other fix. [livesLeft] is already one less on that fix.
 * @property livesLeft the lives the runner still has. Denzel's rule: 3 lives, one less after each catch.
 * @property frozen true while the chase is frozen because the runner moves faster than running speed, for example
 *  on a bike (FR-21; Denzel: above 22 km/h, again below 18 km/h). The run doesn't count time or distance meanwhile.
 * @property outcome set when the chase is over, and the run then finishes by itself. Null while the chase goes on.
 * @property catchZoneM how close a zombie has to come to catch the runner, in metres (it grows with the GPS error),
 *  so the screen can show it. Null before the chase knows where the runner is.
 */
data class ChaseState(
    val zombies: List<Zombie>,
    val nearestM: Double?,
    val caught: Boolean,
    val livesLeft: Int = 3,
    val frozen: Boolean = false,
    val outcome: ChaseOutcome? = null,
    val distanceM: Double = 0.0,
    val goalM: Double? = null,
    val objective: String? = null,
    val target: ChaseTarget? = null,
    val suppliesCollected: Int = 0,
    val suppliesTotal: Int = 0,
    val catchZoneM: Double? = null,
)

/** A place the runner is asked to reach: the safehouse in Distance, a supply or the warehouse in Supply Run. */
data class ChaseTarget(val name: String, val lat: Double, val lon: Double)

/**
 * Easy, Normal and Hard (Denzel, 16 Nov 2026): each level makes the zombies faster and better at predicting the
 * runner's path (FR-20).
 */
enum class Difficulty { Easy, Normal, Hard }

/**
 * The chase rules. Owner: Denzel. Must stay plain Kotlin with no Android code, so it can be tested on a laptop.
 * The skeleton's simple version is SimpleChaseEngine in the chase module.
 */
interface ChaseEngine {
    fun start(at: Fix, difficulty: Difficulty, gameMode: GameMode = GameMode.Endless)

    /**
     * Called on every new fix, about once a second, while the run is not paused.
     * While the GPS signal is lost no fixes come, so the chase stands still (Denzel, 16 Nov 2026).
     */
    fun onFix(fix: Fix): ChaseState

    /** The run is paused: by the runner, or because the GPS signal was lost. */
    fun pause()

    /** The run goes on again. */
    fun resume()

    /**
     * The run is over (the last life, or the runner stopped). A chase that learns from the run finishes that here.
     * Called once, after the last fix.
     */
    fun end() {}
}

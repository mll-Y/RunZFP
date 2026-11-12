package com.runz.core

/** One zombie (a red dot on the screen) and where it is. */
data class Zombie(val id: Int, val lat: Double, val lon: Double)

/**
 * The chase after one fix.
 *
 * @property nearestM distance to the nearest zombie in metres, or null if there are no zombies.
 * @property caught true while a zombie is close enough to catch the runner (FR-07).
 */
data class ChaseState(val zombies: List<Zombie>, val nearestM: Double?, val caught: Boolean)

/** Placeholder until Denzel and Berk decide the difficulty levels (FR-20). */
enum class Difficulty { Easy, Normal, Hard }

/**
 * The chase rules. Owner: Denzel. Must stay plain Kotlin with no Android code, so it can be tested on a laptop.
 * The skeleton's simple version is SimpleChaseEngine in the chase module.
 */
interface ChaseEngine {
    fun start(at: Fix, difficulty: Difficulty)

    /** Called on every new fix, about once a second, while the run is not paused. */
    fun onFix(fix: Fix): ChaseState

    fun pause()
    fun resume()
}

package com.runz.chase

import com.runz.core.ChaseEngine
import com.runz.core.ChaseState
import com.runz.core.Difficulty
import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.Zombie
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A deliberately simple fake chase, so the rest of the app has something to show.
 * Three zombies start [spawnDistanceM] behind the start point (south, south-east and south-west)
 * and walk straight at the runner at a fixed speed.
 *
 * All numbers here are placeholders, not design decisions. The app uses [ZombieChaseEngine], Denzel's endless mode;
 * this one stays for tests that need a simple chase.
 *
 * What the real chase covers, from the requirements (v2) and the project plan:
 *  - the chase state machine and safe limits; logic stays explainable and on the phone (FR-08)
 *  - FR-04: a zombie moves faster the further away it is
 *  - FR-09, FR-10: more zombies over time, from different directions
 *  - FR-20: difficulty (the [Difficulty] passed to start() is ignored here)
 *  - FR-21: pause the chase when the runner moves faster than running speed (bike, car)
 *  - FR-07 / gap 1: what being caught means
 *  - NFR-09: the catch zone must be clearly bigger than the usual GPS error
 *  - how LocationEvent.Lost and Recovered affect the chase (review with Anatoli)
 */
class SimpleChaseEngine(
    private val zombieSpeedMps: Double = 2.0,
    private val catchRadiusM: Double = 20.0,
    private val spawnDistanceM: Double = 80.0,
) : ChaseEngine {
    private var zombies: List<Zombie> = emptyList()
    private var lastTimeMs: Long? = null
    private var paused = false
    private var state = ChaseState(emptyList(), null, false)

    override fun start(at: Fix, difficulty: Difficulty, gameMode: com.runz.core.GameMode) {
        // Bearings in degrees clockwise from north: south-west, south, south-east.
        zombies = listOf(225.0, 180.0, 135.0).mapIndexed { id, bearing ->
            val rad = Math.toRadians(bearing)
            val (lat, lon) = Geo.moveM(at.lat, at.lon, spawnDistanceM * sin(rad), spawnDistanceM * cos(rad))
            Zombie(id, lat, lon)
        }
        lastTimeMs = at.timeMs
        paused = false
        state = stateFor(at)
    }

    override fun onFix(fix: Fix): ChaseState {
        if (paused) return state
        val seconds = lastTimeMs?.let { (fix.timeMs - it).coerceAtLeast(0) / 1000.0 } ?: 0.0
        lastTimeMs = fix.timeMs
        val step = zombieSpeedMps * seconds
        zombies = zombies.map { moveToward(it, fix, step) }
        state = stateFor(fix)
        return state
    }

    override fun pause() {
        paused = true
    }

    override fun resume() {
        paused = false
        lastTimeMs = null // the time spent paused doesn't count as zombie movement
    }

    private fun moveToward(zombie: Zombie, runner: Fix, stepM: Double): Zombie {
        val (east, north) = Geo.offsetM(runner.lat, runner.lon, zombie.lat, zombie.lon)
        val distance = hypot(east, north)
        val left = (distance - stepM).coerceAtLeast(0.0)
        val scale = if (distance > 0) left / distance else 0.0
        val (lat, lon) = Geo.moveM(runner.lat, runner.lon, east * scale, north * scale)
        return zombie.copy(lat = lat, lon = lon)
    }

    private fun stateFor(runner: Fix): ChaseState {
        val nearest = zombies.minOfOrNull { Geo.distanceM(runner.lat, runner.lon, it.lat, it.lon) }
        return ChaseState(zombies, nearest, caught = nearest != null && nearest <= catchRadiusM, catchZoneM = catchRadiusM)
    }
}

package com.runz.run

import com.runz.chase.ZombieChaseEngine
import com.runz.core.Difficulty
import com.runz.core.Fix
import com.runz.core.GameMode
import com.runz.core.Geo
import com.runz.core.LocationEvent
import com.runz.core.LocationSource
import com.runz.core.RunState
import com.runz.data.InMemoryRunRepository
import com.runz.location.gps.LocationFilter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * A runner who stands still, at a traffic light for example, the whole way through: a phone's GPS that wanders like a
 * real one, the GPS filter, the chase and the run. Before the fix, the wandering position and the small speeds the
 * phone reports while not moving looked like walking: the zombies crept in and caught the runner, and the run counted
 * metres nobody ran.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StandingStillTest {
    /**
     * A phone's GPS: the position drifts slowly (over about 30 s) by [driftM] and jumps a little each second by
     * [noiseM]; the speed reads a little above 0 when the runner doesn't move. Seeded, so every run is the same.
     */
    private class PhoneGps(seed: Int, val accuracyM: Float, val driftM: Double, val noiseM: Double) {
        private val random = Random(seed)
        private var east = 0.0
        private var north = 0.0

        private fun gauss(): Double = sqrt(-2 * ln(1 - random.nextDouble())) * cos(2 * Math.PI * random.nextDouble())

        fun fix(lat: Double, lon: Double, timeMs: Long, speedMps: Double): Fix {
            val keep = exp(-1.0 / 30)
            east = east * keep + driftM * sqrt(1 - keep * keep) * gauss()
            north = north * keep + driftM * sqrt(1 - keep * keep) * gauss()
            val (shownLat, shownLon) = Geo.moveM(lat, lon, east + noiseM * gauss(), north + noiseM * gauss())
            return Fix(shownLat, shownLon, accuracyM, abs(speedMps + 0.25 * gauss()).toFloat(), timeMs)
        }
    }

    /** The phone's positions go through the GPS filter, as on the phone (GpsLocationSource). */
    private class FilteredGps : LocationSource {
        private val filter = LocationFilter().apply { reset(nowMs = 0) }
        private val flow = MutableSharedFlow<LocationEvent>(extraBufferCapacity = 64)
        override val events: Flow<LocationEvent> = flow
        override fun start() {}
        override fun stop() {}
        fun send(fix: Fix) = filter.onFix(fix, nowMs = fix.timeMs).forEach { check(flow.tryEmit(it)) }
    }

    /** What happened while the runner stood still, after the first [settleS] seconds of standing. */
    private data class WhileStill(val livesLost: Int, val metresCounted: Double, val runOver: Boolean)

    private fun TestScope.play(
        mode: GameMode,
        difficulty: Difficulty,
        seed: Int,
        jogS: Int,
        standS: Int,
        settleS: Int = 15,
    ): WhileStill {
        val gps = PhoneGps(seed, accuracyM = 8f, driftM = 3.0, noiseM = 2.0)
        val chaseRandom = Random(seed + 100)
        val source = FilteredGps()
        val run = RunController(
            source, ZombieChaseEngine(random = { chaseRandom.nextDouble() }), InMemoryRunRepository(), backgroundScope,
            difficulty = difficulty, gameMode = mode, clock = { testScheduler.currentTime },
        )
        run.start()
        runCurrent()
        var lat = 51.4416
        var lon = 5.4697
        var livesAtSettle: Int? = null
        var metresAtSettle = 0.0
        for (s in 1..(jogS + standS)) {
            val mps = if (s <= jogS) 2.5 else 0.0 // 9 km/h east, then stop
            lon += mps / (Geo.EARTH_RADIUS_M * cos(Math.toRadians(lat))) * (180 / Math.PI)
            source.send(gps.fix(lat, lon, s * 1_000L, mps))
            runCurrent()
            val now = run.snapshot.value
            if (now.state == RunState.Finished) return WhileStill(0, 0.0, runOver = true)
            if (s == jogS + settleS) {
                livesAtSettle = now.chase?.livesLeft
                metresAtSettle = now.distanceM
            }
        }
        val end = run.snapshot.value
        return WhileStill(
            livesLost = (livesAtSettle ?: 3) - (end.chase?.livesLeft ?: 3),
            metresCounted = end.distanceM - metresAtSettle,
            runOver = false,
        )
    }

    @Test
    fun aRunnerWaitingAtATrafficLightLosesNoLivesAndRunsNoMetres() = runTest {
        var checked = 0
        for ((mode, difficulty) in listOf(
            GameMode.Endless to Difficulty.Normal,
            GameMode.Distance to Difficulty.Normal,
            GameMode.SupplyRun to Difficulty.Easy,
        )) {
            for (seed in 1..5) {
                val still = play(mode, difficulty, seed, jogS = 90, standS = 150)
                if (still.runOver) continue // caught three times while jogging: nothing to check
                checked++
                assertEquals("$mode $difficulty seed $seed: lives lost while standing", 0, still.livesLost)
                assertEquals("$mode $difficulty seed $seed: metres counted while standing", 0.0, still.metresCounted, 1.0)
            }
        }
        assertTrue("only $checked runs got to the traffic light", checked >= 10)
    }

    @Test
    fun standingStillFromTheStartIsSafeOnEveryDifficulty() = runTest {
        for (difficulty in Difficulty.entries) {
            for (seed in 1..5) {
                val still = play(GameMode.Distance, difficulty, seed, jogS = 0, standS = 300)
                assertTrue("$difficulty seed $seed: the run ended", !still.runOver)
                assertEquals("$difficulty seed $seed: lives lost while standing", 0, still.livesLost)
                assertEquals("$difficulty seed $seed: metres counted while standing", 0.0, still.metresCounted, 1.0)
            }
        }
    }
}

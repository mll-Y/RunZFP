package com.runz.chase

import com.runz.core.ChaseOutcome
import com.runz.core.ChaseState
import com.runz.core.Difficulty
import com.runz.core.Fix
import com.runz.core.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Denzel's endless rules, played on a laptop with made-up runs (one fix a second). */
class ZombieChaseEngineTest {
    /** A made-up runner: moves [kmh] in direction [bearing] for [seconds], one fix a second. */
    private class Runner(var lat: Double = 51.4416, var lon: Double = 5.4697, val accuracyM: Float = 8f) {
        var t = 0L

        fun fix(kmh: Double = 0.0) = Fix(lat, lon, accuracyM, (kmh / 3.6).toFloat(), t)

        fun move(engine: ZombieChaseEngine, bearing: Double, kmh: Double, seconds: Int): List<ChaseState> =
            List(seconds) {
                val p = ChaseGeo.destination(lat, lon, bearing, kmh / 3.6)
                lat = p.lat
                lon = p.lon
                t += 1000
                engine.onFix(fix(kmh))
            }

        fun stand(engine: ZombieChaseEngine, seconds: Int) = move(engine, 0.0, 0.0, seconds)
    }

    private fun startedEngine(runner: Runner, seed: Int = 1, onEnd: (ChaseModel) -> Unit = {}): ZombieChaseEngine {
        val engine = ZombieChaseEngine(random = mulberry32(seed), onEnd = onEnd)
        val first = runner.fix()
        engine.start(first, Difficulty.Normal)
        engine.onFix(first)
        return engine
    }

    @Test
    fun aRunnerWhoStandsStillIsNeverCaughtAndMoreZombiesComeOverTime() {
        val runner = Runner()
        val engine = startedEngine(runner)
        val states = runner.stand(engine, 20 * 60)

        assertEquals(3, states[0].zombies.size) // the opening wave: three at the start
        assertEquals(3, states[58].zombies.size) // the clock passes the opening wave at 1 minute
        assertEquals(4, states[59].zombies.size) // then one more every 30 s
        assertEquals(42, states.last().zombies.size) // with no limit: 2 + 1 per 30 s after 20 minutes
        assertTrue(states.none { it.caught })
        assertEquals(3, states.last().livesLeft)
        assertTrue(states.drop(60).all { it.nearestM!! >= 34.9 }) // they hold 35 m away
    }

    @Test
    fun aRunnerWhoHasStoodStillIsNeverCaughtInAnyGameModeEvenWithAPoorGps() {
        // With a GPS error of 14 m or more the catch zone is 35 m wide, as far as the zombies hold back. Before the
        // fix, a zombie waiting there caught a runner standing still on Normal and Hard.
        val setups = listOf(
            GameMode.Endless to Difficulty.Normal,
            GameMode.Distance to Difficulty.Easy,
            GameMode.Distance to Difficulty.Normal,
            GameMode.Distance to Difficulty.Hard,
            GameMode.SupplyRun to Difficulty.Normal,
            GameMode.SupplyRun to Difficulty.Hard,
        )
        for ((mode, difficulty) in setups) {
            for (accuracy in listOf(8f, 14f, 20f, 30f)) {
                for (seed in 1..5) {
                    val runner = Runner(accuracyM = accuracy)
                    val engine = ZombieChaseEngine(random = mulberry32(seed))
                    val first = runner.fix()
                    engine.start(first, difficulty, mode)
                    engine.onFix(first)
                    val states = runner.stand(engine, 5 * 60)
                    // The zombies wait once the runner has stood still for 5 s. Before that, one may still catch them.
                    val caughtLater = states.drop(10).indexOfFirst { it.caught }
                    assertEquals("$mode $difficulty, ${accuracy}m GPS, seed $seed: caught at ${caughtLater + 10} s", -1, caughtLater)
                }
            }
        }
    }

    @Test
    fun theCatchZoneGrowsWithTheGpsError() {
        assertNull(ZombieChaseEngine().onFix(Runner().fix()).catchZoneM) // no chase yet
        for ((accuracy, zone) in listOf(4f to 20.0, 8f to 20.0, 10f to 25.0, 14f to 35.0, 30f to 35.0)) {
            val runner = Runner(accuracyM = accuracy)
            val engine = startedEngine(runner)
            assertEquals("${accuracy}m GPS", zone, runner.stand(engine, 1).last().catchZoneM!!, 1e-9)
        }
    }

    @Test
    fun aSlowWalkerIsCaughtThreeTimesWithGraceInBetweenAndThenTheChaseIsOver() {
        val runner = Runner()
        val engine = startedEngine(runner)
        val states = runner.move(engine, 135.0, 4.0, 40 * 60)

        val catches = states.indices.filter { states[it].caught }
        assertEquals(3, catches.size)
        catches.zipWithNext { a, b -> assertTrue("60 s of grace after a catch in endless", b - a >= 60) }
        assertEquals(listOf(2, 1, 0), catches.map { states[it].livesLeft })
        assertEquals(ChaseOutcome.OutOfLives, states[catches.last()].outcome) // endless: only the last life ends it
        assertTrue(states.take(catches.last()).all { it.outcome == null })
    }

    @Test
    fun onABikeTheChaseFreezesAndGoesOnAtRunningSpeed() {
        val runner = Runner()
        val engine = startedEngine(runner)
        runner.move(engine, 90.0, 10.0, 60)

        val bike = runner.move(engine, 90.0, 30.0, 20)
        assertFalse(bike[1].frozen) // not after a moment
        assertTrue(bike.last().frozen) // after a few seconds above 22 km/h (FR-21)
        assertEquals(bike[bike.size - 2].zombies, bike.last().zombies) // frozen zombies don't move

        val jog = runner.move(engine, 90.0, 10.0, 20)
        assertFalse(jog.last().frozen) // back below 18 km/h for a few seconds
    }

    @Test
    fun aGapInTheGpsDoesntMakeAJoggerLookLikeABike() {
        // Positions without a GPS speed (Wi-Fi), 3 m/s east, then none for 35 s. Before the fix the chase divided the
        // 105 m by at most 10 s, read 38 km/h, and froze as if the runner were on a bike.
        val runner = Runner()
        val engine = startedEngine(runner)
        fun jog(seconds: Int): ChaseState {
            val p = ChaseGeo.destination(runner.lat, runner.lon, 90.0, 3.0 * seconds)
            runner.lat = p.lat
            runner.lon = p.lon
            runner.t += seconds * 1000L
            return engine.onFix(Fix(runner.lat, runner.lon, 8f, null, runner.t))
        }
        val states = List(20) { jog(1) } + jog(35) + List(10) { jog(1) }
        assertTrue(states.none { it.frozen })
    }

    @Test
    fun aGpsJumpIsIgnoredUntilItSettlesThenZombiesComeFromAroundTheNewSpot() {
        val runner = Runner()
        val engine = startedEngine(runner)
        val before = runner.stand(engine, 30).last()

        val far = ChaseGeo.destination(runner.lat, runner.lon, 90.0, 2_000.0)
        runner.lat = far.lat
        runner.lon = far.lon
        val jumped = runner.stand(engine, 4)
        assertEquals(before.zombies, jumped[0].zombies) // the first fix over there is ignored
        assertEquals(before.zombies, jumped[2].zombies) // the 3rd in a row moves the runner, but isn't used yet

        // Then the zombies 2 km away are gone and new ones come from 80 to 200 m around the runner.
        val after = jumped[3]
        assertTrue(after.zombies.none { old -> before.zombies.any { it.id == old.id } })
        assertTrue(after.zombies.all { ChaseGeo.distanceM(runner.lat, runner.lon, it.lat, it.lon) in 79.0..201.0 })
    }

    @Test
    fun afterAPauseTheZombiesDontLeapAhead() {
        val runner = Runner()
        val engine = startedEngine(runner)
        val before = runner.move(engine, 90.0, 9.0, 120).last()

        engine.pause()
        runner.t += 5 * 60_000L // five minutes later, a bit farther on
        engine.resume()
        val back = runner.move(engine, 90.0, 9.0, 2)

        assertEquals(before.zombies, back[0].zombies) // the first fix after the pause only puts the runner there
        assertNotEquals(before.zombies, back[1].zombies) // then they move again
    }

    @Test
    fun endHandsBackWhatTheZombiesLearnedOnce() {
        val learned = mutableListOf<ChaseModel>()
        val runner = Runner()
        val engine = startedEngine(runner, onEnd = { learned += it })
        runner.move(engine, 90.0, 10.0, 120)

        engine.end()
        engine.end() // a second call does nothing
        assertEquals(1, learned.size)
        assertEquals(1, learned.single().predictor.runs)
        assertTrue(learned.single().predictor.cells.isNotEmpty())

        // The next chase starts from it.
        assertEquals(1, ZombieChaseEngine(model = learned.single()).model().predictor.runs)
    }

    @Test
    fun theZombiesLearnTheWayAsItsRunNotOnlyAtTheEnd() {
        val runner = Runner()
        val engine = startedEngine(runner)
        assertTrue(engine.model().predictor.cells.isEmpty()) // nothing known at the start of a first run

        runner.move(engine, 90.0, 10.0, 120) // 2 minutes east, about 330 m
        val during = engine.model().predictor
        assertTrue(during.cells.isNotEmpty()) // the stretches so far are learned already
        assertTrue(during.cells.values.all { it[2] == it.sum() }) // and every one of them went east
        assertEquals(0, during.runs) // the run itself is counted when it ends

        engine.end()
        val after = engine.model().predictor
        assertEquals(1, after.runs)
        assertEquals(during.cells, after.cells) // the end adds no stretch a second time
    }

    @Test
    fun aRunTooShortToLearnFromIsntCounted() {
        val runner = Runner()
        var saved: ChaseModel? = null
        val engine = startedEngine(runner, onEnd = { saved = it })
        runner.move(engine, 90.0, 10.0, 5) // about 14 m: fewer than 3 points on the track
        engine.end()

        assertEquals(0, saved!!.predictor.runs)
    }

    @Test
    fun aSupplyRunHasFiveSuppliesFartherOutTheHarderItIs() {
        for ((difficulty, awayM) in listOf(Difficulty.Easy to 1_000.0, Difficulty.Normal to 2_000.0, Difficulty.Hard to 5_000.0)) {
            val runner = Runner()
            val engine = ZombieChaseEngine(random = mulberry32(1))
            val first = runner.fix()
            engine.start(first, difficulty, GameMode.SupplyRun)
            engine.onFix(first)
            val state = runner.move(engine, 90.0, 8.0, 3).last()

            assertEquals("$difficulty", 5, state.suppliesTotal)
            assertEquals("$difficulty", 5, supplyCountFor(difficulty))
            assertEquals("$difficulty", "Collect supplies: 0/5", state.objective)
            val next = checkNotNull(state.target)
            assertEquals("$difficulty", awayM, ChaseGeo.distanceM(first.lat, first.lon, next.lat, next.lon), 1e-6)
        }
    }

    @Test
    fun theOpeningWaveIsOneMoreZombieAndComesCloser() {
        val runner = Runner()
        val engine = ZombieChaseEngine(random = mulberry32(1))
        val first = runner.fix()
        engine.start(first, Difficulty.Normal, GameMode.Distance)
        val state = engine.onFix(first)

        assertEquals(4, state.zombies.size) // Normal starts with three, plus the opening wave's one
        state.zombies.forEach { z ->
            val away = ChaseGeo.distanceM(first.lat, first.lon, z.lat, z.lon)
            assertTrue("zombie ${z.id} is $away m away", away in 50.0..120.0)
        }
    }

    @Test
    fun aDistanceRunEndsAtTheSafehouse300mAway() {
        val runner = Runner()
        val engine = ZombieChaseEngine(random = mulberry32(1))
        val first = runner.fix()
        engine.start(first, Difficulty.Easy, GameMode.Distance)
        val start = engine.onFix(first)
        val safehouse = checkNotNull(start.target)

        assertEquals("Safehouse", safehouse.name)
        assertEquals(300.0, ChaseGeo.distanceM(first.lat, first.lon, safehouse.lat, safehouse.lon), 1e-6)
        assertEquals("Reach the safehouse: 300 m", start.objective)
        assertEquals(300.0, safehouseDistanceFor(Difficulty.Easy), 0.0)

        var state = start
        var seconds = 0
        while (state.outcome == null && seconds < 600) {
            val bearing = ChaseGeo.bearingDeg(runner.lat, runner.lon, safehouse.lat, safehouse.lon)
            state = runner.move(engine, bearing, 12.0, 1).last()
            seconds++
        }
        assertEquals(ChaseOutcome.Escaped, state.outcome)
        // A position that still comes in after the win doesn't turn it into a loss.
        assertEquals(ChaseOutcome.Escaped, runner.stand(engine, 1).single().outcome)
        val left = ChaseGeo.distanceM(runner.lat, runner.lon, safehouse.lat, safehouse.lon)
        assertTrue("reached $left m from the safehouse", left <= 25.0) // the pickup zone: 25 m at 8 m GPS accuracy
        assertEquals(safehouse, state.target) // the safehouse stays where it was put
    }

    @Test
    fun runningTheDistanceTheOtherWayDoesntReachTheSafehouse() {
        val runner = Runner()
        val engine = ZombieChaseEngine(random = mulberry32(1))
        val first = runner.fix()
        engine.start(first, Difficulty.Easy, GameMode.Distance)
        val safehouse = checkNotNull(engine.onFix(first).target)
        val away = ChaseGeo.norm360(ChaseGeo.bearingDeg(first.lat, first.lon, safehouse.lat, safehouse.lon) + 180)
        val states = runner.move(engine, away, 12.0, 150) // 500 m, the wrong way

        assertTrue(states.last().distanceM > 300)
        assertTrue(states.none { it.outcome == ChaseOutcome.Escaped })
    }

    @Test
    fun theOtherGameModesHaveNoSupplies() {
        for (mode in listOf(GameMode.Endless, GameMode.Distance)) {
            val runner = Runner()
            val engine = ZombieChaseEngine(random = mulberry32(1))
            val first = runner.fix()
            engine.start(first, Difficulty.Hard, mode)
            engine.onFix(first)
            assertEquals("$mode", 0, runner.move(engine, 90.0, 8.0, 3).last().suppliesTotal)
        }
    }

    @Test
    fun beforeStartThereIsNoChase() {
        val state = ZombieChaseEngine().onFix(Runner().fix())
        assertTrue(state.zombies.isEmpty())
        assertNull(state.nearestM)
    }

    @Test
    fun theTrainedQTableComesWithTheApp() {
        val table = QTable.bundled()
        assertEquals(160, table.rows.size)
        assertTrue(table.rows.all { it.size == 5 })
    }
}

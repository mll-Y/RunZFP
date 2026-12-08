package com.runz.run

import com.runz.core.ChaseEngine
import com.runz.core.ChaseOutcome
import com.runz.core.ChaseState
import com.runz.core.Difficulty
import com.runz.core.Fix
import com.runz.core.GameMode
import com.runz.core.Geo
import com.runz.core.LocationEvent
import com.runz.core.LocationSource
import com.runz.core.RunState
import com.runz.data.InMemoryRunRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The run's own rules (Rafiq, 17 Nov 2026): it ends by itself when the chase is over, pauses by itself when the
 * GPS signal is lost and resumes when it's back, and doesn't count time or distance while the chase is frozen.
 *
 * The test sends each GPS event by hand, and a scripted chase answers what the test needs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RunRulesTest {
    /** A LocationSource the test drives by hand. */
    private class ManualSource : LocationSource {
        private val flow = MutableSharedFlow<LocationEvent>(extraBufferCapacity = 64)
        override val events: Flow<LocationEvent> = flow
        var tracking = false
        override fun start() { tracking = true }
        override fun stop() { tracking = false }
        fun send(event: LocationEvent) = check(flow.tryEmit(event))
    }

    /** A chase that answers each fix from a script: the nth fix it gets (counting from 0) gives script(n). */
    private class ScriptedChase(private val script: (Int) -> ChaseState) : ChaseEngine {
        private var fixes = 0
        var pauses = 0
        var resumes = 0
        override fun start(at: Fix, difficulty: Difficulty, gameMode: com.runz.core.GameMode) {}
        override fun onFix(fix: Fix): ChaseState = script(fixes++)
        override fun pause() { pauses++ }
        override fun resume() { resumes++ }
    }

    private val calm = ChaseState(zombies = emptyList(), nearestM = null, caught = false)

    /** Second [second] of a made-up run: 3 m north every second from 52.0 N, 5.0 E. */
    private fun fixAt(second: Int): Fix {
        val (lat, lon) = Geo.moveM(52.0, 5.0, eastM = 0.0, northM = 3.0 * second)
        return Fix(lat, lon, accuracyM = 5f, speedMps = 3f, timeMs = second * 1_000L)
    }

    private class Run(val controller: RunController, val source: ManualSource, val repository: InMemoryRunRepository)

    private fun TestScope.startRun(chase: ChaseEngine): Run {
        val source = ManualSource()
        val repository = InMemoryRunRepository()
        val controller = RunController(source, chase, repository, backgroundScope)
        controller.start()
        runCurrent() // the run is now listening
        return Run(controller, source, repository)
    }

    private fun TestScope.sendFixes(run: Run, seconds: IntRange) {
        for (s in seconds) run.source.send(LocationEvent.Update(fixAt(s)))
        runCurrent()
    }

    @Test
    fun theRunEndsByItselfWhenTheTimerRunsOut() = runTest {
        val run = startRun(ScriptedChase { n -> if (n == 10) calm.copy(outcome = ChaseOutcome.Escaped) else calm })

        sendFixes(run, 0..12) // the chase is over at the 11th fix
        runCurrent() // lets the save finish

        val shown = run.controller.snapshot.value
        assertEquals(RunState.Finished, shown.state)
        assertEquals(fixAt(10), shown.runner) // fixes after the end are ignored
        val summary = shown.summary!!
        assertTrue(summary.escaped)
        assertFalse(shown.stoppedByRunner) // the chase ended it: "You Survived"
        assertEquals(10L, summary.durationS)
        assertFalse(run.source.tracking) // NFR-05: tracking ends with the run
        assertEquals(shown.summary, run.repository.all().single())
    }

    @Test
    fun theRunEndsByItselfAfterTheLastLife() = runTest {
        val run = startRun(
            ScriptedChase { n ->
                if (n == 5) calm.copy(caught = true, livesLeft = 0, outcome = ChaseOutcome.OutOfLives) else calm
            },
        )

        sendFixes(run, 0..8)
        runCurrent()

        val shown = run.controller.snapshot.value
        assertEquals(RunState.Finished, shown.state)
        assertFalse(shown.summary!!.escaped)
        assertFalse(shown.stoppedByRunner) // the chase ended it: "You Died"
        assertFalse(run.source.tracking)
        assertEquals(1, run.repository.all().size)
    }

    @Test
    fun aRunTheRunnerStopsAfterACatchSaysItWasStopped() = runTest {
        val run = startRun(ScriptedChase { n -> if (n >= 3) calm.copy(caught = n == 3, livesLeft = 2) else calm })

        sendFixes(run, 0..5) // caught once, two lives left
        assertTrue(run.controller.stop())
        runCurrent()

        val shown = run.controller.snapshot.value
        assertEquals(RunState.Finished, shown.state)
        assertTrue(shown.stoppedByRunner) // "Run Stopped", not "You Died": the runner still had lives
        assertFalse(run.source.tracking)
    }

    @Test
    fun aLostSignalPausesTheRunAndItResumesWhenTheSignalIsBack() = runTest {
        val chase = ScriptedChase { calm }
        val run = startRun(chase)

        sendFixes(run, 0..5)
        run.source.send(LocationEvent.Lost)
        runCurrent()
        with(run.controller.snapshot.value) {
            assertEquals(RunState.Paused, state)
            assertEquals(PauseReason.SignalLost, pausedBy)
            assertTrue(gpsLost)
        }
        assertEquals(1, chase.pauses)

        run.source.send(LocationEvent.Recovered)
        runCurrent()
        with(run.controller.snapshot.value) {
            assertEquals(RunState.Running, state)
            assertNull(pausedBy)
            assertFalse(gpsLost)
        }
        assertEquals(1, chase.resumes)

        // Counted: 0 to 5 s, then 20 to 25 s (the first fix after the pause restarts the count) = 10 s, 30 m.
        sendFixes(run, 20..25)
        assertEquals(10_000L, run.controller.snapshot.value.activeMs)
        assertEquals(30.0, run.controller.snapshot.value.distanceM, 0.1)
    }

    @Test
    fun aPauseTheRunnerChoseStaysWhenTheSignalComesBack() = runTest {
        val run = startRun(ScriptedChase { calm })

        sendFixes(run, 0..3)
        assertTrue(run.controller.pause())
        run.source.send(LocationEvent.Lost)
        run.source.send(LocationEvent.Recovered)
        runCurrent()

        with(run.controller.snapshot.value) {
            assertEquals(RunState.Paused, state)
            assertEquals(PauseReason.Runner, pausedBy)
        }
    }

    @Test
    fun timeAndDistanceDontCountWhileTheChaseIsFrozen() = runTest {
        // Frozen (too fast) from the 4th to the 7th fix.
        val run = startRun(ScriptedChase { n -> if (n in 3..6) calm.copy(frozen = true) else calm })

        sendFixes(run, 0..10)

        // Counted: 0 to 2 s, then 7 to 10 s (the first fix after the freeze restarts the count) = 5 s, 15 m.
        val shown = run.controller.snapshot.value
        assertEquals(RunState.Running, shown.state) // frozen isn't paused: the run goes on
        assertEquals(5_000L, shown.activeMs)
        assertEquals(15.0, shown.distanceM, 0.1)
    }

    @Test
    fun theScreenSaysCaughtForThreeSecondsOfRunningNotOnlyForOnePosition() = runTest {
        // The chase says "caught" only on the position where it happened, about a second.
        val run = startRun(ScriptedChase { n -> calm.copy(caught = n == 5, livesLeft = if (n >= 5) 2 else 3) })
        val shown = { run.controller.snapshot.value }

        sendFixes(run, 0..4)
        assertFalse(shown().caughtRecently())
        sendFixes(run, 5..5)
        assertEquals(5_000L, shown().lastCatchAtMs)
        assertTrue(shown().caughtRecently())
        sendFixes(run, 6..7)
        assertTrue(shown().caughtRecently()) // still, 2 s of running later
        sendFixes(run, 8..8)
        assertFalse(shown().caughtRecently()) // 3 s later it's gone
        assertEquals(2, shown().chase!!.livesLeft)
    }

    @Test
    fun theRunKeepsItsOwnGameModeAndDifficultyUntilReset() = runTest {
        // The run screen and "play again" go by these, not by what Home last had chosen: Home's choice is gone when
        // the app is opened again while the run goes on.
        val controller = RunController(
            ManualSource(), ScriptedChase { calm }, InMemoryRunRepository(), backgroundScope,
            difficulty = Difficulty.Hard, gameMode = GameMode.SupplyRun,
        )
        assertNull(controller.snapshot.value.gameMode)
        controller.start()
        runCurrent()
        assertEquals(GameMode.SupplyRun, controller.snapshot.value.gameMode)
        assertEquals(Difficulty.Hard, controller.snapshot.value.difficulty)
        controller.stop()
        assertEquals(Difficulty.Hard, controller.snapshot.value.difficulty) // the summary's "play again" needs it
        controller.reset()
        assertNull(controller.snapshot.value.gameMode)
        assertNull(controller.snapshot.value.difficulty)
    }
}

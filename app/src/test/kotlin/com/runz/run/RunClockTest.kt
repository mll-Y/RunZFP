package com.runz.run

import com.runz.core.ChaseEngine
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
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The run clock ticks on its own between GPS positions (Rafiq, 27 Nov 2026): it moves every second instead of
 * standing still and jumping when positions come late. The test's clock is the test's own virtual time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RunClockTest {
    private class ManualSource : LocationSource {
        private val flow = MutableSharedFlow<LocationEvent>(extraBufferCapacity = 64)
        override val events: Flow<LocationEvent> = flow
        override fun start() {}
        override fun stop() {}
        fun send(event: LocationEvent) = check(flow.tryEmit(event))
    }

    /** A chase that never catches, never ends and is never frozen. */
    private class CalmChase : ChaseEngine {
        override fun start(at: Fix, difficulty: Difficulty, gameMode: GameMode) {}
        override fun onFix(fix: Fix) = ChaseState(zombies = emptyList(), nearestM = null, caught = false)
        override fun pause() {}
        override fun resume() {}
    }

    /** The position at second [second] of a made-up run, 3 m north every second. */
    private fun fixAt(second: Double): Fix {
        val (lat, lon) = Geo.moveM(52.0, 5.0, eastM = 0.0, northM = 3.0 * second)
        return Fix(lat, lon, accuracyM = 5f, speedMps = 3f, timeMs = (second * 1_000).toLong())
    }

    private class Run(val controller: RunController, val source: ManualSource) {
        val shownMs get() = controller.snapshot.value.activeMs
    }

    private fun TestScope.startRun(): Run {
        val source = ManualSource()
        val controller = RunController(
            source, CalmChase(), InMemoryRunRepository(), backgroundScope, clock = { testScheduler.currentTime },
        )
        controller.start()
        runCurrent()
        return Run(controller, source)
    }

    private fun TestScope.send(run: Run, second: Double) {
        run.source.send(LocationEvent.Update(fixAt(second)))
        runCurrent()
    }

    private fun TestScope.wait(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun noTimeCountsBeforeTheFirstPosition() = runTest {
        val run = startRun()
        wait(5_000)
        assertEquals(0L, run.shownMs)
    }

    @Test
    fun theClockTicksBetweenPositions() = runTest {
        val run = startRun()
        send(run, 0.0)
        wait(3_000)
        assertEquals(3_000L, run.shownMs)
    }

    @Test
    fun theClockWaitsWhenPositionsStopAndTheGapCountsWhenTheNextComes() = runTest {
        val run = startRun()
        send(run, 0.0)
        wait(20_000)
        assertEquals(RunController.HOLD_AFTER_MS, run.shownMs) // waits after 15 s without a position

        send(run, 20.0)
        assertEquals(20_000L, run.shownMs) // the whole 20 s between the two positions counts
    }

    @Test
    fun theClockNeverGoesBackwards() = runTest {
        val run = startRun()
        send(run, 0.0)
        wait(2_500)
        send(run, 2.0) // a position whose own time is behind the clock
        assertEquals(2_500L, run.shownMs)

        wait(1_000)
        assertEquals(3_000L, run.shownMs) // ticks on from the position: 2 s + 1 s
    }

    @Test
    fun aPauseKeepsTheTimeShownAndTheClockStandsStill() = runTest {
        val run = startRun()
        send(run, 0.0)
        wait(4_000)
        run.controller.pause()
        wait(10_000)
        assertEquals(4_000L, run.shownMs)

        run.controller.resume()
        wait(3_000)
        assertEquals(4_000L, run.shownMs) // after a pause, the clock goes on from the next position
        send(run, 30.0)
        wait(2_000)
        assertEquals(6_000L, run.shownMs)
    }

    @Test
    fun theSummaryHasTheTimeTheRunnerSaw() = runTest {
        val run = startRun()
        send(run, 0.0)
        wait(7_000)
        run.controller.stop()
        runCurrent()
        assertEquals(RunState.Finished, run.controller.snapshot.value.state)
        assertEquals(7L, run.controller.snapshot.value.summary!!.durationS)
    }

    @Test
    fun settingThePhonesTimeDuringARunDoesntMoveTheRunClock() = runTest {
        // A network time update or the runner setting the time. The run clock ticks by a steady clock; only the
        // start time is the time of day.
        var timeOfDay = 1_000_000L
        val source = ManualSource()
        val controller = RunController(
            source, CalmChase(), InMemoryRunRepository(), backgroundScope,
            clock = { testScheduler.currentTime }, wallClock = { timeOfDay },
        )
        controller.start()
        runCurrent()
        val run = Run(controller, source)
        send(run, 0.0)
        timeOfDay += 3_600_000 // an hour forward
        wait(2_000)
        assertEquals(2_000L, run.shownMs)
        controller.stop()
        assertEquals(1_000_000L, controller.snapshot.value.summary!!.startedAtMs)
    }
}

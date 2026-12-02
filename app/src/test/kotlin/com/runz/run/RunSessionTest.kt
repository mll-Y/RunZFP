package com.runz.run

import com.runz.chase.SimpleChaseEngine
import com.runz.core.RunState
import com.runz.core.RunSummary
import com.runz.data.InMemoryRunRepository
import com.runz.location.gpx.GpxPlaybackSource
import com.runz.location.gpx.SampleRoutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The run as RunService and the screens share it, on a laptop. Each test plays the part of RunService:
 * it makes a scope for the run, starts the run through the session, and ends the scope like the service does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RunSessionTest {
    private val route = SampleRoutes.load() // made up: 300 fixes, 1 s apart, 3 m/s, about 897 m

    /** A scope that ends when the service ends, like RunService's. */
    private fun TestScope.serviceScope() = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]))

    private fun TestScope.startRun(session: RunSession, runScope: CoroutineScope) =
        session.startRun(GpxPlaybackSource(route, runScope), SimpleChaseEngine(), runScope)

    @Test
    fun theScreensSeeTheRunTheServiceStarted() = runTest {
        val session = RunSession(backgroundScope, InMemoryRunRepository())
        assertEquals(RunState.Idle, session.snapshot.value.state)

        assertNotNull(startRun(session, serviceScope()))
        advanceTimeBy(60_500) // fixes at 0 to 60 s
        val running = session.snapshot.value
        assertEquals(RunState.Running, running.state)
        assertEquals(route[60], running.runner)
        assertEquals(180.0, running.distanceM, 1.0)

        assertTrue(session.pause())
        runCurrent()
        assertEquals(RunState.Paused, session.snapshot.value.state)
        assertTrue(session.resume())
        runCurrent()
        assertEquals(RunState.Running, session.snapshot.value.state)
    }

    @Test
    fun theSummaryIsSavedEvenWhenTheServiceEndsRightAfterStop() = runTest {
        val repository = InMemoryRunRepository()
        val session = RunSession(backgroundScope, repository)
        val runScope = serviceScope()

        startRun(session, runScope)
        advanceTimeBy(60_500)
        assertTrue(session.stop())
        runScope.cancel() // RunService ends as soon as the run is finished
        runCurrent()

        val shown = session.snapshot.value
        assertEquals(RunState.Finished, shown.state)
        assertEquals(shown.summary, repository.all().single())
        assertEquals(60L, shown.summary!!.durationS)
    }

    @Test
    fun eachFinishedRunIsHandedOnOnce() = runTest {
        val finished = mutableListOf<RunSummary>()
        val session = RunSession(backgroundScope, InMemoryRunRepository(), onFinished = { finished += it })

        startRun(session, serviceScope())
        advanceTimeBy(60_500)
        assertTrue(finished.isEmpty()) // not while the run is going
        session.stop()
        session.stop() // a second Stop doesn't hand it on again
        runCurrent()

        assertEquals(listOf(session.snapshot.value.summary), finished)
    }

    @Test
    fun onlyOneRunAtATimeAndResetGoesBackToHome() = runTest {
        val session = RunSession(backgroundScope, InMemoryRunRepository())

        assertNotNull(startRun(session, serviceScope()))
        assertNull(startRun(session, serviceScope())) // a second Start while running does nothing
        advanceTimeBy(10_500)
        session.stop()
        runCurrent()
        assertEquals(RunState.Finished, session.snapshot.value.state) // the summary shows

        assertTrue(session.reset()) // "Back to menu"
        assertEquals(RunState.Idle, session.snapshot.value.state)
        assertNull(session.snapshot.value.summary)
        assertNotNull(startRun(session, serviceScope())) // a new run can start
    }

    @Test
    fun playAgainGoesStraightFromTheSummaryToANewRun() = runTest {
        val repository = InMemoryRunRepository()
        val session = RunSession(backgroundScope, repository)

        startRun(session, serviceScope())
        advanceTimeBy(60_500)
        session.stop()
        runCurrent()
        val first = session.snapshot.value.summary!!

        assertNotNull(startRun(session, serviceScope())) // "play again": no Reset in between
        runCurrent()
        val again = session.snapshot.value
        assertEquals(RunState.Running, again.state)
        assertNull(again.summary) // the new run, from zero: nothing of the old one is left on screen
        assertEquals(0.0, again.distanceM, 0.0)
        assertEquals(listOf(route[0]), again.route) // only the new run's own first position

        advanceTimeBy(30_500)
        assertTrue(session.stop())
        runCurrent()
        val second = session.snapshot.value.summary!!
        assertEquals(30L, second.durationS)
        assertEquals(listOf(first, second), repository.all()) // both runs are kept, each once
    }

    @Test
    fun withoutARunTheButtonsDoNothing() = runTest {
        val session = RunSession(backgroundScope, InMemoryRunRepository())
        assertFalse(session.pause())
        assertFalse(session.resume())
        assertFalse(session.stop())
        assertFalse(session.reset())
        assertEquals(RunState.Idle, session.snapshot.value.state)
    }
}

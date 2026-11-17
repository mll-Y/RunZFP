package com.runz.run

import com.runz.chase.SimpleChaseEngine
import com.runz.core.RunState
import com.runz.data.InMemoryRunRepository
import com.runz.location.gpx.GpxPlaybackSource
import com.runz.location.gpx.SampleRoutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One whole run on fake data, on a laptop: a GPX route goes into the fake chase and comes out as a summary.
 * The test clock is fake: advanceTimeBy() plays minutes of route in milliseconds.
 * (advanceUntilIdle() is not used: it skips work in backgroundScope.)
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RunControllerTest {
    private val route = SampleRoutes.load() // made up: 300 fixes, 1 s apart, 3 m/s, about 897 m

    private fun controller(scope: CoroutineScope, repository: InMemoryRunRepository) = RunController(
        source = GpxPlaybackSource(route, scope),
        chase = SimpleChaseEngine(),
        repository = repository,
        scope = scope,
        clock = { 1_000L },
    )

    @Test
    fun aGpxRouteGoesThroughTheChaseAndComesOutAsASummary() = runTest {
        val repository = InMemoryRunRepository()
        val run = controller(backgroundScope, repository)

        assertTrue(run.start())
        advanceTimeBy(300_000) // the whole 5-minute route
        val last = run.snapshot.value
        assertEquals(RunState.Running, last.state)
        assertEquals(route.last(), last.runner)
        assertEquals(3, last.chase!!.zombies.size)

        assertTrue(run.stop())
        runCurrent() // lets the save finish

        val saved = repository.all().single()
        assertEquals(run.snapshot.value.summary, saved)
        assertEquals(1_000L, saved.startedAtMs)
        assertEquals(299L, saved.durationS)
        assertEquals(897.0, saved.distanceM, 1.0)
        assertTrue(saved.escaped) // 3 m/s outruns the fake zombies' 2 m/s
        assertEquals(3, saved.zombiesEscaped)
    }

    @Test
    fun theRouteIsKeptInMemoryForTheMapAndIsGoneAtReset() = runTest {
        val repository = InMemoryRunRepository()
        val run = controller(backgroundScope, repository)

        run.start()
        advanceTimeBy(10_500) // fixes at 0 to 10 s
        assertEquals(route.take(11), run.snapshot.value.route)
        run.pause()
        advanceTimeBy(5_000) // fixes while paused aren't part of the route
        assertEquals(11, run.snapshot.value.route.size)

        run.stop()
        runCurrent()
        assertEquals(11, run.snapshot.value.route.size) // still there for the summary map
        assertTrue(run.reset())
        assertTrue(run.snapshot.value.route.isEmpty()) // gone: it was never saved anywhere
    }

    @Test
    fun timeAndDistanceWhilePausedAreNotCounted() = runTest {
        val repository = InMemoryRunRepository()
        val run = controller(backgroundScope, repository)

        run.start()
        advanceTimeBy(60_500) // fixes at 0 to 60 s
        assertTrue(run.pause())
        val atPause = run.snapshot.value
        advanceTimeBy(60_000) // the route goes on, but nothing is counted
        assertEquals(atPause.distanceM, run.snapshot.value.distanceM, 0.0)
        assertEquals(atPause.chase, run.snapshot.value.chase)

        assertTrue(run.resume())
        advanceTimeBy(200_000) // the rest of the route
        run.stop()
        runCurrent()

        // Counted: 0 to 60 s, then 121 to 299 s (the first fix after resuming restarts the count) = 238 s.
        val summary = repository.all().single()
        assertEquals(238L, summary.durationS)
        assertEquals(238 * 3.0, summary.distanceM, 1.0)
    }
}

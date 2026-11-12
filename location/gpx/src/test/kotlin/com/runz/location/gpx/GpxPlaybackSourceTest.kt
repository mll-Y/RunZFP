package com.runz.location.gpx

import com.runz.core.Fix
import com.runz.core.LocationEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The test clock is fake: advanceTimeBy() moves it forward and runs what was due, with no real waiting.
 * (advanceUntilIdle() is not used: it skips work in backgroundScope.)
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GpxPlaybackSourceTest {
    @Test
    fun playsEveryFixInOrderWithTheRecordedGaps() = runTest {
        val route = SampleRoutes.load()
        val source = GpxPlaybackSource(route, backgroundScope)
        val received = mutableListOf<Fix>()
        backgroundScope.launch {
            source.events.collect { if (it is LocationEvent.Update) received += it.fix }
        }

        source.start()
        runCurrent()
        assertEquals(1, received.size) // the first fix comes at once

        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(11, received.size) // then one per second

        advanceTimeBy(300_000) // past the end of the 5-minute route
        assertEquals(route, received)
    }

    @Test
    fun stopEndsThePlayback() = runTest {
        val source = GpxPlaybackSource(SampleRoutes.load(), backgroundScope)
        var count = 0
        backgroundScope.launch { source.events.collect { count++ } }

        source.start()
        advanceTimeBy(4_500) // fixes at 0, 1, 2, 3 and 4 seconds
        source.stop()
        advanceTimeBy(60_000)
        assertEquals(5, count)
    }
}

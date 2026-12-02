package com.runz

import com.runz.chase.SimpleChaseEngine
import com.runz.core.RunState
import com.runz.data.InMemoryRunRepository
import com.runz.location.gpx.GpxPlaybackSource
import com.runz.location.gpx.SampleRoutes
import com.runz.run.RunController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NavigationTest {
    @Test
    fun eachRunStateHasItsScreen() {
        assertEquals(Screen.Home, screenFor(RunState.Idle, settingsOpen = false))
        assertEquals(Screen.Settings, screenFor(RunState.Idle, settingsOpen = true))
        assertEquals(Screen.Run, screenFor(RunState.Running, settingsOpen = false))
        assertEquals(Screen.Run, screenFor(RunState.Paused, settingsOpen = false))
        assertEquals(Screen.Summary, screenFor(RunState.Finished, settingsOpen = false))
    }

    @Test
    fun settingsOpensOverHomeAndTheSummaryButNeverDuringARun() {
        assertEquals(Screen.Settings, screenFor(RunState.Idle, settingsOpen = true))
        // From the summary, to set a display name before sharing the run. Back shows the summary again.
        assertEquals(Screen.Settings, screenFor(RunState.Finished, settingsOpen = true))
        assertEquals(Screen.Run, screenFor(RunState.Running, settingsOpen = true))
        assertEquals(Screen.Run, screenFor(RunState.Paused, settingsOpen = true))
    }

    @Test
    fun theButtonsMoveFromHomeToRunToSummaryAndBack() = runTest {
        val run = RunController(
            GpxPlaybackSource(SampleRoutes.load(), backgroundScope),
            SimpleChaseEngine(),
            InMemoryRunRepository(),
            backgroundScope,
        )
        fun screen() = screenFor(run.snapshot.value.state, settingsOpen = false)

        assertEquals(Screen.Home, screen())
        run.start()   // Home: "Start run"
        advanceTimeBy(5_000)
        assertEquals(Screen.Run, screen())
        run.pause()   // Run: "Pause"
        assertEquals(RunState.Paused, run.snapshot.value.state)
        run.resume()  // Run: "Resume"
        assertEquals(RunState.Running, run.snapshot.value.state)
        run.stop()    // Run: "Stop"
        assertEquals(Screen.Summary, screen())
        run.reset()   // Summary: "Back to home"
        assertEquals(Screen.Home, screen())
    }
}

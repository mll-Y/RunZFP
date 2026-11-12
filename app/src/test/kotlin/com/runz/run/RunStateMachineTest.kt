package com.runz.run

import com.runz.core.RunState
import com.runz.run.RunCommand.Pause
import com.runz.run.RunCommand.Reset
import com.runz.run.RunCommand.Resume
import com.runz.run.RunCommand.Start
import com.runz.run.RunCommand.Stop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunStateMachineTest {
    @Test
    fun aWholeRunGoesThroughEveryState() {
        var state = RunState.Idle
        for ((command, expected) in listOf(
            Start to RunState.Running,
            Pause to RunState.Paused,
            Resume to RunState.Running,
            Pause to RunState.Paused,
            Stop to RunState.Finished,
            Reset to RunState.Idle,
        )) {
            state = RunStateMachine.next(state, command)!!
            assertEquals(expected, state)
        }
    }

    @Test
    fun stopWorksFromRunningToo() {
        assertEquals(RunState.Finished, RunStateMachine.next(RunState.Running, Stop))
    }

    @Test
    fun commandsThatMakeNoSenseAreRefused() {
        assertNull(RunStateMachine.next(RunState.Idle, Pause))
        assertNull(RunStateMachine.next(RunState.Idle, Stop))
        assertNull(RunStateMachine.next(RunState.Running, Start))
        assertNull(RunStateMachine.next(RunState.Running, Resume))
        assertNull(RunStateMachine.next(RunState.Paused, Pause))
        assertNull(RunStateMachine.next(RunState.Finished, Start))
    }
}

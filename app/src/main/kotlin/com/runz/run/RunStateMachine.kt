package com.runz.run

import com.runz.core.RunState

/** What the runner can ask for (FR-06, backlog "Run control"). */
enum class RunCommand { Start, Pause, Resume, Stop, Reset }

/**
 * The run state machine: which command moves a run from one state to the next.
 *
 *   Idle --Start--> Running --Pause--> Paused --Resume--> Running
 *   Running or Paused --Stop--> Finished --Reset--> Idle
 *
 * RunController also uses these moves by itself: Pause when the GPS signal is lost, Resume when it's back,
 * and Stop when the chase is over.
 */
object RunStateMachine {
    /** The next state, or null if the command isn't allowed in this state. */
    fun next(state: RunState, command: RunCommand): RunState? = when (state) {
        RunState.Idle -> if (command == RunCommand.Start) RunState.Running else null
        RunState.Running -> when (command) {
            RunCommand.Pause -> RunState.Paused
            RunCommand.Stop -> RunState.Finished
            else -> null
        }
        RunState.Paused -> when (command) {
            RunCommand.Resume -> RunState.Running
            RunCommand.Stop -> RunState.Finished
            else -> null
        }
        RunState.Finished -> if (command == RunCommand.Reset) RunState.Idle else null
    }
}

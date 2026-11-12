package com.runz.core

/** The four states of a run. The rules for moving between them are in the app module (RunStateMachine). */
enum class RunState { Idle, Running, Paused, Finished }

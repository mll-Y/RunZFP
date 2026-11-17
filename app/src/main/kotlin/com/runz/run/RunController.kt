package com.runz.run

import com.runz.core.ChaseEngine
import com.runz.core.ChaseState
import com.runz.core.Difficulty
import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.LocationEvent
import com.runz.core.LocationSource
import com.runz.core.RunRepository
import com.runz.core.RunState
import com.runz.core.RunSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the screens need to know about the current run. */
data class RunSnapshot(
    val state: RunState = RunState.Idle,
    val runner: Fix? = null,
    val chase: ChaseState? = null,
    val distanceM: Double = 0.0,
    /** Running time without pauses, in milliseconds. */
    val activeMs: Long = 0,
    val gpsLost: Boolean = false,
    val summary: RunSummary? = null,
)

/**
 * One run from start to summary: fixes come in from the LocationSource, go through the ChaseEngine,
 * and at Stop a RunSummary is made and saved in the RunRepository.
 *
 * Plain Kotlin with no Android code, so the whole run can be tested on a laptop (RunControllerTest).
 * Works with any LocationSource, ChaseEngine and RunRepository: the fakes now, the real ones later.
 * In the app, RunService makes one for each run (through RunSession) and keeps it going with the screen off.
 *
 * @param scope where the run listens to the LocationSource. It may end right after Stop.
 * @param saveScope where the summary is saved at Stop. RunSession passes one that lives as long as the app,
 *  so ending RunService right after Stop can't cut the save off.
 */
class RunController(
    private val source: LocationSource,
    private val chase: ChaseEngine,
    private val repository: RunRepository,
    private val scope: CoroutineScope,
    private val difficulty: Difficulty = Difficulty.Normal,
    private val clock: () -> Long = System::currentTimeMillis,
    private val saveScope: CoroutineScope = scope,
) {
    private val _snapshot = MutableStateFlow(RunSnapshot())
    val snapshot: StateFlow<RunSnapshot> = _snapshot.asStateFlow()

    private var listening: Job? = null
    private var startedAtMs = 0L
    private var chaseStarted = false
    private var everCaught = false

    /** The last fix that counted for distance and time. Cleared on pause, so the paused part isn't counted. */
    private var lastCounted: Fix? = null

    fun start(): Boolean {
        if (!allowed(RunCommand.Start)) return false
        startedAtMs = clock()
        chaseStarted = false
        everCaught = false
        lastCounted = null
        _snapshot.value = RunSnapshot(state = RunState.Running)
        listening = scope.launch { source.events.collect { onEvent(it) } }
        // NFR-05: location is tracked only during a run: started here, stopped in stop().
        // The app only gets here after the location check (FR-19), inside RunService (NFR-04).
        source.start()
        return true
    }

    /** Pausing also freezes the chase (backlog, "Run control"). */
    fun pause(): Boolean {
        if (!allowed(RunCommand.Pause)) return false
        chase.pause()
        lastCounted = null
        _snapshot.update { it.copy(state = RunState.Paused) }
        return true
    }

    fun resume(): Boolean {
        if (!allowed(RunCommand.Resume)) return false
        chase.resume()
        _snapshot.update { it.copy(state = RunState.Running) }
        return true
    }

    fun stop(): Boolean {
        if (!allowed(RunCommand.Stop)) return false
        source.stop()
        listening?.cancel()
        listening = null
        val current = _snapshot.value
        val escaped = !everCaught
        val summary = RunSummary(
            startedAtMs = startedAtMs,
            durationS = current.activeMs / 1000,
            distanceM = current.distanceM,
            escaped = escaped,
            // Placeholder rule until Denzel defines what an escape is. TODO(Denzel)
            zombiesEscaped = if (escaped) current.chase?.zombies?.size ?: 0 else 0,
        )
        _snapshot.value = current.copy(state = RunState.Finished, summary = summary)
        saveScope.launch { repository.save(summary) }
        return true
    }

    /** From the summary back to Home, ready for a new run. */
    fun reset(): Boolean {
        if (!allowed(RunCommand.Reset)) return false
        _snapshot.value = RunSnapshot()
        return true
    }

    private fun allowed(command: RunCommand) = RunStateMachine.next(_snapshot.value.state, command) != null

    private fun onEvent(event: LocationEvent) {
        when (event) {
            is LocationEvent.Update -> onFix(event.fix)
            // TODO(Anatoli, Denzel): what the run and the chase do while the GPS signal is lost.
            LocationEvent.Lost -> _snapshot.update { it.copy(gpsLost = true) }
            LocationEvent.Recovered -> _snapshot.update { it.copy(gpsLost = false) }
        }
    }

    private fun onFix(fix: Fix) {
        val current = _snapshot.value
        if (current.state != RunState.Running) return // paused: fixes are ignored and the chase stays frozen

        if (!chaseStarted) {
            chase.start(fix, difficulty)
            chaseStarted = true
        }
        val previous = lastCounted
        val addedM = previous?.let { Geo.distanceM(it, fix) } ?: 0.0
        val addedMs = previous?.let { (fix.timeMs - it.timeMs).coerceAtLeast(0) } ?: 0L
        lastCounted = fix

        val chaseState = chase.onFix(fix)
        everCaught = everCaught || chaseState.caught
        _snapshot.value = current.copy(
            runner = fix,
            chase = chaseState,
            distanceM = current.distanceM + addedM,
            activeMs = current.activeMs + addedMs,
        )
    }
}

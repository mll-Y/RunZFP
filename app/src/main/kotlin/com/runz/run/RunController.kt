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
import com.runz.core.RunRepository
import com.runz.core.RunState
import com.runz.core.RunSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Why a run is paused. */
enum class PauseReason {
    /** The runner tapped Pause. Only the runner resumes it. */
    Runner,

    /** The GPS signal was lost. The run resumes by itself when the signal is back (Rafiq, 17 Nov 2026). */
    SignalLost,
}

/** Everything the screens need to know about the current run. */
data class RunSnapshot(
    val state: RunState = RunState.Idle,
    val runner: Fix? = null,
    val chase: ChaseState? = null,
    val distanceM: Double = 0.0,
    /** Running time without pauses, in milliseconds. */
    val activeMs: Long = 0,
    val gpsLost: Boolean = false,
    /** Why the run is paused, or null while it isn't. */
    val pausedBy: PauseReason? = null,
    /**
     * The route so far, for the map during the run and on the summary. In memory only: it's never saved and isn't
     * part of [RunSummary], and it's gone at Reset (Rafiq, 16 Nov 2026; Ellia's rules, 17 Nov 2026).
     */
    val route: List<Fix> = emptyList(),
    val summary: RunSummary? = null,
    /**
     * The runner tapped Stop, so the chase didn't end: the summary says "Run Stopped", not "You Survived" or
     * "You Died" (Rafiq, 7 Dec 2026). False when the chase ended the run.
     */
    val stoppedByRunner: Boolean = false,
    /**
     * The game mode and difficulty this run was started with. The run screen shows its own goal from these, so it
     * still shows the right one when the app is opened again while the run goes on. Null when there is no run.
     */
    val gameMode: GameMode? = null,
    val difficulty: Difficulty? = null,
    /** The running time ([activeMs]) when a zombie last caught the runner, or null if none has yet. */
    val lastCatchAtMs: Long? = null,
)

/** How long the run screen says the runner was caught, in running time: long enough to notice in a glance. */
const val CAUGHT_SHOWN_MS = 3_000L

/** True for [CAUGHT_SHOWN_MS] of running time after a zombie caught the runner. */
fun RunSnapshot.caughtRecently(): Boolean = lastCatchAtMs?.let { activeMs - it < CAUGHT_SHOWN_MS } ?: false

/**
 * One run from start to summary: fixes come in from the LocationSource, go through the ChaseEngine,
 * and at the end a RunSummary is made and saved in the RunRepository.
 *
 * The run's own rules (Rafiq, 17 Nov 2026; docs/decisions.md, "The run's own rules"):
 * - It ends by itself when the chase is over: the timer ran out (escaped) or the last life is gone.
 * - It pauses by itself when the GPS signal is lost, and resumes by itself when the signal is back.
 * - While the chase is frozen because the runner is too fast (FR-21), time and distance don't count.
 * - The run clock ticks on its own between GPS positions, so it moves every second instead of stopping and jumping
 *   when positions come late (Rafiq, 27 Nov 2026). It waits after [HOLD_AFTER_MS] without a position, and the time
 *   between two positions still counts in full once the next one comes. It never goes backwards.
 *
 * Plain Kotlin with no Android code, so the whole run can be tested on a laptop (RunControllerTest, RunRulesTest).
 * Works with any LocationSource, ChaseEngine and RunRepository: the fakes now, the real ones later.
 * In the app, RunService makes one for each run (through RunSession) and keeps it going with the screen off.
 *
 * @param scope where the run listens to the LocationSource. It may end right after the run finishes.
 * @param saveScope where the summary is saved at the end. RunSession passes one that lives as long as the app,
 *  so ending RunService right after the run finishes can't cut the save off.
 * @param onFinished gets the summary once, when the run ends.
 * @param clock a steady clock in milliseconds that the shown run time ticks by. Not the time of day: the phone's time
 *  can be set forward or back during a run (a network time update, or by hand), and the run time must not jump.
 * @param wallClock the time of day, for when the run started ([RunSummary.startedAtMs]).
 */
class RunController(
    private val source: LocationSource,
    private val chase: ChaseEngine,
    private val repository: RunRepository,
    private val scope: CoroutineScope,
    private val difficulty: Difficulty = Difficulty.Normal,
    private val gameMode: GameMode = GameMode.Endless,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    private val saveScope: CoroutineScope = scope,
    private val onFinished: (RunSummary) -> Unit = {},
    private val wallClock: () -> Long = System::currentTimeMillis,
) {
    private val _snapshot = MutableStateFlow(RunSnapshot())
    val snapshot: StateFlow<RunSnapshot> = _snapshot.asStateFlow()

    private var listening: Job? = null
    private var ticking: Job? = null
    private var startedAtMs = 0L
    private var chaseStarted = false
    private var everCaught = false

    /**
     * The last fix that counted for distance and time. Cleared on a pause and during a freeze,
     * so those parts aren't counted.
     */
    private var lastCounted: Fix? = null

    /** The running time counted from the positions' own times, as before the clock ticked on its own. */
    private var countedMs = 0L

    /** When ([clock]) the last counted position came in, or null while the clock waits (paused, frozen, no position yet). */
    private var lastCountedAt: Long? = null

    fun start(): Boolean {
        if (!allowed(RunCommand.Start)) return false
        startedAtMs = wallClock()
        chaseStarted = false
        everCaught = false
        lastCounted = null
        countedMs = 0L
        lastCountedAt = null
        _snapshot.value = RunSnapshot(state = RunState.Running, gameMode = gameMode, difficulty = difficulty)
        listening = scope.launch { source.events.collect { onEvent(it) } }
        ticking = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                tick()
            }
        }
        // NFR-05: location is tracked only during a run: started here, stopped in finish().
        // The app only gets here after the location check (FR-19), inside RunService (NFR-04).
        source.start()
        return true
    }

    /** The runner taps Pause. Pausing also freezes the chase (backlog, "Run control"). */
    fun pause(): Boolean = pauseFor(PauseReason.Runner)

    /** The runner taps Resume. This also works when the run was paused because the signal was lost. */
    fun resume(): Boolean {
        if (!allowed(RunCommand.Resume)) return false
        chase.resume()
        _snapshot.update { it.copy(state = RunState.Running, pausedBy = null) }
        return true
    }

    /** The runner taps Stop. */
    fun stop(): Boolean {
        if (!allowed(RunCommand.Stop)) return false
        // Placeholder rule: whether stopping before the timer runs out counts as escaped is Denzel's call. TODO(Denzel)
        finish(escaped = !everCaught, stoppedByRunner = true)
        return true
    }

    /** From the summary back to Home, ready for a new run. */
    fun reset(): Boolean {
        if (!allowed(RunCommand.Reset)) return false
        _snapshot.value = RunSnapshot()
        return true
    }

    private fun allowed(command: RunCommand) = RunStateMachine.next(_snapshot.value.state, command) != null

    private fun pauseFor(reason: PauseReason): Boolean {
        if (!allowed(RunCommand.Pause)) return false
        chase.pause()
        stopCounting()
        _snapshot.update { it.copy(state = RunState.Paused, pausedBy = reason) }
        return true
    }

    /** Ends the run: location tracking stops (NFR-05), the chase hears it's over, and the summary is made and saved. */
    private fun finish(escaped: Boolean, stoppedByRunner: Boolean = false) {
        source.stop()
        listening?.cancel()
        listening = null
        ticking?.cancel()
        ticking = null
        chase.end()
        val current = _snapshot.value
        val summary = RunSummary(
            startedAtMs = startedAtMs,
            durationS = current.activeMs / 1000,
            distanceM = current.distanceM,
            escaped = escaped,
            // Placeholder rule until Denzel defines what an escape is. TODO(Denzel)
            zombiesEscaped = if (escaped) current.chase?.zombies?.size ?: 0 else 0,
            gameMode = gameMode,
        )
        _snapshot.value = current.copy(
            state = RunState.Finished,
            pausedBy = null,
            summary = summary,
            stoppedByRunner = stoppedByRunner,
        )
        saveScope.launch { repository.save(summary) }
        onFinished(summary)
    }

    private fun onEvent(event: LocationEvent) {
        when (event) {
            is LocationEvent.Update -> onFix(event.fix)
            // Anatoli's GPS decides when the signal counts as lost. No fixes come meanwhile, so the chase stands still.
            LocationEvent.Lost -> {
                _snapshot.update { it.copy(gpsLost = true) }
                if (_snapshot.value.state == RunState.Running) pauseFor(PauseReason.SignalLost)
            }
            LocationEvent.Recovered -> {
                _snapshot.update { it.copy(gpsLost = false) }
                // Only a pause the signal caused ends by itself. A pause the runner chose stays.
                if (_snapshot.value.pausedBy == PauseReason.SignalLost) resume()
            }
        }
    }

    private fun onFix(fix: Fix) {
        val current = _snapshot.value
        if (current.state != RunState.Running) return // paused: fixes are ignored and the chase stays frozen

        if (!chaseStarted) {
            chase.start(fix, difficulty, gameMode)
            chaseStarted = true
        }
        val chaseState = chase.onFix(fix)
        everCaught = everCaught || chaseState.caught

        // FR-21: while the chase is frozen (too fast, for example on a bike), time and distance don't count, the same
        // as a pause. Counting starts again from the first fix after the freeze.
        if (chaseState.frozen) stopCounting()
        val previous = if (chaseState.frozen) null else lastCounted
        lastCounted = if (chaseState.frozen) null else fix
        val addedM = previous?.let { Geo.distanceM(it, fix) } ?: 0.0
        val addedMs = previous?.let { (fix.timeMs - it.timeMs).coerceAtLeast(0) } ?: 0L
        countedMs += addedMs
        if (!chaseState.frozen) lastCountedAt = clock()
        // The clock may already have ticked past this position's time. It never goes backwards.
        val activeMs = maxOf(current.activeMs, countedMs)
        _snapshot.value = current.copy(
            runner = fix,
            route = current.route + fix,
            chase = chaseState,
            distanceM = current.distanceM + addedM,
            activeMs = activeMs,
            lastCatchAtMs = if (chaseState.caught) activeMs else current.lastCatchAtMs,
        )

        // The chase is over (the timer ran out, or the last life is gone), so the run ends by itself.
        chaseState.outcome?.let { finish(escaped = it == ChaseOutcome.Escaped) }
    }

    /** Moves the shown clock on between positions, up to [HOLD_AFTER_MS] after the last one. */
    private fun tick() {
        val since = lastCountedAt ?: return
        val current = _snapshot.value
        if (current.state != RunState.Running) return
        val shown = countedMs + (clock() - since).coerceIn(0, HOLD_AFTER_MS)
        if (shown > current.activeMs) _snapshot.value = current.copy(activeMs = shown)
    }

    /**
     * Stops the clock where it shows now (a pause or a freeze), so it doesn't go backwards, and counting goes on from
     * there with the next position.
     */
    private fun stopCounting() {
        countedMs = maxOf(countedMs, _snapshot.value.activeMs)
        lastCountedAt = null
        lastCounted = null
    }

    companion object {
        /** How often the shown clock moves on: often enough that each second shows on time. */
        const val TICK_MS = 250L

        /**
         * How long the clock goes on without a position. Inside, a position can take about 10 s (Anatoli, #25),
         * so the clock goes on through that. Longer than this, it waits until the next position comes.
         */
        const val HOLD_AFTER_MS = 15_000L
    }
}

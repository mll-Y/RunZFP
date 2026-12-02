package com.runz.run

import com.runz.core.ChaseEngine
import com.runz.core.LocationSource
import com.runz.core.GameMode
import com.runz.core.Difficulty
import com.runz.core.RunRepository
import com.runz.core.RunState
import com.runz.core.RunSummary
import com.runz.privacy.ConsentStore
import com.runz.privacy.canStartRun
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The current run, for the whole app. There is one per app process (`RunZApplication.session`).
 *
 * RunService owns the run: it makes the RunController, keeps it going with the screen off (NFR-04) and ends it.
 * The screens only show [snapshot] and send the runner's taps through here, so closing or rebuilding the screen
 * doesn't touch the run.
 *
 * Plain Kotlin with no Android code, so it can be tested on a laptop (RunSessionTest).
 *
 * @param scope lives as long as the app. Summaries are saved in it, so a save isn't cut off when RunService ends.
 * @param repository one for the whole app, so summaries are kept from run to run.
 * @param onFinished gets each run's summary when the run ends. The app doesn't use it since 2 Dec 2026: the score
 *  goes to the leaderboard when the runner taps "share run data" on the summary (ScoreSender).
 */
class RunSession(
    private val scope: CoroutineScope,
    val repository: RunRepository,
    private val onFinished: (RunSummary) -> Unit = {},
    private val consentStore: ConsentStore? = null,
) {
    private val _snapshot = MutableStateFlow(RunSnapshot())

    /** What the screens show: the current run, or Idle when there is none. */
    val snapshot: StateFlow<RunSnapshot> = _snapshot.asStateFlow()

    private var run: RunController? = null
    private var showing: Job? = null

    init {
        consentStore?.let { store ->
            scope.launch {
                store.consent.collect { consent ->
                    if ((!consent.onboardingComplete || !consent.canStartRun) &&
                        run?.snapshot?.value?.state in listOf(RunState.Running, RunState.Paused)
                    ) {
                        run?.stop()
                    }
                }
            }
        }
    }

    /**
     * Starts a new run. RunService calls this: it makes [source] and [runScope], and ends them when the run ends.
     * Returns null if a run is still going. A finished run that still shows its summary makes way for the new one:
     * that's "play again" on the summary, so the screen goes straight from the summary to the new run.
     */
    fun startRun(
        source: LocationSource,
        chase: ChaseEngine,
        runScope: CoroutineScope,
        gameMode: GameMode = GameMode.Endless,
        difficulty: Difficulty = Difficulty.Normal,
    ): RunController? {
        if (consentStore != null &&
            (!consentStore.consent.value.onboardingComplete || !consentStore.consent.value.canStartRun)
        ) return null
        val shown = run
        if (shown != null) {
            if (shown.snapshot.value.state != RunState.Finished) return null
            forget()
        }
        val controller = RunController(
            source, chase, repository, runScope, difficulty = difficulty, gameMode = gameMode,
            saveScope = scope, onFinished = onFinished,
        )
        run = controller
        showing = scope.launch { controller.snapshot.collect { _snapshot.value = it } }
        controller.start()
        return controller
    }

    fun pause(): Boolean = run?.pause() ?: false

    fun resume(): Boolean = run?.resume() ?: false

    fun stop(): Boolean = run?.stop() ?: false

    /** From the summary back to Home. Forgets the finished run, so a new one can start. */
    fun reset(): Boolean {
        val controller = run ?: return false
        if (!controller.reset()) return false
        forget()
        _snapshot.value = RunSnapshot()
        return true
    }

    /** Lets go of the finished run. Its summary is already saved, and its route was only ever in memory. */
    private fun forget() {
        showing?.cancel()
        showing = null
        run = null
    }
}

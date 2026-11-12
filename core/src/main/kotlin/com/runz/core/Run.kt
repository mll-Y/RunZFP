package com.runz.core

/** The four states of a run. The rules for moving between them are in the app module (RunStateMachine). */
enum class RunState { Idle, Running, Paused, Finished }

/**
 * What is kept after a run (FR-11).
 *
 * There is no route in here, on purpose: the project plan says GPS routes are never uploaded or stored
 * (Ellia's tests check this, NFR-06).
 *
 * @property durationS running time in seconds, without pauses.
 */
data class RunSummary(
    val startedAtMs: Long,
    val durationS: Long,
    val distanceM: Double,
    val escaped: Boolean,
    val zombiesEscaped: Int,
)

/** Where run summaries are kept. Owner: Divs. The skeleton's version is InMemoryRunRepository in the data module. */
interface RunRepository {
    suspend fun save(summary: RunSummary)
    suspend fun all(): List<RunSummary>
}

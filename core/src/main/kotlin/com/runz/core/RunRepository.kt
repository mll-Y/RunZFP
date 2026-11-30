package com.runz.core

/**
 * What is kept after a run (FR-11).
 *
 * There is no route in here, on purpose: the project plan says GPS routes are never uploaded or stored
 * (Ellia's tests check this, NFR-06).
 *
 * @property runId a random ID for this run, so the server never keeps it twice and one run can be deleted.
 * @property durationS running time in seconds, without pauses.
 */
data class RunSummary(
    val runId: String = java.util.UUID.randomUUID().toString(),
    val startedAtMs: Long,
    val durationS: Long,
    val distanceM: Double,
    val escaped: Boolean,
    val zombiesEscaped: Int,
    val gameMode: GameMode = GameMode.Endless,
)

/** Where run summaries are kept. Owner: Divs. The app uses HttpRunRepository (data/), which sends each run to the server. */
interface RunRepository {
    suspend fun save(summary: RunSummary)
    suspend fun all(): List<RunSummary>
    suspend fun delete(runId: String)

    /** Removes every saved summary when the runner withdraws history consent. */
    suspend fun deleteAll() {
        all().forEach { delete(it.runId) }
    }
}

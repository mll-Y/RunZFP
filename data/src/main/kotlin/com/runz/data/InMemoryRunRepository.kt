package com.runz.data

import com.runz.core.RunRepository
import com.runz.core.RunSummary
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A fake RunRepository: keeps run summaries in memory only. They are gone when the app closes.
 *
 * TODO(Divs): the real storage. Project plan: "Define the smallest data model and API; implement the
 *  database and API for completed-run summaries", with offline and error handling. The phone database
 *  (for example Room) and the server are still open (stack.md). Summaries only, never routes (NFR-06).
 */
class InMemoryRunRepository : RunRepository {
    private val mutex = Mutex()
    private val summaries = mutableListOf<RunSummary>()

    override suspend fun save(summary: RunSummary) {
        mutex.withLock { summaries += summary }
    }

    override suspend fun all(): List<RunSummary> = mutex.withLock { summaries.toList() }

    override suspend fun delete(runId: String) {
        mutex.withLock { summaries.removeAll { it.runId == runId } }
    }

    override suspend fun deleteAll() {
        mutex.withLock { summaries.clear() }
    }
}

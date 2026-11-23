package com.runz.run

import com.runz.core.RunRepository
import com.runz.core.RunSummary
import com.runz.privacy.ConsentStore

/** Summary history is saved or sent only after the runner opts in. */
class ConsentAwareRunRepository(
    private val delegate: RunRepository,
    private val consentStore: ConsentStore,
) : RunRepository {
    override suspend fun save(summary: RunSummary) {
        if (consentStore.consent.value.saveRunHistory) delegate.save(summary)
    }

    override suspend fun all(): List<RunSummary> =
        if (consentStore.consent.value.saveRunHistory) delegate.all() else emptyList()

    override suspend fun delete(runId: String) = delegate.delete(runId)

    override suspend fun deleteAll() = delegate.deleteAll()
}

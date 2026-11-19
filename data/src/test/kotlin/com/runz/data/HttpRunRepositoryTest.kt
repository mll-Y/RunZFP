package com.runz.data

import com.runz.core.RunSummary
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpRunRepositoryTest {

    @Test
    fun failedSaveIsHarmlessWhenServerIsUnreachable() = runTest {
        // Points to an unreachable host to simulate disconnected EduCloud VPN
        val config = ServerConfig.apply {
            baseUrl = "http://127.0.0.1:1"
        }
        val repository = HttpRunRepository(config = config)

        val summary = RunSummary(
            startedAtMs = System.currentTimeMillis(),
            durationS = 420,
            distanceM = 1_250.0,
            escaped = true,
            zombiesEscaped = 4
        )

        // Must not throw an exception when offline / without VPN
        repository.save(summary)

        // Verify the summary was preserved in local memory
        val saved = repository.all()
        assertEquals(1, saved.size)
        assertEquals(summary.runId, saved.first().runId)
        assertNotNull(saved.first().runId)
    }

    @Test
    fun deleteRemovesRunFromRepository() = runTest {
        val config = ServerConfig.apply {
            baseUrl = "http://127.0.0.1:1"
        }
        val repository = HttpRunRepository(config = config)

        val summary = RunSummary(
            startedAtMs = System.currentTimeMillis(),
            durationS = 180,
            distanceM = 500.0,
            escaped = false,
            zombiesEscaped = 0
        )

        repository.save(summary)
        assertEquals(1, repository.all().size)

        // Delete per Ellia's rule (AT-10, AT-11)
        repository.delete(summary.runId)
        assertTrue(repository.all().isEmpty())
    }
}

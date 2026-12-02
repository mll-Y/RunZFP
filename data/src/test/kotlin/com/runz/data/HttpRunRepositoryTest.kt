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
        // Points to an unreachable host to simulate no internet
        val repository = HttpRunRepository(testRef, baseUrl = "http://127.0.0.1:1")

        val summary = RunSummary(
            startedAtMs = System.currentTimeMillis(),
            durationS = 420,
            distanceM = 1_250.0,
            escaped = true,
            zombiesEscaped = 4
        )

        // Must not throw an exception when offline
        repository.save(summary)

        // Verify the summary was preserved in local memory
        val saved = repository.all()
        assertEquals(1, saved.size)
        assertEquals(summary.runId, saved.first().runId)
        assertNotNull(saved.first().runId)
    }

    @Test
    fun deleteRemovesRunFromRepository() = runTest {
        val repository = HttpRunRepository(testRef, baseUrl = "http://127.0.0.1:1")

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

    @Test
    fun saveSendsTheRunInTheServersFormat() = runTest {
        FakeServer(201, """{"ok":true}""").use { server ->
            val summary = RunSummary(
                runId = "a1b2c3d4-0001",
                startedAtMs = 1_795_109_400_123, // 2026-11-19T17:30:00.123Z
                durationS = 1800,
                distanceM = 4200.0,
                escaped = false,
                zombiesEscaped = 2,
            )
            HttpRunRepository(testRef, baseUrl = server.baseUrl).save(summary)

            val request = server.requests.single()
            assertEquals("POST", request.method)
            assertEquals("/api/v1/runs", request.pathAndQuery)
            assertEquals("test-install-ref", request.headers["x-user-ref"])
            assertEquals("a1b2c3d4-0001", request.headers["idempotency-key"])
            assertEquals(
                mapOf(
                    "runId" to "a1b2c3d4-0001",
                    "startedAt" to "2026-11-19T17:30:00Z",
                    "durationSeconds" to 1800.0,
                    "distanceMeters" to 4200.0,
                    // core's Pace: 1800 s over 4.2 km, rounded, as on Divs's demo run.
                    "avgPaceSecondsPerKm" to 429.0,
                    "clientAppVersion" to "1.0.0",
                ),
                Json.parse(request.body),
            )
        }
    }

    @Test
    fun aRunWithNoDistanceIsSentWithPaceZero() = runTest {
        val sent = Json.parse(HttpRunRepository.payload(RunSummary(startedAtMs = 0, durationS = 30, distanceM = 0.0, escaped = false, zombiesEscaped = 0))) as Map<*, *>
        assertEquals(0.0, sent["avgPaceSecondsPerKm"])
        assertEquals("1970-01-01T00:00:00Z", sent["startedAt"])
    }
}

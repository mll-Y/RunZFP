package com.runz.data

import com.runz.core.RunSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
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

    private fun run(id: String) =
        RunSummary(runId = id, startedAtMs = 0, durationS = 60, distanceM = 200.0, escaped = false, zombiesEscaped = 0)

    @Test
    fun aDeleteTheServerCouldntDoIsTriedAgainUntilItIsConfirmed() = runTest {
        // Ellia's rule (AT-10, AT-11): turning history off deletes the runs on the server too. Before, a delete that
        // failed (no internet, a server error) was forgotten, and the run stayed on the server.
        var deletes = 0
        FakeServer(201, statusFor = { if (it.method == "DELETE") (if (++deletes == 1) 503 else 204) else 201 }).use { server ->
            val repository = HttpRunRepository(testRef, baseUrl = server.baseUrl)
            repository.save(run("r1"))

            repository.deleteAll() // the first try fails, the next one works

            assertTrue(repository.all().isEmpty()) // gone from the phone's history at once
            assertEquals(listOf("DELETE /api/v1/runs/r1", "DELETE /api/v1/runs/r1"), server.requests.filter { it.method == "DELETE" }.map { "${it.method} ${it.pathAndQuery}" })
            repository.deleteAll()
            assertEquals(2, deletes) // confirmed, so not sent again
        }
    }

    @Test
    fun aDeleteWithoutInternetIsRememberedForTheNextOne() = runTest {
        var online = false
        FakeServer(201, statusFor = { if (it.method == "DELETE" && !online) 503 else 204 }).use { server ->
            val repository = HttpRunRepository(testRef, baseUrl = server.baseUrl)
            repository.save(run("r1"))
            repository.deleteAll() // fails on every try
            assertTrue(repository.all().isEmpty())

            online = true
            repository.delete("r2") // the next delete sends the one still waiting too
            val sent = server.requests.filter { it.method == "DELETE" }.map { it.pathAndQuery }
            assertEquals(HttpRunRepository.RETRY_WAITS_MS.size, sent.count { it == "/api/v1/runs/r1" } - 1)
            assertEquals(listOf("/api/v1/runs/r1", "/api/v1/runs/r2"), sent.takeLast(2))
        }
    }

    @Test
    fun aDeleteNeverOvertakesTheUploadOfTheSameRun() = runBlocking {
        // The run is still being uploaded on a slow network when the runner turns history off. Before, the delete went
        // out at the same time, found nothing yet (404, taken as done), and the upload then left the run on the server.
        FakeServer(
            201,
            statusFor = { if (it.method == "DELETE") 204 else 201 },
            slowMs = { if (it.method == "POST") 500L else 0L },
        ).use { server ->
            val repository = HttpRunRepository(testRef, baseUrl = server.baseUrl)
            val upload = async(Dispatchers.Default) { repository.save(run("r1")) }
            while (server.requests.none { it.method == "POST" }) delay(5)

            repository.deleteAll()
            upload.await()

            assertEquals(listOf("POST /api/v1/runs", "DELETE /api/v1/runs/r1"), server.answered.toList())
        }
    }
}

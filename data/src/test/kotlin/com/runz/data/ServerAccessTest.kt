package com.runz.data

import com.runz.core.GameMode
import com.runz.core.RunSummary
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Divs's server is behind Cloudflare Access since 1 Dec 2026: every request carries the app's access token in two
 * headers, or Cloudflare blocks it. The tests use a made-up token; the real one is never in the repo.
 */
class ServerAccessTest {
    private val token = ServerAccess("test-client.access", "test-secret")

    @Test
    fun theServerIsHttps() {
        assertTrue(ServerConfig.BASE_URL.startsWith("https://"))
    }

    @Test
    fun everyLeaderboardRequestCarriesTheToken() = runTest {
        FakeServer(200, """{"entries":[]}""").use { server ->
            val board = HttpLeaderboard(baseUrl = server.baseUrl, access = token)
            board.top(GameMode.Endless, 5)
            board.submit("swift otter", 12, GameMode.Endless)

            assertEquals(2, server.requests.size)
            server.requests.forEach { request ->
                assertEquals("test-client.access", request.headers["cf-access-client-id"])
                assertEquals("test-secret", request.headers["cf-access-client-secret"])
                assertEquals("demo-device-001", request.headers["x-user-ref"]) // still sent, as before
            }
        }
    }

    @Test
    fun everyRunRequestCarriesTheToken() = runTest {
        FakeServer(200, """{"ok":true}""").use { server ->
            val runs = HttpRunRepository(baseUrl = server.baseUrl, access = token)
            runs.save(RunSummary(runId = "r1", startedAtMs = 0, durationS = 60, distanceM = 200.0, escaped = false, zombiesEscaped = 0))
            runs.all()
            runs.delete("r1")

            assertEquals(listOf("POST", "GET", "DELETE"), server.requests.map { it.method })
            server.requests.forEach { request ->
                assertEquals("test-client.access", request.headers["cf-access-client-id"])
                assertEquals("test-secret", request.headers["cf-access-client-secret"])
            }
        }
    }

    @Test
    fun aBuildWithoutATokenSendsNoAccessHeaders() = runTest {
        FakeServer(200, """{"entries":[]}""").use { server ->
            HttpLeaderboard(baseUrl = server.baseUrl, access = ServerAccess("", "")).top(GameMode.Endless, 5)
            val request = server.requests.single()
            assertNull(request.headers["cf-access-client-id"])
            assertNull(request.headers["cf-access-client-secret"])
        }
    }

    @Test
    fun theSecretIsNeverPrinted() {
        assertFalse(token.toString().contains("test-secret"))
        assertFalse(token.toString().contains("test-client"))
    }
}

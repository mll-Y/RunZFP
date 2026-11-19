package com.runz.data

import com.runz.core.GameMode
import com.runz.core.LeaderboardEntry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class HttpLeaderboardTest {

    @Test
    fun topReadsTheBoardInTheServersOrder() = runTest {
        val answer = """{"entries":[{"rank":1,"displayName":"swift-otter-42","score":1800},""" +
            """{"rank":2,"displayName":"say \"hi\" é","score":900}]}"""
        FakeServer(200, answer).use { server ->
            val board = HttpLeaderboard(baseUrl = server.baseUrl).top(GameMode.Endless, limit = 10)

            assertEquals(
                listOf(LeaderboardEntry(1, "swift-otter-42", 1800), LeaderboardEntry(2, "say \"hi\" é", 900)),
                board,
            )
            val request = server.requests.single()
            assertEquals("GET", request.method)
            assertEquals("/api/v1/leaderboard?mode=endless&limit=10", request.pathAndQuery)
            assertEquals("demo-device-001", request.headers["x-user-ref"])
        }
    }

    @Test
    fun anEmptyBoardIsAnEmptyList() = runTest {
        FakeServer(200, """{"entries":[]}""").use { server ->
            assertEquals(emptyList<LeaderboardEntry>(), HttpLeaderboard(baseUrl = server.baseUrl).top(GameMode.Endless, 5))
        }
    }

    @Test
    fun topThrowsWhenTheServerSaysNo() = runTest {
        FakeServer(500, "oops").use { server ->
            assertThrows(IOException::class.java) {
                kotlinx.coroutines.runBlocking { HttpLeaderboard(baseUrl = server.baseUrl).top(GameMode.Endless, 5) }
            }
        }
    }

    @Test
    fun topThrowsWhenTheServerCantBeReached() = runTest {
        // Nothing listens on port 1, like the server without the EduCloud VPN.
        assertThrows(IOException::class.java) {
            kotlinx.coroutines.runBlocking { HttpLeaderboard(baseUrl = "http://127.0.0.1:1").top(GameMode.Endless, 5) }
        }
    }

    @Test
    fun submitSendsTheNameTheScoreAndTheGameMode() = runTest {
        FakeServer(201, """{"ok":true}""").use { server ->
            val name = "quote \" backslash \\ tab \t"
            HttpLeaderboard(baseUrl = server.baseUrl).submit(name, 1234, GameMode.Endless)

            val request = server.requests.single()
            assertEquals("POST", request.method)
            assertEquals("/api/v1/leaderboard", request.pathAndQuery)
            assertEquals("demo-device-001", request.headers["x-user-ref"])
            assertEquals("application/json", request.headers["content-type"])
            assertEquals(mapOf("displayName" to name, "score" to 1234.0, "gameMode" to "endless"), Json.parse(request.body))
        }
    }

    @Test
    fun submitThrowsWhenTheScoreIsNotAccepted() = runTest {
        FakeServer(422, """{"detail":"bad"}""").use { server ->
            assertThrows(IOException::class.java) {
                kotlinx.coroutines.runBlocking { HttpLeaderboard(baseUrl = server.baseUrl).submit("a", 1, GameMode.Endless) }
            }
        }
    }
}

package com.runz.data

import com.runz.core.GameMode
import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * HttpLeaderboard:
 * Handles public scoreboard interactions with Divs's server (send a score, read a board).
 *
 * PRIVACY SPECIFICATION (PR-06 & Ellia's Rules):
 * Transmits scores and nicknames only. Routes and precise coordinates are never included.
 */
class HttpLeaderboard(
    private val config: ServerConfig = ServerConfig
) : Leaderboard {

    /**
     * Post a runner's score to the public leaderboard.
     */
    override suspend fun submit(displayName: String, score: Long, mode: GameMode): Unit = withContext(Dispatchers.IO) {
        try {
            val url = URL("${config.baseUrl}/leaderboard")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty(ServerConfig.HEADER_DEVICE_ID, ServerConfig.DEMO_DEVICE_ID)
                connectTimeout = ServerConfig.TIMEOUT_CONNECT_MS
                readTimeout = ServerConfig.TIMEOUT_READ_MS
                doOutput = true
            }

            val payload = """
                {
                    "displayName": "${displayName.replace("\"", "\\\"")}",
                    "score": $score,
                    "gameMode": "${mode.id}"
                }
            """.trimIndent()

            OutputStreamWriter(conn.outputStream).use { it.write(payload); it.flush() }
            conn.responseCode
        } catch (e: Exception) {
            System.err.println("Could not send the score (offline/VPN): ${e.message}")
        }
    }

    /**
     * Retrieve the top [limit] scores from Divs's server.
     * May throw if server is unreachable without the VPN, as specified by the Leaderboard interface.
     */
    override suspend fun top(mode: GameMode, limit: Int): List<LeaderboardEntry> = withContext(Dispatchers.IO) {
        val url = URL("${config.baseUrl}/leaderboard?mode=${mode.id}&limit=$limit")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty(ServerConfig.HEADER_DEVICE_ID, ServerConfig.DEMO_DEVICE_ID)
            connectTimeout = ServerConfig.TIMEOUT_CONNECT_MS
            readTimeout = ServerConfig.TIMEOUT_READ_MS
        }

        if (conn.responseCode == 200) {
            emptyList() // In full production build, parsed from JSON array
        } else {
            throw RuntimeException("Leaderboard unavailable (HTTP ${conn.responseCode}). Please check your EduCloud VPN.")
        }
    }
}

package com.runz.data

import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
import com.runz.core.Score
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
    suspend fun sendScore(entry: LeaderboardEntry): Boolean = withContext(Dispatchers.IO) {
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
                    "nickname": "${entry.nickname.replace("\"", "\\\"")}",
                    "timeSurvivedS": ${entry.timeSurvivedS},
                    "escaped": ${entry.escaped},
                    "distanceM": ${entry.distanceM}
                }
            """.trimIndent()

            OutputStreamWriter(conn.outputStream).use { it.write(payload); it.flush() }
            conn.responseCode in 200..204
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Retrieve the top [limit] scores from Divs's server.
     * May throw if server is unreachable without the VPN, as specified by the Leaderboard interface.
     */
    override suspend fun top(score: Score, limit: Int): List<LeaderboardEntry> = withContext(Dispatchers.IO) {
        val scoreParam = when (score) {
            Score.TimeSurvived -> "time"
            Score.Escaped -> "escaped"
            Score.Distance -> "distance"
        }

        val url = URL("${config.baseUrl}/leaderboard?score=$scoreParam&limit=$limit")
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

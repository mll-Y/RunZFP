package com.runz.data

import com.runz.core.GameMode
import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * HttpLeaderboard:
 * Handles public scoreboard interactions with Divs's server (send a score, read a board).
 * `POST /leaderboard` takes `{"displayName", "score", "gameMode"}`, and the server keeps each player's best per
 * game mode. `GET /leaderboard?mode=…&limit=…` answers `{"entries": [{"rank", "displayName", "score"}]}`,
 * already ranked, best first.
 *
 * PRIVACY SPECIFICATION (PR-06 & Ellia's Rules):
 * Transmits scores and nicknames only. Routes and precise coordinates are never included.
 * A score goes under this install's own reference (`X-User-Ref`, see [InstallRef]), so each phone has its own line
 * on a board. Reading a board sends no reference: it's the same board for everyone.
 *
 * Both calls throw when the server can't be reached (no network) or doesn't accept the
 * request, as the Leaderboard interface allows: ScoreSender drops a failed send, and the leaderboard screen shows
 * that the board couldn't load.
 */
class HttpLeaderboard(
    private val userRef: () -> String,
    private val baseUrl: String = ServerConfig.BASE_URL,
    private val access: ServerAccess = ServerConfig.access,
) : Leaderboard {

    /**
     * Post a runner's score to the public leaderboard.
     */
    override suspend fun submit(displayName: String, score: Long, mode: GameMode): Unit = withContext(Dispatchers.IO) {
        val conn = open("$baseUrl/leaderboard", "POST")
        try {
            conn.setRequestProperty(ServerConfig.HEADER_USER_REF, userRef())
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            val payload = """{"displayName":${Json.string(displayName)},"score":$score,"gameMode":${Json.string(mode.id)}}"""
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val status = conn.responseCode
            if (status !in 200..299) throw IOException("Score not accepted (HTTP $status)")
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Retrieve the top [limit] scores on [mode]'s board from Divs's server, in the server's order.
     */
    override suspend fun top(mode: GameMode, limit: Int): List<LeaderboardEntry> = withContext(Dispatchers.IO) {
        val conn = open("$baseUrl/leaderboard?mode=${URLEncoder.encode(mode.id, "UTF-8")}&limit=$limit", "GET")
        try {
            val status = conn.responseCode
            if (status != 200) {
                throw IOException("Leaderboard unavailable (HTTP $status)")
            }
            parseBoard(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            setRequestProperty("Accept", "application/json")
            access.applyTo(this)
            connectTimeout = ServerConfig.TIMEOUT_CONNECT_MS
            readTimeout = ServerConfig.TIMEOUT_READ_MS
        }

    internal companion object {
        /** The entries in the server's answer to `GET /leaderboard`, in the server's order. */
        fun parseBoard(body: String): List<LeaderboardEntry> {
            val root = Json.parse(body) as? Map<*, *> ?: throw IOException("The leaderboard answer isn't an object")
            val entries = root["entries"] as? List<*> ?: throw IOException("The leaderboard answer has no entries")
            return entries.map { item ->
                val entry = item as? Map<*, *> ?: throw IOException("A leaderboard entry isn't an object")
                LeaderboardEntry(
                    rank = (entry["rank"] as? Number)?.toInt() ?: throw IOException("An entry has no rank"),
                    displayName = entry["displayName"] as? String ?: throw IOException("An entry has no displayName"),
                    score = (entry["score"] as? Number)?.toLong() ?: throw IOException("An entry has no score"),
                )
            }
        }
    }
}

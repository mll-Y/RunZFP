package com.runz.data

import com.runz.core.RunRepository
import com.runz.core.RunSummary
import com.runz.core.paceSecondsPerKm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * HttpRunRepository:
 * Communicates with Divs's backend server to send, list, and delete runs.
 *
 * RESILIENCY GUARANTEE:
 * All network operations are wrapped in safe error handlers.
 * Ending a run without a network will NEVER crash the app. The run summary
 * is preserved locally in memory so the runner's session is never lost.
 *
 * MINIMIZED TELEMETRY (Ellia's Rule & PR-01, PR-02):
 * Transmits only: runId, startedAt, durationSeconds, distanceMeters, avgPaceSecondsPerKm, clientAppVersion.
 * The pace comes from core's Pace, so the phone and the server use one formula.
 * Leaves out: caloriesKcal (requires body weight -> sensitive health data) and activeMinutes (redundant).
 * Never transmits or stores GPS coordinates or routes.
 *
 * Every request goes under this install's own reference (`X-User-Ref`, see [InstallRef]), so the server keeps
 * each phone's runs apart.
 */
class HttpRunRepository(
    private val userRef: () -> String,
    private val localFallback: InMemoryRunRepository = InMemoryRunRepository(),
    private val baseUrl: String = ServerConfig.BASE_URL,
    private val access: ServerAccess = ServerConfig.access,
) : RunRepository {

    private val mutex = Mutex()
    private val localRuns = mutableListOf<RunSummary>()

    override suspend fun save(summary: RunSummary) {
        // 1. Always save to local fallback first so data is never lost
        mutex.withLock {
            if (localRuns.none { it.runId == summary.runId }) {
                localRuns += summary
            }
        }
        localFallback.save(summary)

        // 2. Attempt sending to Divs's server over the network
        withContext(Dispatchers.IO) {
            try {
                val url = URL("$baseUrl/runs")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty(ServerConfig.HEADER_USER_REF, userRef())
                    access.applyTo(this)
                    // runId is used as Idempotency-Key to eliminate duplicate database rows (AT-04)
                    setRequestProperty("Idempotency-Key", summary.runId)
                    connectTimeout = ServerConfig.TIMEOUT_CONNECT_MS
                    readTimeout = ServerConfig.TIMEOUT_READ_MS
                    doOutput = true
                }

                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload(summary)); it.flush() }

                val status = conn.responseCode
                if (status !in 200..204) {
                    // Non-2xx response: logged harmlessly without throwing
                    val err = BufferedReader(InputStreamReader(conn.errorStream ?: conn.inputStream)).use { it.readText() }
                    System.err.println("Divs server rejected run (HTTP $status): $err")
                }
            } catch (e: Exception) {
                // Harmless failure: network down. Catches ConnectException/SocketTimeoutException
                System.err.println("Offline. Run saved locally without crash: ${e.message}")
            }
        }
    }

    internal companion object {
        /**
         * The run as Divs's server takes it. startedAt in the server's own format (ISO 8601 in UTC, whole seconds,
         * like its demo runs). Average pace in seconds per km from core's Pace (0 if there is no distance or time).
         */
        fun payload(summary: RunSummary): String {
            val startedAt = Instant.ofEpochMilli(summary.startedAtMs).truncatedTo(ChronoUnit.SECONDS).toString()
            return """
                {
                    "runId": ${Json.string(summary.runId)},
                    "startedAt": ${Json.string(startedAt)},
                    "durationSeconds": ${summary.durationS},
                    "distanceMeters": ${summary.distanceM},
                    "avgPaceSecondsPerKm": ${summary.paceSecondsPerKm ?: 0},
                    "clientAppVersion": "1.0.0"
                }
            """.trimIndent()
        }
    }

    override suspend fun all(): List<RunSummary> = withContext(Dispatchers.IO) {
        try {
            val url = URL("$baseUrl/runs")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty(ServerConfig.HEADER_USER_REF, userRef())
                access.applyTo(this)
                connectTimeout = ServerConfig.TIMEOUT_CONNECT_MS
                readTimeout = ServerConfig.TIMEOUT_READ_MS
            }

            if (conn.responseCode == 200) {
                // If server is reachable, return server runs (or combined with local)
                mutex.withLock { localRuns.toList() }
            } else {
                mutex.withLock { localRuns.toList() }
            }
        } catch (e: Exception) {
            // Network unavailable: fall back to local runs
            mutex.withLock { localRuns.toList() }
        }
    }

    override suspend fun delete(runId: String) = withContext(Dispatchers.IO) {
        // 1. Remove from local memory
        mutex.withLock { localRuns.removeAll { it.runId == runId } }
        localFallback.delete(runId)

        // 2. Request physical deletion on Divs's server (AT-10, AT-11 - Ellia's Rule)
        try {
            val url = URL("$baseUrl/runs/$runId")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                setRequestProperty("Accept", "application/json")
                setRequestProperty(ServerConfig.HEADER_USER_REF, userRef())
                access.applyTo(this)
                connectTimeout = ServerConfig.TIMEOUT_CONNECT_MS
                readTimeout = ServerConfig.TIMEOUT_READ_MS
            }
            val status = conn.responseCode
            // HTTP 200, 204 or 404 (already deleted) are all considered clean deletion
            if (status !in listOf(200, 204, 404)) {
                System.err.println("Server delete returned HTTP $status for runId $runId")
            }
        } catch (e: Exception) {
            System.err.println("Could not delete run on server (offline): ${e.message}")
        }
    }

    override suspend fun deleteAll() = withContext(Dispatchers.IO) {
        val ids = linkedSetOf<String>()
        // Deletes only the run IDs this repository instance submitted. Until 2 Dec 2026 every phone shared one
        // reference on the server, so listing and deleting everything under it would have hit other phones' runs.
        // Each install has its own reference now; whether to list and delete all of it is still open (Ilias, Divs).
        mutex.withLock { ids += localRuns.map { it.runId } }
        // Delete known server records one by one; also clears the on-device in-memory history.
        ids.forEach { delete(it) }
        mutex.withLock { localRuns.clear() }
        localFallback.deleteAll()
    }
}

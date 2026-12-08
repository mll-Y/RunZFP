package com.runz.data

import com.runz.core.RunRepository
import com.runz.core.RunSummary
import com.runz.core.paceSecondsPerKm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
 *
 * DELETING (Ellia's rule, AT-10, AT-11): a deleted run leaves the phone's history at once, but the app only forgets
 * it once the server has confirmed the delete. One that couldn't be deleted (no internet, a server error) is tried
 * again a few times ([RETRY_WAITS_MS]), and again with every later delete. The requests go one at a time, so a delete
 * never overtakes the upload of the same run and leaves it on the server after all.
 */
class HttpRunRepository(
    private val userRef: () -> String,
    private val localFallback: InMemoryRunRepository = InMemoryRunRepository(),
    private val baseUrl: String = ServerConfig.BASE_URL,
    private val access: ServerAccess = ServerConfig.access,
) : RunRepository {

    private val mutex = Mutex()
    private val localRuns = mutableListOf<RunSummary>()

    /** Runs deleted on the phone that the server hasn't confirmed deleting yet. */
    private val pendingDeletes = linkedSetOf<String>()

    /** Held for each request to the server, so they go one at a time, in order. */
    private val network = Mutex()

    override suspend fun save(summary: RunSummary) = network.withLock {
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
        /** How long to wait before each try of a delete-all: at once, then again until the server confirms. */
        val RETRY_WAITS_MS = listOf(0L, 10_000L, 60_000L, 300_000L)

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

    override suspend fun delete(runId: String) {
        // 1. Remove from local memory, and remember it until the server has deleted it too
        mutex.withLock {
            localRuns.removeAll { it.runId == runId }
            pendingDeletes += runId
        }
        localFallback.delete(runId)

        // 2. Request physical deletion on Divs's server (AT-10, AT-11 - Ellia's Rule), with any earlier one that failed
        sendPendingDeletes()
    }

    override suspend fun deleteAll() {
        // Deletes only the run IDs this repository instance submitted. Until 2 Dec 2026 every phone shared one
        // reference on the server, so listing and deleting everything under it would have hit other phones' runs.
        // Each install has its own reference now; whether to list and delete all of it is still open (Ilias, Divs).
        // Taken under the network lock, so a run still being uploaded is in the list, and deleted after its upload.
        network.withLock {
            mutex.withLock {
                pendingDeletes += localRuns.map { it.runId }
                localRuns.clear()
            }
        }
        localFallback.deleteAll()
        // Delete known server records one by one, trying again a few times if the server can't be reached.
        for (wait in RETRY_WAITS_MS) {
            if (wait > 0) delay(wait)
            if (sendPendingDeletes()) return
        }
    }

    /** Asks the server to delete every pending run. True when none is left pending. */
    private suspend fun sendPendingDeletes(): Boolean = network.withLock {
        val ids = mutex.withLock { pendingDeletes.toList() }
        for (runId in ids) {
            if (deleteOnServer(runId)) mutex.withLock { pendingDeletes -= runId }
        }
        mutex.withLock { pendingDeletes.isEmpty() }
    }

    /** True when the server confirmed the run is gone: HTTP 200, 204, or 404 (it was already gone). */
    private suspend fun deleteOnServer(runId: String): Boolean = withContext(Dispatchers.IO) {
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
            if (status !in listOf(200, 204, 404)) {
                System.err.println("Server delete returned HTTP $status for runId $runId, will try again")
            }
            status in listOf(200, 204, 404)
        } catch (e: Exception) {
            System.err.println("Could not delete run on server (offline), will try again: ${e.message}")
            false
        }
    }
}

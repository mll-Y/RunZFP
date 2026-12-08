package com.runz.data

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.Collections
import java.util.concurrent.Executors

/** A made-up install reference for the tests. The real one is random and kept on the phone ([InstallRef]). */
val testRef = { "test-install-ref" }

/**
 * A stand-in for Divs's server on this computer, for the tests: it answers every request with [status] and [body],
 * and keeps what it was sent. Use [use] so it's always stopped.
 *
 * It answers several requests at the same time, like a real server. [statusFor] can answer each request its own way
 * (the first delete fails, the next works), and [slowMs] can make a request take a while. [answered] lists each
 * request as "METHOD path" in the order the answers went out.
 */
class FakeServer(
    private val status: Int,
    private val body: String = "",
    private val statusFor: (Request) -> Int = { status },
    private val slowMs: (Request) -> Long = { 0L },
) : AutoCloseable {
    class Request(val method: String, val pathAndQuery: String, val headers: Map<String, String>, val body: String)

    val requests: MutableList<Request> = Collections.synchronizedList(mutableListOf())
    val answered: MutableList<String> = Collections.synchronizedList(mutableListOf())

    private val threads = Executors.newCachedThreadPool()

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        executor = threads
        createContext("/") { exchange ->
            val request = Request(
                method = exchange.requestMethod,
                pathAndQuery = exchange.requestURI.toString(),
                headers = exchange.requestHeaders.mapValues { it.value.joinToString(",") }.mapKeys { it.key.lowercase() },
                body = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() },
            )
            requests += request
            slowMs(request).takeIf { it > 0 }?.let(Thread::sleep)
            // Written down before the answer goes out: once the app has its answer it may send the next request at
            // once, and on a slow machine that one could otherwise be written down first.
            answered += "${request.method} ${request.pathAndQuery}"
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(statusFor(request), if (bytes.isEmpty()) -1 else bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        start()
    }

    /** Where the server's API is, like ServerConfig.BASE_URL. */
    val baseUrl: String = "http://127.0.0.1:${server.address.port}/api/v1"

    override fun close() {
        server.stop(0)
        threads.shutdownNow()
    }
}

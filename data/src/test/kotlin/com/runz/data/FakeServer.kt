package com.runz.data

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.Collections

/** A made-up install reference for the tests. The real one is random and kept on the phone ([InstallRef]). */
val testRef = { "test-install-ref" }

/**
 * A stand-in for Divs's server on this computer, for the tests: it answers every request with [status] and [body],
 * and keeps what it was sent. Use [use] so it's always stopped.
 */
class FakeServer(private val status: Int, private val body: String = "") : AutoCloseable {
    class Request(val method: String, val pathAndQuery: String, val headers: Map<String, String>, val body: String)

    val requests: MutableList<Request> = Collections.synchronizedList(mutableListOf())

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            requests += Request(
                method = exchange.requestMethod,
                pathAndQuery = exchange.requestURI.toString(),
                headers = exchange.requestHeaders.mapValues { it.value.joinToString(",") }.mapKeys { it.key.lowercase() },
                body = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() },
            )
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        start()
    }

    /** Where the server's API is, like ServerConfig.BASE_URL. */
    val baseUrl: String = "http://127.0.0.1:${server.address.port}/api/v1"

    override fun close() = server.stop(0)
}

package com.runz.data

import java.net.HttpURLConnection

/**
 * Server configuration for communicating with Divs's backend server.
 * The address, the headers and the access token live here in one place.
 */
object ServerConfig {
    /**
     * Divs's backend server (Divs, 1 Dec 2026), with the API version in the path. Public https behind Cloudflare
     * Access, so no VPN is needed. It replaced the EduCloud address http://10.1.51.73:8000, which needed the
     * Fontys VPN and plain http.
     */
    const val BASE_URL = "https://runz-api.runz.site/api/v1"

    /**
     * The header Divs's server reads to know whose score or run summary it gets: a random ID per install instead
     * of an account ([InstallRef]). Reading a leaderboard doesn't carry it: a board is the same for everyone.
     */
    const val HEADER_USER_REF = "X-User-Ref"

    /** The two headers Cloudflare Access wants on every request, or it blocks it before the server (Divs). */
    const val HEADER_ACCESS_ID = "CF-Access-Client-Id"
    const val HEADER_ACCESS_SECRET = "CF-Access-Client-Secret"

    const val TIMEOUT_CONNECT_MS = 6_000
    const val TIMEOUT_READ_MS = 6_000

    /**
     * The app's Cloudflare Access token. It's never in the repo: the build reads it from local.properties,
     * ~/.gradle/gradle.properties or the environment (data/build.gradle.kts). Without it, the server says no
     * (403), which the app treats like no network.
     */
    val access = ServerAccess(BuildConfig.CF_ACCESS_CLIENT_ID, BuildConfig.CF_ACCESS_CLIENT_SECRET)
}

/** The Cloudflare Access token: a client ID and a secret. Never printed or logged. */
class ServerAccess(private val clientId: String, private val clientSecret: String) {
    /** Puts the two headers on [conn], if this build has a token. */
    fun applyTo(conn: HttpURLConnection) {
        if (clientId.isBlank() || clientSecret.isBlank()) return
        conn.setRequestProperty(ServerConfig.HEADER_ACCESS_ID, clientId)
        conn.setRequestProperty(ServerConfig.HEADER_ACCESS_SECRET, clientSecret)
    }

    override fun toString() = "ServerAccess(hidden)"
}

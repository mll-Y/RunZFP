package com.runz.data

/**
 * Server configuration for communicating with Divs's backend server.
 * The address and the demo-device-001 header live here in one place.
 */
object ServerConfig {
    /**
     * Divs's backend server on Fontys EduCloud (accessible via Fontys EduCloud VPN).
     */
    var baseUrl: String = "https://vpn.educloud.fontysict.nl/runz/api"

    /**
     * The device identification header expected by Divs's server.
     */
    const val HEADER_DEVICE_ID = "X-Device-Id"
    const val DEMO_DEVICE_ID = "demo-device-001"

    const val TIMEOUT_CONNECT_MS = 6_000
    const val TIMEOUT_READ_MS = 6_000
}

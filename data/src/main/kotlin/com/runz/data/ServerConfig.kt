package com.runz.data

/**
 * Server configuration for communicating with Divs's backend server.
 * The address and the demo-device-001 header live here in one place.
 */
object ServerConfig {
    /**
     * Divs's backend server (Divs, 17 Nov 2026), with the API version in the path. It's a private EduCloud
     * address, so it can only be reached inside the Fontys EduCloud VPN. Plain http is allowed to this address
     * only, in app/src/main/res/xml/network_security_config.xml.
     */
    const val BASE_URL = "http://10.1.51.73:8000/api/v1"

    /**
     * The header Divs's server reads on every request: a made-up ID per phone instead of an account.
     */
    const val HEADER_USER_REF = "X-User-Ref"
    const val DEMO_DEVICE_ID = "demo-device-001"

    const val TIMEOUT_CONNECT_MS = 6_000
    const val TIMEOUT_READ_MS = 6_000
}

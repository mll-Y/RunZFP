package com.runz.permission

/** What the runner allowed. FR-19: only precise location lets the chase work. */
enum class LocationAccess { Precise, ApproximateOnly, None }

/**
 * Reads Android's answer to the location request: fine location is precise, coarse location is approximate.
 * Plain Kotlin, so it can be tested on a laptop (LocationAccessTest).
 */
fun locationAccess(fine: Boolean, coarse: Boolean): LocationAccess = when {
    fine -> LocationAccess.Precise
    coarse -> LocationAccess.ApproximateOnly
    else -> LocationAccess.None
}

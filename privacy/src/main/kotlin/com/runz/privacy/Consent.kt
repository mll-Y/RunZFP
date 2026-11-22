package com.runz.privacy

import kotlinx.coroutines.flow.StateFlow

/**
 * Only choices are retained, never a birth date. All choices default to false.
 */
data class Consent(
    /** Runner confirmed they are at least 16 after entering a date of birth, which is immediately discarded. */
    val oldEnough: Boolean = false,
    /** Necessary location processing in memory while a run is active. */
    val agreed: Boolean = false,
    /** Optional run history: keep summaries locally and send them to the RunZ server. */
    val saveRunHistory: Boolean = false,
    /** Optional map tiles from OpenFreeMap, which receives the device IP and visible map area. */
    val useOpenFreeMap: Boolean = false,
    /** Set after the runner reviews the first-launch consent page and continues. */
    val onboardingComplete: Boolean = false,
)

val Consent.canStartRun: Boolean get() = oldEnough && agreed

/**
 * Keeps the runner's consent, for as long as the app is installed (Ilias, 17 Nov 2026).
 *
 * A draft. Agree it with Raf, because the app must stop tracking as soon as consent is withdrawn
 * (RunController and RunService in app/). Agree it with Divs too, because the real one keeps consent
 * on the phone (data/).
 */
interface ConsentStore {
    /** The current consent, and each change to it. The app watches it, so a run can stop at once. */
    val consent: StateFlow<Consent>

    /** Saves the runner's choice. Withdrawing is the same call with the flag set back to false. */
    suspend fun save(consent: Consent)
}

package com.runz.privacy

import kotlinx.coroutines.flow.Flow

/**
 * What the runner agreed to. Only yes/no flags are kept, never the birth date (Ilias, 17 Nov 2026).
 * Both start as false, because tick boxes start empty (Ilias's consent rules, 17 Nov 2026).
 *
 * A draft for Ilias to change.
 * TODO(Ilias): decide the flags. One consent for everything, or one for each purpose, for example location during
 *  a run, keeping run summaries, the map provider (it sees the phone's IP address and the area on screen) and the
 *  leaderboard.
 * TODO(Ilias): the age check. The birth date is checked on the phone and thrown away (Ilias, 17 Nov 2026).
 */
data class Consent(
    /** Old enough for the app. 16 or older in Ilias's rules. The age is still a group question (NFR-08). */
    val oldEnough: Boolean = false,
    /** Agreed to the consent text (docs/privacy/consent-text.md). */
    val agreed: Boolean = false,
)

/**
 * Keeps the runner's consent, for as long as the app is installed (Ilias, 17 Nov 2026).
 *
 * A draft. Agree it with Raf, because the app must stop tracking as soon as consent is withdrawn
 * (RunController and RunService in app/). Agree it with Divs too, because the real one keeps consent
 * on the phone (data/).
 */
interface ConsentStore {
    /** The current consent, and each change to it. The app watches it, so a run can stop at once. */
    val consent: Flow<Consent>

    /** Saves the runner's choice. Withdrawing is the same call with the flag set back to false. */
    suspend fun save(consent: Consent)
}

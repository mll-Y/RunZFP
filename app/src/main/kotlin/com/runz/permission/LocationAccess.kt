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

/** What tapping Start leads to (FR-19). */
enum class StartStep {
    /** Precise location is allowed and the phone's location is on: the run starts. */
    Start,

    /** Say why RunZ needs precise location, then ask Android. */
    ExplainAndAsk,

    /** Only approximate location is allowed: the chase can't work, so point to Settings. */
    PreciseInSettings,

    /** No location is allowed: a run can't start, so point to Settings. */
    AllowInSettings,

    /** The phone's own location switch is off: the GPS gives no position, so ask to turn it on. */
    TurnOnLocation,
}

/**
 * What tapping Start leads to, from what the runner has allowed and whether the phone's location is on.
 * Without precise location RunZ first explains and asks; with it, the phone's location must also be on,
 * or the run would only wait for a GPS signal that never comes.
 */
fun startStep(access: LocationAccess, locationOn: Boolean): StartStep = when {
    access != LocationAccess.Precise -> StartStep.ExplainAndAsk
    locationOn -> StartStep.Start
    else -> StartStep.TurnOnLocation
}

/** What follows Android's answer to the location request. */
fun stepAfterAnswer(access: LocationAccess, locationOn: Boolean): StartStep = when (access) {
    LocationAccess.Precise -> if (locationOn) StartStep.Start else StartStep.TurnOnLocation
    LocationAccess.ApproximateOnly -> StartStep.PreciseInSettings
    LocationAccess.None -> StartStep.AllowInSettings
}

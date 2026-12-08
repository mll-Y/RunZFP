package com.runz.run

import com.runz.core.ChaseOutcome
import com.runz.core.RunState

/** How close the nearest zombie is, for the beeps. Further than [Near] there are no beeps. */
enum class Closeness(
    /** The nearest zombie is closer than this, in metres (Near: 100 m or closer). */
    val withinM: Double,
    /** One beep this often, in milliseconds. */
    val everyMs: Long,
) {
    /** 100 to 60 m: coming. */
    Near(100.0, 8_000),

    /** 60 to 35 m: close. */
    Close(60.0, 4_000),

    /** Under 35 m: inside the largest catch zone (Denzel: 20 to 35 m, NFR-09). */
    Danger(35.0, 1_500),
}

/** One sound and vibration cue. CuePlayer (service/) plays it. */
sealed interface Cue {
    /** The nearest zombie is this close (FR-18). */
    data class Beep(val closeness: Closeness) : Cue

    /** A zombie caught the runner and the run goes on with [livesLeft] lives (FR-07). */
    data class Caught(val livesLeft: Int) : Cue

    /** Supply Run: a supply picked up. After the last one the warehouse appears. */
    data object SupplyTaken : Cue

    /** The runner reached the safehouse or the warehouse. */
    data object Escaped : Cue

    /** The last life is gone. */
    data object OutOfLives : Cue

    /** The GPS signal is lost, so the run pauses by itself. */
    data object SignalLost : Cue

    /** The chase froze because the runner is faster than running speed, for example on a bike (FR-21). */
    data object Frozen : Cue
}

/**
 * The run's sound and vibration cues (FR-18, FR-07), so the runner rarely has to look at the screen (NFR-07). Plain
 * Kotlin: it decides which cue a change in the run calls for, and CuePlayer plays it. RunService gives it every
 * snapshot of the run, and asks [heartbeat] a few times a second whether a closeness beep is due.
 *
 * The rules (Rafiq, 7 Dec 2026; docs/decisions.md, "Sound and vibration cues"):
 * - The nearest zombie 100 to 60 m away beeps every 8 s, 60 to 35 m every 4 s, under 35 m every 1.5 s ([Closeness]).
 *   Further away, no beeps.
 * - No beeps while the run is paused, without GPS, frozen at vehicle speed, or over, nor while the zombies back off
 *   after a catch ([graceMs] of running time, Denzel's grace period).
 * - One cue for each catch, each supply, the end of the chase, the GPS signal lost, and the chase freezing. The last
 *   catch gives only the lose cue. A run the runner stops gives no cue.
 * - The GPS signal lost cue comes once the signal has been gone for [SIGNAL_LOST_AFTER_MS]. When the GPS moves the
 *   runner to a new spot after a jump, it says lost and back at once, so the jump isn't counted as distance; that
 *   isn't a lost signal and gives no cue.
 *
 * @param graceMs how long the zombies back off after a catch, in milliseconds of running time.
 */
class RunCues(private val graceMs: Long) {
    private var last = RunSnapshot()

    /** When ([onSnapshot]'s clock) the GPS signal went while the run was going, until the cue for it is played. */
    private var signalLostAtMs: Long? = null
    private var lastBeepAtMs: Long? = null
    private var quietUntilActiveMs = 0L

    /** How close the nearest zombie is now, or null when there are no beeps. */
    var closeness: Closeness? = null
        private set

    /**
     * The cues for this change in the run, the most important first. The phone plays one sound and one vibration at a
     * time, so RunService plays only the first. [nowMs] is the phone's clock.
     */
    fun onSnapshot(now: RunSnapshot, nowMs: Long): List<Cue> {
        val before = last
        last = now
        val chase = now.chase
        val was = before.chase
        val cues = mutableListOf<Cue>()
        if (chase != null) {
            val outcome = chase.outcome
            if (outcome != null) {
                if (was?.outcome == null) cues += if (outcome == ChaseOutcome.Escaped) Cue.Escaped else Cue.OutOfLives
            } else {
                if (was != null && chase.livesLeft < was.livesLeft) {
                    cues += Cue.Caught(chase.livesLeft)
                    quietUntilActiveMs = now.activeMs + graceMs
                }
                if (chase.suppliesCollected > (was?.suppliesCollected ?: 0)) cues += Cue.SupplyTaken
                if (chase.frozen && was?.frozen != true) cues += Cue.Frozen
            }
        }
        if (now.gpsLost && !before.gpsLost && before.state == RunState.Running) signalLostAtMs = nowMs
        if (!now.gpsLost) signalLostAtMs = null
        closeness = closenessIn(now)
        // A beep right after another cue would step on it, so the next beep waits its usual time.
        if (cues.isNotEmpty()) lastBeepAtMs = nowMs
        return cues
    }

    /** The GPS signal lost cue once the signal has been gone long enough, or else a closeness beep when one is due. */
    fun heartbeat(nowMs: Long): Cue? {
        val lostAt = signalLostAtMs
        if (lostAt != null && nowMs - lostAt >= SIGNAL_LOST_AFTER_MS) {
            signalLostAtMs = null
            lastBeepAtMs = nowMs
            return Cue.SignalLost
        }
        val now = closeness ?: return null
        val beepedAt = lastBeepAtMs
        if (beepedAt != null && nowMs - beepedAt < now.everyMs) return null
        lastBeepAtMs = nowMs
        return Cue.Beep(now)
    }

    companion object {
        /** How long the GPS signal has to be gone before its cue plays. */
        const val SIGNAL_LOST_AFTER_MS = 2_000L
    }

    private fun closenessIn(s: RunSnapshot): Closeness? {
        val chase = s.chase ?: return null
        if (s.state != RunState.Running || s.gpsLost || chase.frozen || chase.outcome != null) return null
        if (s.activeMs < quietUntilActiveMs) return null
        val nearestM = chase.nearestM ?: return null
        return when {
            nearestM < Closeness.Danger.withinM -> Closeness.Danger
            nearestM < Closeness.Close.withinM -> Closeness.Close
            nearestM <= Closeness.Near.withinM -> Closeness.Near
            else -> null
        }
    }
}

/**
 * How the phone vibrates for [cue], as Android's on-off pattern in milliseconds (wait, buzz, wait, buzz…), or null
 * for no vibration. A catch is one long buzz, then one short one for each life left.
 */
fun vibrationFor(cue: Cue): LongArray? = when (cue) {
    is Cue.Beep -> longArrayOf(0, if (cue.closeness == Closeness.Danger) 90 else 60)
    is Cue.Caught -> longArrayOf(0, 600) + LongArray(cue.livesLeft * 2) { if (it % 2 == 0) 250 else 120 }
    Cue.SupplyTaken -> longArrayOf(0, 80, 120, 80)
    Cue.Escaped -> longArrayOf(0, 150, 100, 150, 100, 500)
    Cue.OutOfLives -> longArrayOf(0, 800, 200, 800)
    Cue.SignalLost, Cue.Frozen -> null
}

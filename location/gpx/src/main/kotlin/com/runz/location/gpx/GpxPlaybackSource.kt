package com.runz.location.gpx

import com.runz.core.Fix
import com.runz.core.LocationEvent
import com.runz.core.LocationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * A fake LocationSource: plays recorded fixes (for example from a GPX file) one after another,
 * with the same time gaps as in the recording.
 *
 * Use it in tests and demos until the real GPS source is ready. In tests with kotlinx-coroutines-test
 * (runTest), the waiting is skipped, so a 5-minute route plays in milliseconds.
 *
 * @param speedFactor 2.0 plays twice as fast.
 * @param scope where the playback runs. Stopping the scope stops the playback.
 */
class GpxPlaybackSource(
    private val fixes: List<Fix>,
    private val scope: CoroutineScope,
    private val speedFactor: Double = 1.0,
) : LocationSource {
    private val _events = MutableSharedFlow<LocationEvent>(extraBufferCapacity = 16)
    override val events: Flow<LocationEvent> = _events.asSharedFlow()

    private var job: Job? = null

    /** Plays the route from the first point. Does nothing if it is already playing. */
    override fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            // Wait until someone listens, so the first fix isn't lost.
            _events.subscriptionCount.first { it > 0 }
            fixes.forEachIndexed { i, fix ->
                if (i > 0) {
                    val gapMs = ((fix.timeMs - fixes[i - 1].timeMs) / speedFactor).toLong()
                    delay(gapMs.coerceAtLeast(0))
                }
                _events.emit(LocationEvent.Update(fix))
            }
        }
    }

    override fun stop() {
        job?.cancel()
        job = null
    }
}

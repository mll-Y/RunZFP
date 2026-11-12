package com.runz.run

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.runz.chase.SimpleChaseEngine
import com.runz.data.InMemoryRunRepository
import com.runz.location.gpx.GpxPlaybackSource
import com.runz.location.gpx.SampleRoutes
import kotlinx.coroutines.flow.StateFlow

/**
 * Wiring: picks which LocationSource, ChaseEngine and RunRepository the app uses.
 * For now these are all fakes, so the app runs without GPS, without a chase design and without a database.
 */
class RunViewModel : ViewModel() {
    private val controller = RunController(
        // TODO(Raf, Anatoli): switch to GpsLocationSource once it sends real fixes.
        source = GpxPlaybackSource(SampleRoutes.load(), viewModelScope),
        // TODO(Denzel): the real chase.
        chase = SimpleChaseEngine(),
        // TODO(Divs): the real storage.
        repository = InMemoryRunRepository(),
        scope = viewModelScope,
    )

    val snapshot: StateFlow<RunSnapshot> = controller.snapshot

    fun start() { controller.start() }
    fun pause() { controller.pause() }
    fun resume() { controller.resume() }
    fun stop() { controller.stop() }
    fun reset() { controller.reset() }
}

package com.runz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.runz.chase.SimpleChaseEngine
import com.runz.data.InMemoryRunRepository
import com.runz.location.gpx.GpxPlaybackSource
import com.runz.location.gpx.SampleRoutes
import com.runz.map.RunMap
import com.runz.run.RunController

/**
 * Debug builds only: the map with a fake run (the made-up sample route, four times as fast), so the map can be
 * checked on the emulator before Berk's screens have their map slot. No location permission is needed, because
 * the positions come from the sample route, not the GPS.
 *
 * Open it with: adb shell am start -n com.runz/.MapPreviewActivity
 */
class MapPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val run = RunController(
            source = GpxPlaybackSource(SampleRoutes.load(), lifecycleScope, speedFactor = 4.0),
            chase = SimpleChaseEngine(),
            repository = InMemoryRunRepository(),
            scope = lifecycleScope,
        )
        run.start()
        setContent {
            val snapshot by run.snapshot.collectAsStateWithLifecycle()
            RunMap(
                runner = snapshot.runner,
                zombies = snapshot.chase?.zombies.orEmpty(),
                route = snapshot.route,
                // Inside the safe area, so the map's credit button isn't hidden under the navigation bar.
                modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            )
        }
    }
}

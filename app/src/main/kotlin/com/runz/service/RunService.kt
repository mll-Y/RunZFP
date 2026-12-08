package com.runz.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.runz.RunZApplication
import com.runz.chase.graceSecondsFor
import com.runz.core.RunState
import com.runz.core.GameMode
import com.runz.core.Difficulty
import com.runz.run.RunController
import com.runz.run.RunCues
import com.runz.run.RunParts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The run in the background. It owns the run: it makes the location source and the RunController, keeps them
 * going with the screen off (NFR-04), and ends itself when the run ends, so nothing keeps tracking (NFR-05).
 * The screens show the run through the app's RunSession.
 *
 * It is a foreground service: a task with a permanent notification that Android keeps alive.
 * Rules from the Sprint 1 research (gps-language-skeleton.md, section 1):
 * - Its type is "location" (manifest), or startForeground() throws on Android 14 and newer.
 * - Location permission must be granted BEFORE it starts, or Android throws a SecurityException. [start] checks it.
 * - Started while the app is on screen (the runner taps Start), so no "all the time" location permission is needed.
 * - The notification permission isn't needed to start it. The app doesn't ask for it, so from Android 13 the
 *   notification doesn't show (docs/decisions.md, "Where a run lives"). Android shows its own location indicator.
 *
 * The run's sound and vibration cues (FR-18) play from here too, not from the run screen, because the screen's code
 * doesn't run while the phone is in a pocket with the screen off.
 */
class RunService : Service() {
    /** Ends with the service. The location source and the run work in it. */
    private var runScope: CoroutineScope? = null
    private var run: RunController? = null
    private var cuePlayer: CuePlayer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        showNotification()
        if (run == null) startRun(intent)
        return START_NOT_STICKY
    }

    private fun startRun(intent: Intent?) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val app = application as RunZApplication
        val gameMode = GameMode.entries.getOrNull(intent?.getIntExtra(EXTRA_GAME_MODE, GameMode.Endless.ordinal) ?: GameMode.Endless.ordinal)
            ?: GameMode.Endless
        val difficulty = Difficulty.entries.getOrNull(intent?.getIntExtra(EXTRA_DIFFICULTY, Difficulty.Normal.ordinal) ?: Difficulty.Normal.ordinal)
            ?: Difficulty.Normal
        val controller = app.session.startRun(
            source = RunParts.locationSource(this, scope),
            chase = RunParts.chaseEngine(this),
            runScope = scope,
            gameMode = gameMode,
            difficulty = difficulty,
        )
        if (controller == null) { // there is already a run: nothing for this service to do
            scope.cancel()
            stopSelf()
            return
        }
        runScope = scope
        run = controller
        playCues(scope, controller, RunCues(graceMs = (graceSecondsFor(gameMode, difficulty) * 1000).toLong()), app)
        // NFR-05: when the run ends (Stop), the service ends too.
        scope.launch {
            controller.snapshot.first { it.state == RunState.Finished }
            ServiceCompat.stopForeground(this@RunService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    /**
     * FR-18: the cues follow the run. Every change in the run can call for a cue (a catch, a supply, the end), and four
     * times a second the closeness beep is checked, so its rhythm doesn't depend on when positions come in.
     */
    private fun playCues(scope: CoroutineScope, controller: RunController, cues: RunCues, app: RunZApplication) {
        val player = CuePlayer(this, soundOn = { app.cueSettings.sound.value }, vibrationOn = { app.cueSettings.vibration.value })
        cuePlayer = player
        scope.launch {
            controller.snapshot.collect { snapshot ->
                // One at a time: a second tone or vibration would cut the first one off, so the most important plays.
                cues.onSnapshot(snapshot, SystemClock.elapsedRealtime()).firstOrNull()?.let(player::play)
            }
        }
        scope.launch {
            while (isActive) {
                cues.heartbeat(SystemClock.elapsedRealtime())?.let(player::play)
                delay(HEARTBEAT_CHECK_MS)
            }
        }
    }

    override fun onDestroy() {
        // If Android or anyone else ends the service during a run, end the run properly: tracking stops and the
        // summary is saved. After a normal Stop this does nothing.
        run?.stop()
        runScope?.cancel()
        run = null
        runScope = null
        cuePlayer?.release() // after the last cue has played
        cuePlayer = null
        super.onDestroy()
    }

    private fun showNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        // Notification channels exist from Android 8.0 (API 26), the app's minimum, so no version check is needed.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Run in progress", NotificationManager.IMPORTANCE_LOW),
        )
        // Tapping the notification brings the app back, showing the run (where it shows: Android 12 and older).
        val openApp = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RunZ")
            .setContentText("Run in progress")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
        // Service types exist from Android 10 (API 29). On Android 8 and 9 a foreground service has no type.
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    companion object {
        private const val CHANNEL_ID = "run"
        private const val NOTIFICATION_ID = 1
        private const val EXTRA_GAME_MODE = "game_mode"
        private const val EXTRA_DIFFICULTY = "difficulty"
        private const val HEARTBEAT_CHECK_MS = 250L

        /**
         * Starts a run in the background. Without precise location (FR-19) it does nothing and returns false,
         * because the service can't start without it.
         */
        fun start(context: Context, gameMode: GameMode = GameMode.Endless, difficulty: Difficulty = Difficulty.Normal): Boolean {
            val consentAllowsRun = (context.applicationContext as? RunZApplication)
                ?.consentStore?.consent?.value?.let { it.onboardingComplete && it.oldEnough && it.agreed } == true
            if (!consentAllowsRun) return false
            val precise = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (!precise) return false
            ContextCompat.startForegroundService(
                context,
                Intent(context, RunService::class.java)
                    .putExtra(EXTRA_GAME_MODE, gameMode.ordinal)
                    .putExtra(EXTRA_DIFFICULTY, difficulty.ordinal),
            )
            return true
        }
    }
}

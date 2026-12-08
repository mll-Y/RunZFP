package com.runz

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.runz.core.RunState
import com.runz.chase.supplyCountFor
import com.runz.core.GameMode
import com.runz.leaderboard.LeaderboardState
import com.runz.leaderboard.LeaderboardViewModel
import com.runz.leaderboard.shareStatus
import com.runz.leaderboard.toScoreboard
import com.runz.map.RunMap
import com.runz.privacy.canStartRun
import com.runz.permission.rememberStartWithLocation
import com.runz.run.RunViewModel
import com.runz.run.caughtRecently
import com.runz.run.lastKnownSpot
import com.runz.run.safehouseLeftM
import com.runz.run.startSpotIfMapAllowed
import com.runz.ui.HomeScreen
import com.runz.ui.RunScreen
import com.runz.ui.Scoreboard
import com.runz.ui.ShareStatus
import com.runz.ui.SettingsScreen
import com.runz.ui.SummaryScreen
import com.runz.ui.SupplyArrow
import com.runz.ui.rememberSupplyMarker
import com.runz.ui.gamemodeName

/**
 * The screens of the app. The leaderboard (FR-15) shows in Home's Scoreboard box.
 */
enum class Screen { Home, Settings, Run, Summary }

/**
 * Navigation: the screen follows the run state. Idle shows Home, Running and Paused show Run, Finished shows
 * Summary. So Start, Pause, Resume and Stop move between screens by changing the run state. Settings opens over
 * Home, and over the Summary (to set a display name before sharing the run), never during a run.
 */
fun screenFor(state: RunState, settingsOpen: Boolean): Screen = when (state) {
    RunState.Idle -> if (settingsOpen) Screen.Settings else Screen.Home
    RunState.Running, RunState.Paused -> Screen.Run
    RunState.Finished -> if (settingsOpen) Screen.Settings else Screen.Summary
}

@Composable
fun RunZApp(
    viewModel: RunViewModel = viewModel(),
    board: LeaderboardViewModel = viewModel {
        LeaderboardViewModel((this[APPLICATION_KEY] as RunZApplication).leaderboard)
    },
) {
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val consent by viewModel.consent.collectAsStateWithLifecycle()
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val screen = if (!consent.onboardingComplete) Screen.Settings else screenFor(snapshot.state, settingsOpen)
    // The leaderboard name (FR-15), kept on the phone. ScoreSender sends a score only when there is one.
    val app = LocalContext.current.applicationContext as RunZApplication
    val displayNames = app.displayNames
    val displayName by displayNames.name.collectAsStateWithLifecycle()
    // FR-18: sound cues and vibration during a run, on until the runner turns them off.
    val cueSettings = app.cueSettings
    val soundCues by cueSettings.sound.collectAsStateWithLifecycle()
    val vibrationCues by cueSettings.vibration.collectAsStateWithLifecycle()
    // The summary's "share run data": the run's score goes to the leaderboard when the runner taps it.
    val scores = app.scores
    val shared by scores.latest.collectAsStateWithLifecycle()
    // FR-15: the board from Divs's server. It loads when the app opens, and again each time Home comes back
    // (after a run, the runner's new score is on it).
    val boardState by board.state.collectAsStateWithLifecycle()
    // FR-19: Start first checks for precise location, and asks for it if needed.
    var selectedMode by rememberSaveable { mutableStateOf(GameMode.Endless) }
    var selectedDifficulty by rememberSaveable { mutableStateOf(com.runz.core.Difficulty.Normal) }
    // The summary shows the board of the run's game mode, and loads it again once the run is shared, so the
    // runner sees their score on it.
    val summaryMode = snapshot.summary?.gameMode
    val runIsShared = snapshot.summary?.let { shareStatus(it, displayName, shared) } == ShareStatus.Shared
    LaunchedEffect(screen, selectedMode, summaryMode, runIsShared) {
        when (screen) {
            Screen.Home -> board.show(selectedMode)
            Screen.Summary -> summaryMode?.let { board.show(it) }
            else -> Unit
        }
    }
    val startRun = rememberStartWithLocation(onStart = { viewModel.start(selectedMode, selectedDifficulty) })
    // The run's own game mode and difficulty. The ones chosen on Home are gone when the app is opened again during
    // a run (the run goes on in RunService), so the run screen and "play again" go by the run's.
    val runMode = snapshot.gameMode ?: selectedMode
    val runDifficulty = snapshot.difficulty ?: selectedDifficulty
    // The summary's "play again": the same game mode and difficulty, after the same location check as Start.
    val playAgain = rememberStartWithLocation(
        onStart = { viewModel.playAgain(snapshot.summary?.gameMode ?: runMode, runDifficulty) },
    )

    BackHandler(enabled = screen == Screen.Settings && consent.onboardingComplete) { settingsOpen = false }

    Surface(Modifier.fillMaxSize()) {
        val modifier = Modifier.safeDrawingPadding()
        when (screen) {
            // FR-01: the map in Berk's screens. ui/ only has the slots, so it doesn't need the map library.
            // Before a run there is no position yet, so the Create Game box shows the whole country.
            Screen.Home -> HomeScreen(
                onStart = { mode, difficulty ->
                    selectedMode = mode
                    selectedDifficulty = difficulty
                    if (consent.canStartRun) startRun() else settingsOpen = true
                },
                onGameModeSelected = { selectedMode = it },
                onOpenSettings = { settingsOpen = true },
                modifier = modifier,
                createMap = if (consent.useOpenFreeMap) {
                    { area ->
                        // No runner yet, so nothing to follow: the map can be moved freely, with no button to go back.
                        RunMap(runner = null, zombies = emptyList(), route = emptyList(), modifier = area, followRunner = false)
                    }
                } else null,
                scoreboard = boardState.toScoreboard(displayName),
                onRetryScoreboard = { board.show(boardState.mode) },
                scoreboardMode = boardState.mode,
                gameMode = selectedMode,
            )
            Screen.Settings -> SettingsScreen(
                consent = consent,
                onConsentChange = viewModel::updateConsent,
                onboarding = !consent.onboardingComplete,
                onContinue = {
                    if (consent.canStartRun) {
                        viewModel.updateConsent(consent.copy(onboardingComplete = true))
                        settingsOpen = false
                    }
                },
                onBack = { settingsOpen = false },
                modifier = modifier,
                displayName = displayName,
                onSaveDisplayName = { displayNames.set(it) },
                soundCues = soundCues,
                onSoundCuesChange = cueSettings::setSound,
                vibrationCues = vibrationCues,
                onVibrationCuesChange = cueSettings::setVibration,
            )
            // The zombies as red dots around the runner, with the route so far. Before the first GPS position the map
            // starts where the phone last knew it was, not on the whole country.
            Screen.Run -> {
                val context = LocalContext.current
                // Only when the runner allowed the map: without it there's nothing to start on (Ilias, #35).
                val startAt = remember(consent.useOpenFreeMap) {
                    startSpotIfMapAllowed(consent.useOpenFreeMap) { lastKnownSpot(context) }
                }
                RunScreen(
                    state = snapshot.state,
                    runner = snapshot.runner,
                    chase = snapshot.chase,
                    distanceM = snapshot.distanceM,
                    elapsedS = snapshot.activeMs / 1000,
                    gpsLost = snapshot.gpsLost,
                    onPause = viewModel::pause,
                    onResume = viewModel::resume,
                    onStop = viewModel::stop,
                    modifier = modifier,
                    // Berk's HUD shows each game mode's own progress: supplies collected, or the distance left.
                    gamemode = gamemodeName(runMode),
                    suppliesCollected = snapshot.chase?.suppliesCollected ?: 0,
                    // Before the first position the chase has no state yet: then the number this difficulty has.
                    suppliesTotal = snapshot.chase?.suppliesTotal?.takeIf { it > 0 }
                        ?: supplyCountFor(runDifficulty),
                    // The safehouse is a place (Denzel, 7 Dec 2026): the straight line to it, not the distance run.
                    safehouseRemainingM = safehouseLeftM(
                        target = snapshot.chase?.target?.takeIf { runMode == GameMode.Distance },
                        runner = snapshot.runner,
                        difficulty = runDifficulty,
                    ),
                    caughtRecently = snapshot.caughtRecently(),
                    map = if (consent.useOpenFreeMap) { area, covered ->
                        val supplyMarker = rememberSupplyMarker()
                        RunMap(
                            runner = snapshot.runner,
                            zombies = snapshot.chase?.zombies.orEmpty(),
                            route = snapshot.route,
                            modifier = area,
                            startAt = startAt,
                            target = snapshot.chase?.target,
                            catchZoneM = snapshot.chase?.catchZoneM,
                            // Berk's arrow, placed by the map on its edge, pointing the way to the goal.
                            goalArrow = { at, angleDeg -> SupplyArrow(modifier = at, angleDeg = angleDeg) },
                            // The map fills the screen; the run's text and buttons cover this much of it.
                            contentPadding = covered,
                            // A supply shows as Berk's supply icon. The chase calls them "Supply 1" to "Supply 5"; the
                            // warehouse and the safehouse keep the blue ring.
                            goalIcon = if (snapshot.chase?.target?.name?.startsWith("Supply") == true) supplyMarker else null,
                        )
                    } else null,
                )
            }
            // The whole route, with the runner's end point. The route is in memory only and gone at Reset.
            Screen.Summary -> snapshot.summary?.let {
                SummaryScreen(
                    summary = it,
                    mode = it.gameMode,
                    stopped = snapshot.stoppedByRunner,
                    onDone = viewModel::reset,
                    modifier = modifier,
                    onPlayAgain = {
                        if (consent.canStartRun) {
                            playAgain()
                        } else { // as on Home: the choices in Settings come first
                            viewModel.reset()
                            settingsOpen = true
                        }
                    },
                    share = shareStatus(it, displayName, shared),
                    // Without a display name there's nothing to share under, so Settings opens to set one.
                    // Back from Settings the summary is still there.
                    onShareRunData = { if (displayName.isNullOrBlank()) settingsOpen = true else scores.share(it) },
                    // The board of this run's game mode. Until it's the one loaded, the box says it's loading.
                    scoreboard = if (boardState.mode == it.gameMode) {
                        boardState.toScoreboard(displayName)
                    } else Scoreboard.Loading,
                    onRetryScoreboard = { board.show(it.gameMode) },
                    map = if (consent.useOpenFreeMap) { area ->
                        RunMap(
                            runner = snapshot.route.lastOrNull(),
                            zombies = emptyList(),
                            route = snapshot.route,
                            modifier = area,
                            followRunner = false,
                            fitRoute = true,
                        )
                    } else null,
                )
            }
        }
    }
}

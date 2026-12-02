# app

The app itself: which screen shows when, which parts are plugged in, and one run from Start to Summary. Owner: Raf.

| File | What it does |
|---|---|
| [`MainActivity.kt`](src/main/kotlin/com/runz/MainActivity.kt) | Opens the app and shows `RunZApp` inside the theme |
| [`RunZApplication.kt`](src/main/kotlin/com/runz/RunZApplication.kt) | The app process. Holds the one `RunSession` that `RunService` and the screens share, the runner's display name (`DisplayNameStore`), the `ScoreSender`, the app's one `Leaderboard`, and this install's reference on the server (`InstallRef` in `data/`) |
| [`RunZApp.kt`](src/main/kotlin/com/runz/RunZApp.kt) | Navigation: the screen follows the run state (Idle shows Home, Running and Paused show Run, Finished shows Summary). Settings opens over Home and over the Summary, never during a run. It also fills in the Summary's two buttons: "play again" and "share run data" |
| [`permission/LocationPermission.kt`](src/main/kotlin/com/runz/permission/LocationPermission.kt) | The location check before a run (FR-19): says why, asks Android for precise location, and says what to do if the runner allows only approximate location or none, and asks to turn on the phone's location if it's switched off. Placeholder dialogs until Berk's design |
| [`permission/LocationAccess.kt`](src/main/kotlin/com/runz/permission/LocationAccess.kt) | Reads Android's answer (precise, approximate only, or none), and decides what tapping Start leads to: the run, the explanation and Android's question, Settings, or turning on the phone's location (`startStep`, `stepAfterAnswer`) |
| [`run/RunStateMachine.kt`](src/main/kotlin/com/runz/run/RunStateMachine.kt) | Which command (Start, Pause, Resume, Stop, Reset) moves a run to which state |
| [`run/RunController.kt`](src/main/kotlin/com/runz/run/RunController.kt) | One run: positions come in from the `LocationSource`, go through the `ChaseEngine`, and at the end a `RunSummary` is saved in the `RunRepository`. Also the run's own rules: it ends by itself when the chase is over, pauses by itself when the GPS signal is lost and resumes when it's back, and doesn't count time or distance while the chase is frozen. The run clock ticks every second between positions (`RunClockTest`) |
| [`run/RunSession.kt`](src/main/kotlin/com/runz/run/RunSession.kt) | The current run for the whole app. The screens show its snapshot and send the runner's taps through it. A new run takes the place of a finished one that still shows its summary: that's "play again" |
| [`run/RunParts.kt`](src/main/kotlin/com/runz/run/RunParts.kt) | The wiring: picks which `LocationSource`, `ChaseEngine`, `RunRepository` and `Leaderboard` the app uses. All four are the real ones: the GPS, Denzel's chase, and storage and the leaderboard on Divs's server |
| [`run/ChaseModelFile.kt`](src/main/kotlin/com/runz/run/ChaseModelFile.kt) | The routes learning file: what the zombies learned between runs, in the app's private storage. Never sent, no backups |
| [`run/RunViewModel.kt`](src/main/kotlin/com/runz/run/RunViewModel.kt) | What the screens talk to: Start, Pause, Resume, Stop, back to Home, and play again. It holds no run itself |
| [`run/StartSpot.kt`](src/main/kotlin/com/runz/run/StartSpot.kt) | Where the phone last knew it was, for the Run screen's map to start on before the first GPS position. Read only once a run has started and only when the map is allowed; never counted or kept. The map asks OpenFreeMap for the tiles around it |
| [`leaderboard/LeaderboardViewModel.kt`](src/main/kotlin/com/runz/leaderboard/LeaderboardViewModel.kt) | What Home's Scoreboard talks to (FR-15): loading, the board, or couldn't load, from Divs's server. One board per game mode; opens on endless. `toScoreboard` turns it into what Home shows. It loads when the app opens and again each time Home comes back, so a new score shows after a run |
| [`leaderboard/ScoreSender.kt`](src/main/kotlin/com/runz/leaderboard/ScoreSender.kt) | Sends a finished run's score to the leaderboard when the runner taps "share run data" on the summary, only with a display name set, and each run once. A failed send never crashes the app, and the runner can tap again. `shareStatus` says what the button shows |
| [`leaderboard/FakeLeaderboard.kt`](src/main/kotlin/com/runz/leaderboard/FakeLeaderboard.kt) | A fake leaderboard with made-up runners, for tests. Like the server, it keeps each player's best score |
| [`leaderboard/DisplayNameStore.kt`](src/main/kotlin/com/runz/leaderboard/DisplayNameStore.kt) | Keeps the display name the runner sets in Settings, on the phone (the app's private settings file, no backups). `ScoreSender` reads it when the runner shares a run; with no name, no score is sent |
| [`service/RunService.kt`](src/main/kotlin/com/runz/service/RunService.kt) | The location foreground service (a task with a permanent notification that Android keeps alive). It owns each run: it starts it, keeps it going with the screen off (NFR-04), and ends itself at Stop, so nothing keeps tracking (NFR-05) |
| [`AndroidManifest.xml`](src/main/AndroidManifest.xml) | The app's permissions (location, foreground service, internet), the application class, its activity and service, and no backups |
| [`res/xml/network_security_config.xml`](src/main/res/xml/network_security_config.xml) | Plain `http://` is blocked everywhere: the app only talks `https://`. Why: [`docs/decisions.md`](../docs/decisions.md), "The server" |
| [`res/xml/data_extraction_rules.xml`](src/main/res/xml/data_extraction_rules.xml), [`res/xml/backup_rules.xml`](src/main/res/xml/backup_rules.xml) | No backups: nothing goes to a cloud backup or to a new phone (Android 12 and newer, and Android 11 and older). Why: [`docs/decisions.md`](../docs/decisions.md), "No backups" |

The screens themselves are in [`ui/`](../ui/). This module only decides which one shows.

How a run goes: the runner taps Start, `LocationPermission` checks for precise location, and `RunService` starts. The service makes the location source and the `RunController`, and hands the run to `RunSession`. The screens show `RunSession`'s snapshot, so closing the screen doesn't stop the run. At Stop the summary is saved and the service ends. Why it's built this way: [`docs/decisions.md`](../docs/decisions.md), "Where a run lives".

When someone's real part is ready, it gets plugged in here, in `run/RunParts.kt`. The `TODO(` lines there say whose part goes where.

Run only these tests:

```
./gradlew :app:test
```

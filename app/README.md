# app

The app itself: which screen shows when, which parts are plugged in, and one run from Start to Summary. Owner: Raf.

| File | What it does |
|---|---|
| [`MainActivity.kt`](src/main/kotlin/com/runz/MainActivity.kt) | Opens the app and shows `RunZApp` inside the theme |
| [`RunZApp.kt`](src/main/kotlin/com/runz/RunZApp.kt) | Navigation: the screen follows the run state (Idle shows Home, Running and Paused show Run, Finished shows Summary) |
| [`run/RunStateMachine.kt`](src/main/kotlin/com/runz/run/RunStateMachine.kt) | Which command (Start, Pause, Resume, Stop, Reset) moves a run to which state |
| [`run/RunController.kt`](src/main/kotlin/com/runz/run/RunController.kt) | One run: positions come in from the `LocationSource`, go through the `ChaseEngine`, and at Stop a `RunSummary` is saved in the `RunRepository` |
| [`run/RunViewModel.kt`](src/main/kotlin/com/runz/run/RunViewModel.kt) | The wiring: picks which `LocationSource`, `ChaseEngine` and `RunRepository` the app uses. All fakes for now |
| [`service/RunService.kt`](src/main/kotlin/com/runz/service/RunService.kt) | The location foreground service (a task with a permanent notification that Android keeps alive), so a run goes on with the screen off. A stub for now |
| [`AndroidManifest.xml`](src/main/AndroidManifest.xml) | The app's permissions (location, foreground service) and its activity and service |

The screens themselves are in [`ui/`](../ui/). This module only decides which one shows.

When someone's real part is ready, it gets plugged in here, in `RunViewModel.kt`. The `TODO(` lines there say whose part goes where.

Run only these tests:

```
./gradlew :app:test
```

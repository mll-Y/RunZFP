# RunZ app (Android)

RunZ is an Android running game: imaginary zombies, shown as red dots, close in on the runner's real GPS position. This folder is the app's code, written in Kotlin.

This is the **skeleton** from the Sprint 1 card "Make the app skeleton" (9 to 15 Nov 2026). It has the modules, the shared interfaces, and a fake for each one, so one run already works from Start to Summary on fake data. Each owner can now replace their fake with the real thing in their own folder. Nobody has to wait for anyone else.

## Build

You need Java 17 or newer and the Android SDK with Android 36 (`platforms;android-36`). Gradle, the build tool, comes with the project: the `gradlew` script downloads the right version the first time.

Run these from the top folder of the repository, where `gradlew` is (on Windows, use `gradlew.bat`):

| What | Command | Result |
|---|---|---|
| Build the app | `./gradlew assembleDebug` | `app/build/outputs/apk/debug/app-debug.apk` |
| Run all tests on your laptop | `./gradlew test` | Reports in each module's `build/reports/tests/` |
| Install on a phone | `./gradlew installDebug` | The app "RunZ" on the phone |

To install on a phone: turn on USB debugging on the phone, connect it by USB, and check that `adb devices` lists it.

Gradle finds the Android SDK through the `ANDROID_HOME` setting, or through a `local.properties` file with the line `sdk.dir=/path/to/sdk`. IntelliJ IDEA writes that file itself. It is different on every computer, so it stays out of git.

## Open it in IntelliJ IDEA

1. Use IntelliJ IDEA 2026.3 with the plugins **Android** and **Android Design Tools** (Settings, Plugins).
2. File, Open, and pick the top folder of the repository (where `gradlew` is).
3. Set the Gradle JVM to Java 17 or newer (Settings, Build, Execution, Deployment, Build Tools, Gradle).
4. If IntelliJ asks where the Android SDK is, point it to the SDK folder (on a Mac usually `~/Library/Android/sdk`).
5. To see a screen without a phone, open a file in `ui/` (for example `HomeScreen.kt`) and switch to the split or design view. Each screen has a `@Preview`.

To find your way around in IntelliJ:

- Navigate, Class (Cmd+O on a Mac, Ctrl+N on Windows) finds any class by name, for example `ChaseEngine`.
- Press Shift twice to search everything: classes, files and settings.
- In the Project panel, pick the Android view from the drop-down at the top. It lists each module's code by package, so you skip the `src/main/kotlin/` folders.

If IntelliJ offers to upgrade the Android Gradle plugin, say no. IntelliJ IDEA 2026.3 supports it only up to version 9.3 (see `docs/decisions.md`).

## Who owns which folder

Each folder is a Gradle module (a part of the project that builds on its own). The owners and their tasks come from the project plan, "Team ownership and review". The plan also says Raf coordinates the builds, "but each owner fixes their own module".

| Folder | Owner | What's in it now | Android code? |
|---|---|---|---|
| [`app/`](app/) | Raf | Navigation, the wiring (`RunParts`), the run state machine (`RunStateMachine`), the run itself (`RunController`), the location check before a run, `RunService` (the location foreground service), which keeps each run going with the screen off, the leaderboard screen's data, and sending a run's score to the leaderboard (a fake leaderboard for now) | Yes |
| [`core/`](core/) | Raf, with each interface agreed with the owner who implements it (plan: "Define module boundaries and interfaces") | The shared data types and interfaces: `Fix`, `LocationSource`, `ChaseEngine`, `RunSummary`, `RunRepository`, `Leaderboard`, `GameMode` | No |
| [`location/gpx/`](location/) | Anatoli | `GpxReader`, `GpxPlaybackSource` (the fake GPS that plays a recorded route), and the sample route | No |
| [`map/`](map/) | Raf | `RunMap`: the map during and after a run (MapLibre with OpenStreetMap data), with the runner, the zombies and the route | Yes |
| [`location/gps/`](location/) | Anatoli | `GpsLocationSource`, the real GPS, with `LocationFilter` for bad fixes and a lost signal. Done, not switched on in `RunParts` yet | Yes |
| [`chase/`](chase/) | Denzel | `SimpleChaseEngine`, a fake chase, and example trace tests | No |
| [`ui/`](ui/) | Berk | Placeholder screens: Home, Run, Summary, Settings and privacy. Also the theme | Yes |
| [`data/`](data/) | Divs | `HttpRunRepository` and `HttpLeaderboard`, Ilias's code that talks to Divs's server (`ServerConfig` has the address). `InMemoryRunRepository` keeps summaries in memory only, for tests and the map preview | Yes |
| [`data/src/test/.../privacy/`](data/src/test/kotlin/com/runz/data/privacy/) | Ilias | One example privacy test (a run summary has no field for positions) | No |
| [`privacy/`](privacy/) | Ilias | Consent: what the runner agreed to, as a draft with a fake. Not used by the app yet. The DPIA and the consent text are in [`docs/privacy/`](docs/privacy/) | No |

Each folder has its own `README.md` with its files, what they do, and how to run only its tests. GitHub shows it when you open the folder.

Modules without Android code are plain Kotlin. Their tests run on any laptop in seconds, with no phone.

To find the places where someone's real work goes, search for `TODO(` with the owner's name, for example `grep -rn "TODO(Denzel" --include=*.kt .`.

## How the parts connect

```
LocationSource ──fixes──▶ RunController ──each fix──▶ ChaseEngine
 (location)                 (app)        ◀─ChaseState─   (chase)
                              │
                              ├──RunSnapshot──▶ screens (ui)
                              │
                              └──at Stop: RunSummary──▶ RunRepository (data)
```

| Interface (in `core/`) | Real one (owner) | Fake in the skeleton |
|---|---|---|
| `LocationSource` | `GpsLocationSource` (Anatoli). In the app since 19 Nov 2026 | `GpxPlaybackSource`, for tests and the map preview |
| `ChaseEngine` | `ZombieChaseEngine`: Denzel's endless mode, ported from his prototype. In the app since 19 Nov 2026 | `SimpleChaseEngine`, for tests: three zombies walk straight at the runner at 2 m/s |
| `RunRepository` | `HttpRunRepository` (Ilias): sends each run to Divs's server and keeps a copy in memory. In the app since 19 Nov 2026 | `InMemoryRunRepository` |
| `Leaderboard` | `HttpLeaderboard` (Ilias): Divs's server's boards. In the app since 19 Nov 2026 | `FakeLeaderboard` (in `app/`): made-up runners |

`RunSummary` has no route in it, on purpose: the plan says GPS routes are never uploaded or stored.

The run state machine (`app/.../run/RunStateMachine.kt`):

```
Idle ──Start──▶ Running ──Pause──▶ Paused ──Resume──▶ Running
Running or Paused ──Stop──▶ Finished ──Reset──▶ Idle
```

The run also moves by itself (`RunController`): it pauses when the GPS signal is lost and resumes when it's back, and it finishes when the chase is over (the timer ran out, or the last life is gone).

The screen follows the state. Idle shows Home (or Settings), Running and Paused show Run, and Finished shows Summary.

## Play a GPX route

A GPX file is the common file format for a recorded route: a list of points with latitude, longitude and time. The sample route is `location/gpx/src/main/resources/routes/sample-run.gpx`. It is made up (generated by a script, not a real run): 300 points one second apart, 180 seconds north and then 120 seconds east at 3 m/s (about 10.8 km/h), starting at 52.0 N, 5.0 E. That is about 897 metres.

**In the app.** The app uses the phone's GPS. On the emulator, play a route through the emulator's own GPS: in the emulator's extended controls (the `⋯` button), Location, Routes, load the GPX file and play it. Or send one point at a time with `adb emu geo fix <longitude> <latitude>` (longitude first).

**In a laptop test.** The tests wait in fake time, so a 5-minute route plays in milliseconds:

```kotlin
val fixes = SampleRoutes.load()                    // or SampleRoutes.load("my-route.gpx")
// Straight into the chase, fix by fix (see chase/src/test/.../TracePlaybackExampleTest.kt):
engine.start(fixes.first(), Difficulty.Normal)
fixes.forEach { engine.onFix(it) }
// Or as a LocationSource inside runTest (see app/src/test/.../RunControllerTest.kt):
val source = GpxPlaybackSource(fixes, backgroundScope)
advanceTimeBy(300_000)                             // plays 5 minutes of route
```

Inside `runTest`, move the fake clock with `advanceTimeBy(...)` and `runCurrent()`. Don't rely on `advanceUntilIdle()`: it skips work that runs in `backgroundScope`, so the route would never play.

To use your own route in a test, put the `.gpx` file in your module's `src/test/resources/` and load it with `SampleRoutes.load("my-route.gpx")`.

**On the Android emulator.** Open Extended controls, then Location, then "Load GPX/KML". Pick the file and press play (1x, 2x or faster). The emulator then reports the route as the phone's GPS position, so this tests the real `GpsLocationSource` once `RunParts` uses it. The first position takes about 3 seconds: the filter waits until 3 fixes in a row agree. The emulator is not installed on Rafiq's Mac, because there isn't enough disk space.

## Versions

Every version number is in `gradle/libs.versions.toml`, except Gradle's own, which is in `gradle/wrapper/gradle-wrapper.properties`. Why each version was picked, why the oldest Android version is 8.0, and how the package name was chosen are in [`docs/decisions.md`](docs/decisions.md).

## Open points

- **Map:** MapLibre with OpenStreetMap data, in `map/` (decided 17 Nov 2026). The map pictures come from OpenFreeMap for now; who serves them is still open. Berk's Run and Summary screens still need a slot to show it, so in the app the Run screen still draws the runner in the middle and the zombies as red dots. To see the map now, use the debug preview (`map/README.md`).
- **GPS:** the app uses `GpsLocationSource` and its filter since 19 Nov 2026 (see `location/README.md`). Still to do: a run outside on a real phone. The app asks for precise location before a run (FR-19), and each run goes on in `RunService` with the screen off (NFR-04).
- **The chase:** Denzel's endless mode, ported to Kotlin from his prototype (`chase/README.md`). His Distance and Supply run modes aren't ported yet. What the zombies learn is kept in a file on the phone between runs (`docs/decisions.md`, "The chase").
- **Consent and the DPIA:** Ilias's card, in `privacy/` and `docs/privacy/`. The app doesn't ask for consent yet. Who does which part is in `privacy/README.md`.
- **Accounts:** not in the skeleton. The backlog puts "create an account" at Highest, but the plan puts user accounts out of scope. This is still open.

Requirement IDs in code comments (FR-01 to FR-23, NFR-01 to NFR-12) refer to the group's requirements and MoSCoW list (v2).

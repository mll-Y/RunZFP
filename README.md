# RunZ app (Android)

RunZ is an Android running game: imaginary zombies, shown as red dots, close in on the runner's real GPS position. This folder is the app's code, written in Kotlin.

This is the **skeleton** from the Sprint 1 card "Make the app skeleton" (9 to 15 Nov 2026). It has the modules, the shared interfaces, and a fake for each one, so one run already works from Start to Summary on fake data. Each owner can now replace their fake with the real thing in their own folder. Nobody has to wait for anyone else.

## Build

You need Java 17 or newer (Rafiq's Mac has Java 21) and the Android SDK with Android 36 (`platforms;android-36`). Gradle, the build tool, comes with the project: the `gradlew` script downloads the right version the first time.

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

If IntelliJ offers to upgrade the Android Gradle plugin, say no. IntelliJ IDEA 2026.3 supports it only up to version 9.3 (see "Versions").

## Who owns which folder

Each folder is a Gradle module (a part of the project that builds on its own). The owners and their tasks come from the project plan, "Team ownership and review". The plan also says Raf coordinates the builds, "but each owner fixes their own module".

| Folder | Owner | What's in it now | Android code? |
|---|---|---|---|
| `app/` | Raf | Navigation, the wiring, the run state machine (`RunStateMachine`), the run itself (`RunController`), and a stub of `RunService` (the location foreground service) | Yes |
| `core/` | Raf, with each interface agreed with the owner who implements it (plan: "Define module boundaries and interfaces") | The shared data types and interfaces: `Fix`, `LocationSource`, `ChaseEngine`, `RunSummary`, `RunRepository` | No |
| `location/gpx/` | Anatoli | `GpxReader`, `GpxPlaybackSource` (the fake GPS that plays a recorded route), and the sample route | No |
| `location/gps/` | Anatoli | `GpsLocationSource`, the real GPS: a stub that sends nothing yet | Yes |
| `chase/` | Denzel | `SimpleChaseEngine`, a fake chase, and example trace tests | No |
| `ui/` | Berk | Placeholder screens: Home, Run, Summary, Settings and privacy. Also the theme | Yes |
| `data/` | Divs | `InMemoryRunRepository`, a fake that keeps summaries in memory only | Yes |
| `data/src/test/.../privacy/` | Ellia | One example privacy test (a run summary has no field for positions) | No |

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
| `LocationSource` | `GpsLocationSource` (Anatoli) | `GpxPlaybackSource` |
| `ChaseEngine` | Denzel's chase | `SimpleChaseEngine`: three zombies walk straight at the runner at 2 m/s |
| `RunRepository` | Divs's database and API | `InMemoryRunRepository` |

`RunSummary` has no route in it, on purpose: the plan says GPS routes are never uploaded or stored.

The run state machine (`app/.../run/RunStateMachine.kt`):

```
Idle ──Start──▶ Running ──Pause──▶ Paused ──Resume──▶ Running
Running or Paused ──Stop──▶ Finished ──Reset──▶ Idle
```

The screen follows the state. Idle shows Home (or Settings), Running and Paused show Run, and Finished shows Summary.

## Play a GPX route

A GPX file is the common file format for a recorded route: a list of points with latitude, longitude and time. The sample route is `location/gpx/src/main/resources/routes/sample-run.gpx`. It is made up (generated by a script, not a real run): 300 points one second apart, 180 seconds north and then 120 seconds east at 3 m/s (about 10.8 km/h), starting at 52.0 N, 5.0 E. That is about 897 metres.

**In the app.** Tap Start: until the real GPS is in, the app plays the sample route at normal speed (one point per second).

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

**On the Android emulator.** Open Extended controls, then Location, then "Load GPX/KML". Pick the file and press play (1x, 2x or faster). The emulator then reports the route as the phone's GPS position, so this tests the real `GpsLocationSource` once it is in. The emulator is not installed on Rafiq's Mac, because there isn't enough disk space.

## Versions

Every version number is in `gradle/libs.versions.toml`, except Gradle's own, which is in `gradle/wrapper/gradle-wrapper.properties` together with its checksum.

| What | Version | Why |
|---|---|---|
| Android Gradle plugin (AGP: Google's Android build tools for Gradle) | 9.3.1 | IntelliJ IDEA 2026.3's Android plugin "contains updates from Android Studio Quail 2" (JetBrains Marketplace), and Android Studio Quail 2 supports AGP 7.1 to 9.3 (Google). Kotlin 2.4.21 fully supports AGP up to 9.3.1 |
| Kotlin | 2.4.21 | The newest Kotlin whose support table covers AGP 9.3 |
| Gradle | 9.5.1 | AGP 9.3 needs Gradle 9.5.0 or newer. Kotlin 2.4.21 fully supports Gradle up to 9.7.0 |
| compileSdk and targetSdk | 36 | Android 36 is installed on Rafiq's Mac (stack.md) |
| minSdk (oldest Android version the app runs on) | 26 (Android 8.0) | About 99% of active Android phones, and the lowest version that needs no extra code. See "The oldest Android version" below |
| Java | 17 | The oldest Java that AGP 9.3 accepts, so any newer Java can build it |
| Compose BOM, core-ktx, lifecycle | 2026.06.01, 1.18.0, 2.10.0 | The newest versions that still build against Android 36. Compose 1.12, core 1.19 and lifecycle 2.11 need Android 37, so don't upgrade them without also moving to compileSdk 37 |


### The oldest Android version (minSdk 26)

Set on 10 Nov 2026 from the market figures below. Rafiq leads software and can change it. "Phones covered" is the share of Android phones running that version or newer.

| Oldest version | Phones covered, worldwide (Google, Oct 2026) | Phones covered, Netherlands (StatCounter, Oct 2026) | What changes in the code |
|---|---|---|---|
| Android 7.0 (API 24) | 99.4% | 99.7% | Needs extra setup (desugaring) to use `java.time`, which `GpxReader` uses |
| **Android 8.0 (API 26)** | **99.0%** | **99.4%** | **Nothing extra: `java.time` and notification channels are built in** |
| Android 9 (API 28) | 97.0% | 98.5% | Nothing saved compared with 26 |
| Android 10 (API 29) | 93.9% | 97.2% | Saves one version check in `RunService`, but leaves out about 1 in 16 phones worldwide |
| Android 11 (API 30) | 88.2% | 94.4% | Leaves out about 1 in 8 phones worldwide |

- Below 26 isn't worth it: it adds about 0.4% of phones and needs extra setup.
- Above 26 saves no real work: AndroidX (`ServiceCompat`, `NotificationCompat`) already handles the differences between Android 8 and 10. Raising it to 29 would only drop about 5% of phones worldwide.
- The libraries allow it. Our AndroidX libraries need 23 or newer. New AndroidX releases need 24 or newer ("AndroidX libraries have the default minSdk of 24"). Google's location library (`play-services-location` 21.4.0) needs 23.
- Google's figures are phones that used the Play Store recently (the file Android Studio uses). StatCounter counts web traffic, not phones. Neither one is split by age, so they don't show how young runners differ (NFR-08).
- To test on the older versions, the group needs a phone or emulator with Android 8 or 9. Nobody has checked yet whether the group has one.

## Package name

The package name and app ID are `com.runz`, set by Rafiq on 10 Nov 2026. That day no app on Google Play used it (its Play Store page didn't exist). Each module adds its own name: `com.runz.core`, `com.runz.chase`, `com.runz.location.gpx`, and so on. The name can still change, but the app ID can't once the app is on Google Play. To change it, edit `namespace` and `applicationId` in `app/build.gradle.kts`, the `namespace` lines in the other modules, the `package` lines, and the folders under `src/*/kotlin/com/runz/`.

## Open points

- **Map:** none yet (Google Maps, OpenStreetMap or OpenFreeMap is still open). The Run screen draws the runner in the middle and the zombies as red dots at their real distance and direction.
- **GPS:** `GpsLocationSource` sends nothing yet, and the app doesn't ask for location permission yet. `RunService` exists but isn't started yet (see its TODO).
- **The chase:** all numbers in `SimpleChaseEngine` (2 m/s, 20 m catch zone, 80 m start distance) are placeholders, not design decisions.
- **Accounts:** not in the skeleton. The backlog puts "create an account" at Highest, but the plan puts user accounts out of scope. This is still open.

Requirement IDs in code comments (FR-01 to FR-23, NFR-01 to NFR-12) refer to the group's requirements and MoSCoW list (v2).

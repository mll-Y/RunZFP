# Decisions

Why the app's versions, its oldest Android version and its package name are what they are, where a run lives, why there are no backups, the run's own rules, and the map.

## Versions

Every version number is in `gradle/libs.versions.toml`, except Gradle's own, which is in `gradle/wrapper/gradle-wrapper.properties` together with its checksum.

| What | Version | Why |
|---|---|---|
| Android Gradle plugin (AGP: Google's Android build tools for Gradle) | 9.3.1 | IntelliJ IDEA 2026.3's Android plugin "contains updates from Android Studio Quail 2" (JetBrains Marketplace), and Android Studio Quail 2 supports AGP 7.1 to 9.3 (Google). Kotlin 2.4.21 fully supports AGP up to 9.3.1 |
| Kotlin | 2.4.21 | The newest Kotlin whose support table covers AGP 9.3 |
| Gradle | 9.5.1 | AGP 9.3 needs Gradle 9.5.0 or newer. Kotlin 2.4.21 fully supports Gradle up to 9.7.0 |
| compileSdk and targetSdk | 36 | Android 36 is installed on Rafiq's Mac |
| minSdk (oldest Android version the app runs on) | 26 (Android 8.0) | About 99% of active Android phones, and the lowest version that needs no extra code. See "The oldest Android version" below |
| MapLibre (`android-sdk-opengl`) | 13.7.1 | The newest stable version (15 Oct 2026; the "globe" builds are previews). It needs compileSdk 34 and Android 6 (API 23) or newer, so it fits compileSdk 36 and minSdk 26. See "The map" below |
| Java | 17 | The oldest Java that AGP 9.3 accepts, so any newer Java can build it |
| Compose BOM, core-ktx, lifecycle | 2026.06.01, 1.18.0, 2.10.0 | The newest versions that still build against Android 36. Compose 1.12, core 1.19 and lifecycle 2.11 need Android 37, so don't upgrade them without also moving to compileSdk 37 |


## The oldest Android version (minSdk 26)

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

## Where a run lives

Decided on 17 Nov 2026 by Rafiq: `RunService` owns the run, and the screens only show it.

A run has to go on with the screen off (NFR-04). Android can close a screen that isn't showing, and anything that belongs to the screen (its `ViewModel`) goes with it. So the run can't belong to the screen.

| Option | What happens | Picked? |
|---|---|---|
| The run lives in `RunService`, the screens show it through `RunSession` | The run goes on when the screen is closed. When the runner opens the app again, it shows the same run | Yes |
| Only the GPS lives in `RunService`, the run stays in the screen | Simpler, but if Android closes the screen, the chase and the counting stop while the GPS goes on | No |

Two details follow from this:

- "play again" on the summary (2 Dec 2026) starts a new run in the same game mode and difficulty, after the same location check as Start. The new run takes the finished one's place in `RunSession`, so the screen goes straight from the summary to the run without showing Home in between. The finished run's summary is already saved by then.
- `RunService` ends itself at Stop, so location tracking ends with the run (NFR-05). The summary is saved in a scope that lives as long as the app (`RunSession`), so ending the service right after Stop can't cut the save off.
- The location permission is checked before the service starts (FR-19). From Android 14, a location foreground service started without it makes Android throw an error.
- The phone's own location switch is checked too (26 Nov 2026). With precise location allowed but location switched off, a run used to start and wait for a GPS signal that never came ("GPS signal lost"). Now Start asks to turn location on and opens the phone's Location settings.
- The app doesn't ask for the notification permission (Rafiq, 17 Nov 2026), so from Android 13 the service's "Run in progress" notification doesn't show. The runner can still see that location is in use: Android shows its own location indicator at the top of the screen. The run works either way.

## No backups

Decided on 17 Nov 2026 by Rafiq: the app's data is never backed up or copied to another phone.

By default, Android backs up an app's data to the user's Google Drive and copies it to a new phone when the user switches. Turning both off keeps run summaries, and any chase data, on this phone only (NFR-06, and "the route is never stored"). This holds whatever the group decides about saving chase data.

| Where it's set | What it does |
|---|---|
| `android:allowBackup="false"` in `app/src/main/AndroidManifest.xml` | Turns off backup on Android 11 and older, and the cloud backup on Android 12 and newer |
| `app/src/main/res/xml/backup_rules.xml` (`android:fullBackupContent`) | Android 11 and older: excludes all of the app's data, in case backup is ever switched on |
| `app/src/main/res/xml/data_extraction_rules.xml` | On Android 12 and newer, excludes all of the app's data from both the cloud backup and the transfer to a new phone. Needed because, for apps that target Android 12 or newer, `allowBackup="false"` "doesn't disable device-to-device transfers" on devices from some manufacturers ([Android Developers, "Back up user data with Auto Backup"](https://developer.android.com/identity/data/autobackup), read 17 Nov 2026) |

The transfer to an iPhone (from Android 16 QPR2) only happens when an app names its iPhone app in these rules, so there is nothing to exclude for it.

The cost: a runner's run history doesn't move to a new phone.

## The run's own rules

Decided on 17 Nov 2026 by Rafiq, after the group's answers on the chase (Denzel) and the GPS (Anatoli). The chase and the GPS decide what happens, and the run reacts in `app/.../run/RunController.kt`.

| What happens | Whose rule | What the run does |
|---|---|---|
| The chase's timer runs out | Denzel: escaping means surviving until the timer runs out | Ends by itself. The summary says escaped |
| The last life is gone | Denzel: 3 lives, one less after each catch | Ends by itself (Rafiq). The summary says not escaped |
| The GPS signal is lost | Anatoli: lost after 45 seconds without a good position (`LocationFilter` in `location/gps/`) | Pauses by itself, and resumes by itself when the signal is back (Rafiq). A pause the runner chose stays until the runner resumes |
| The runner is faster than running speed, for example on a bike | Denzel: the chase freezes above 22 km/h and goes on below 18 km/h (FR-21) | Doesn't count time or distance while frozen, the same as a pause (Rafiq) |
| Positions come late or unevenly (inside, weak signal) | Anatoli: inside, a position can take about 10 s (#25) | The run clock ticks on its own every second between positions, up to 15 s after the last one, and the time between two positions still counts in full once the next one comes. It never goes backwards, and it stands still while paused or frozen and before the first position (Rafiq, 27 Nov 2026: "smoother and more consistent"). Before, it only moved when a position came in, so it stood still and then jumped |

The chase reports these through `ChaseState` in `core/`: `livesLeft`, `frozen` and `outcome`. They have defaults, so a chase that doesn't use them yet keeps working. Denzel's timer stops during a pause and runs on after Resume (Denzel, 17 Nov 2026), like the run's own clock. Still open with Denzel: does stopping before the timer runs out count as not escaped?

A run the runner stops says "Run Stopped" on the summary, not "You Survived" or "You Died" (Rafiq, 7 Dec 2026). Until then a stopped run said "You Died" if a zombie had ever caught the runner, even with lives left. "You Survived" is for reaching the safehouse or the warehouse, and "You Died" for losing the last life.

## Sound and vibration cues

Decided on 7 Dec 2026 by Rafiq (FR-18: short sound cues tell the runner how close the zombies are, so they rarely have to look at the screen; FR-07: the runner hears when they're caught; NFR-07: no long looks at the screen in traffic).

| What | Choice | Why |
|---|---|---|
| Where the cues play from | `RunService`, the run in the background: `RunCues` (`app/.../run/`) decides, `CuePlayer` (`app/.../service/`) plays | The phone is in a pocket with the screen off, and then the run screen's code doesn't run. The run in `RunService` goes on (NFR-04), so the cues go on with it. That's why they aren't on Berk's run screen, where the TODO was |
| How close | The nearest zombie 100 to 60 m away: a beep every 8 s. 60 to 35 m: every 4 s. Under 35 m: every 1.5 s, a double beep. Further: nothing | 35 m is the largest catch zone (Denzel: 20 to 35 m). The beeps speed up like a heartbeat, so the runner hears the zombies coming without looking. Checked four times a second, so the rhythm doesn't depend on when positions come in |
| Other cues | A catch: a low tone, one long buzz, then one short buzz for each life left. A supply: a rising chime and two short buzzes. Safehouse or warehouse reached: a win tone. The last life gone: a lose tone (only that one, not the catch tone too). GPS lost, or the chase frozen at vehicle speed: a double tone, no buzz | One cue per event. A run the runner stops themselves gives no cue |
| When it's quiet | While paused, without GPS, frozen, after the end, and while the zombies back off after a catch (Denzel's grace period, in running time: 60 s in endless, 30, 20 and 5 s on easy, normal and hard, from `graceSecondsFor` in `chase/`) | No beeps when no zombie can catch the runner |
| The sounds | Android's own tones (`ToneGenerator`), at 80% of the media volume, through headphones when they're in. The runner's music dips for the length of each tone (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`) | No sound files to make or license. Designed sounds can replace them later in one place (`CuePlayer.toneFor`) |
| The buzzes | Vibrated as a game's (media) vibration. Needs the `VIBRATE` permission, which Android grants without asking | Without saying so, Android counts them as touch feedback, which a runner may have turned off (seen on the emulator, 7 Dec 2026) |
| Turning them off | "Sound cues" and "Vibration" under "During a run" in the settings, both on until the runner turns them off (Rafiq). Kept in their own private settings file (`cues`), never backed up. A change counts straight away, also during a run | A placeholder: the switches work, but there's no design yet (`TODO(Berk)` in `SettingsScreen`) |

Checked on the emulator (Android 16, 7 Dec 2026), screen off for the whole run, the GPS fed along a route: the beeps came every 8, 4 and 1.5 s as the zombies came closer, each a tone on the media stream (Android's audio mixer delivered it) and a buzz Android played, none ignored. The chase freezing at 32 km/h and location switched off each gave their cue. Two catches each gave the catch cue, then no beeps for 60 s; the third gave only the lose cue, which played in full after the run had ended. With both settings off, the cues were silent and the music didn't dip. Stopping the run gave no cue. The emulator's GPS repeats its last position when nothing new comes, so the GPS-lost cue was checked by switching location off. Not checked there: the supply and win cues (unit tests only).

Checked again on Berk's new screens (#48), through the app itself: Sound cues unticked in the settings stayed unticked after leaving and coming back, and the next run buzzed for every cue without a tone.

**Still open:** a run outside on a real phone, in a pocket with headphones in and music playing.

**Still open:** the settings section's design (Berk's screen, or Rafiq's).

## The server

Divs's server keeps the run summaries and the leaderboard. Address since 1 Dec 2026 (Divs): `https://runz-api.runz.site`, public https behind Cloudflare Access, so no VPN is needed. Every request carries the header `X-User-Ref` and the app's Cloudflare Access token in two headers. Until then it was `http://10.1.51.73:8000`, plain http, only inside the Fontys EduCloud VPN (17 Nov 2026).

| What | Choice | Why |
|---|---|---|
| Plain `http://` | Blocked everywhere (`app/src/main/res/xml/network_security_config.xml`) | The server is https since 1 Dec 2026, so the exception for `10.1.51.73` is gone, and with it the open question whether plain http inside the VPN was OK. Until then plain http was allowed to that one address (Rafiq, 17 Nov 2026) |
| Pace | Worked out on the phone with `Pace` in `core/`, and sent as `avgPaceSecondsPerKm` | The summary screen needs it right after the run, also without a network. One formula, so the phone and the server can't disagree. Rounded to a whole second, like the server's demo runs |
| No pace when hardly moving | Slower than 30:00 per km (2 km/h) isn't a pace: the summary shows "-:-- /km", and the server gets 0, as for a run with no distance | Berk's first run with the app, 2 Dec 2026: about 6 minutes at a desk and 21 m of GPS drift showed as "285:00 /km". 2 km/h is slower than any walk, so below it the runner was standing more than moving. One line to change (`Pace.SLOWEST_S_PER_KM`) |
| Speed | Never stored. Worked out from pace wherever it's shown: 3600 ÷ pace | Rafiq's advice (17 Nov 2026): one number can't disagree with itself, and it fits Ellia's rule to collect only what the game needs. No distance or no time means no pace, and speed shows as 0 |
| Who writes the sending | Ilias, in `data/` (Rafiq, 19 Nov 2026; first Divs, 17 Nov). In since #19 | Raf adds the pace function and the http setting, and plugs the code in through `RunParts` |
| Address and headers | `ServerConfig` in `data/`: `https://runz-api.runz.site/api/v1`, and `CF-Access-Client-Id` and `CF-Access-Client-Secret` on every request. `X-User-Ref` goes with scores and run summaries (next row) | What Divs gave on 17 Nov and 1 Dec 2026. One place to change |
| Whose score or run it is | Each install has its own reference (`InstallRef` in `data/`): a random ID, made the first time a score or a run summary is sent, kept in the app's private settings file (no backups), and sent as `X-User-Ref` with those. Reading a leaderboard sends no reference. A reinstall or a new phone gets a new one | Divs, 2 Dec 2026: the server keeps one leaderboard line per reference and game mode, and every phone sent the same `demo-device-001`, so all phones shared one line: sharing a 25 s run as "Raf" turned "Berk 205" into "Raf 205". Made at the first send and left off board reads, so a phone that only looks has no reference (collect only what's needed). Scores and runs sent before stay under the old shared reference |
| The access token | A secret, so it's never in the repo. The build reads it from `local.properties`, `~/.gradle/gradle.properties` or the environment (`data/build.gradle.kts`) into `BuildConfig`. A build without it still works, but the server says no (403), which the app treats like no network | Divs: "not hardcoded in source, not committed to git". Anyone with the APK can read the token out of it, so the APK is shared only inside the group. If it leaks, Divs revokes it and the app is built again with a new one |
| What a run sends | `runId`, `startedAt`, `durationSeconds`, `distanceMeters`, `avgPaceSecondsPerKm`, `clientAppVersion` (Ilias's choice). `startedAt` in the server's own format, ISO 8601 in UTC to the second, like its demo runs | The server checks no fields, so it keeps whatever the app sends. **Still open:** whether `startedAt` is needed (Ellia's rule: only pace, speed and distance) |
| Without a network | A run stays in memory on the phone and the app carries on. A score that can't be sent is dropped | Since 1 Dec 2026 the server is reachable from anywhere with internet; before, only inside the VPN |
| JSON | Written and read by a small `Json` in `data/` | No extra library, and the tests run on any laptop (Android's own `org.json` isn't there in unit tests) |

## The chase

Decided by Rafiq on 19 Nov 2026: porting Denzel's chase and switching to the real parts are Raf's card, the game mode first (FR-04, FR-07, FR-08, FR-09, FR-10, FR-21, NFR-09).

| What | Choice | Why |
|---|---|---|
| The chase | `ZombieChaseEngine`: Denzel's endless mode, ported from his JavaScript prototype (`chase/prototype/zombie-ai-js/runz-chase-engine.js`) | Endless is the MVP's one game mode |
| How faithful | Line by line, with his numbers, his maths and his trained Q-table. Since 7 Dec 2026 the prototype copy (`runz-chase-engine.js`) is his script exactly, numbers included. `PrototypeParityTest` plays a 19-minute endless run, a Distance run and a Supply Run through both with the same random numbers: the same lives, freezes and catches on every fix, and every zombie, the safehouse and each supply within 1e-9 degrees (about 0.1 mm) | So the chase in the app is Denzel's design, not a new interpretation of it |
| The chase's numbers | Denzel's, as his script has them on 7 Dec 2026: easy 8 to 14 km/h, 2 zombies at the start, up to 10, one more every 60 s; normal 10 to 16 km/h, 3, up to 20, every 30 s; hard 12 to 20 km/h, 4, up to 30, every 15 s; endless 10 to 18 km/h, 2, no limit, every 30 s, 60 s of grace. Idle zombies 4.5 km/h, route squares 35 m, prediction steps 40 m. No zombie is ever faster than 16 km/h. From 18 Nov to 7 Dec 2026 the app kept gentler ones (endless: 7 to 12 km/h, one more every 90 s up to 12) | Rafiq, 7 Dec 2026: port all of Denzel's numbers. Played through his script with a runner heading straight for each target, an easy Supply Run never reached the warehouse (320 tries at 12 to 17 km/h; 1 or 2 supplies mostly, 3 at best). That runner doesn't dodge |
| Left out for now | His script's zombie movement (`motion`) and pointing-arrow (`navigation`) data for the screen. (His Distance and Supply Run came in on 30 Nov 2026, #31.) | Nothing in the app would read them: the map already glides the dots (`MapGlide`), and an arrow is Berk's to design. The arrow's direction can go on the chase's target when he wants one (Rafiq, 7 Dec 2026) |
| Difficulty | Endless doesn't use it | Denzel: endless has no difficulty choice, it gets harder the longer you survive |
| What the zombies learn | Kept between runs in one file on the phone, `chase-model.txt` in the app's private storage: the route predictor's counts per 35 m square (25 m until 7 Dec 2026: a file from before then, version 1, is set aside and the next chase starts fresh) and how well each tactic worked. Never sent, and the app has no backups | Rafiq, 19 Nov 2026: stored locally, checked against the privacy rules; decided between Denzel and Ilias |
| End of a run | `ChaseEngine` has `end()`, called once when the run finishes. `ZombieChaseEngine` counts the run there and hands what it learned to the app | The prototype's `end()`. A default that does nothing, so other chases don't change |
| When the zombies learn | Stretch by stretch as the run goes (every 10 m of the track), so later in the same run the route prediction already knows the way taken. Until 3 Dec 2026 only at the end of a run. What's learned is the same, and it's still only kept on the phone when the run ends | Denzel, 3 Dec 2026 (`learnSegment` in his prototype). Ported with `PrototypeParityTest` made again from his new prototype |
| Supplies in a Supply Run | 5 on every difficulty (`supplyCountFor`), evenly around the start, 1 km away on easy, 2 km on normal and 5 km on hard. From 3 to 7 Dec 2026: 3, 5 or 10, 150 to 400 m away | Denzel, 7 Dec 2026 (`SUPPLY_COUNT_MAX`, `supplyDistanceM`, his script attached to #47). His prototype can also take a smaller number asked for; the app has no setting for that yet |
| Distance | Reach the safehouse: a place 300 m from the start in a random direction, put down at the run's first position. It counts as reached inside the pickup zone (25 to 40 m). The run screen shows the straight line to it (`safehouseLeftM` in `app/`). Until 7 Dec 2026: run 1, 1.5 or 2 km | Denzel, 7 Dec 2026. Berk's screens already called the mode "Safe house" |
| The opening wave | One more zombie than the mode's start number at the start, 50 to 120 m away, and never an ambush. After it the count follows the clock again: in endless three at the start, a fourth at 1 minute | Denzel, 7 Dec 2026 (`openingBonus`, `INITIAL_SPAWN_MIN_M`). Ported with `PrototypeParityTest` made again from his new prototype, now with a Distance and a Supply Run trace too |
| After a pause | The first fix after a pause only puts the runner where they are now, so the zombies don't leap ahead | The prototype has no pause, so this is the port's addition. The run pauses when the GPS signal is lost too |
| The GPS | `RunParts` uses `GpsLocationSource`. The sample route stays for tests and the map preview | Checked on the emulator, with the sample route fed into the emulator's GPS |

Still open: a run outside on a real phone, now with Denzel's harder numbers. Deleting your data: the routes learning file (`chase-model.txt`) is removed when the app's data is cleared or the app is uninstalled; a "delete my data" button would need to delete it too.

## Bug fixes from the test run (8 Dec 2026)

Found in a test run on 8 Dec 2026 and fixed at the root, with the group's go-ahead for bug fixes in everyone's folders (Rafiq). Each fix has a test that fails without it.

| What was wrong | The fix | Where |
|---|---|---|
| A runner standing still (at a traffic light, say) slowly lost lives, and the run counted metres nobody ran. A phone that doesn't move still gives positions that wander a few metres and a speed a little above 0. Everything after the GPS took that as walking: the chase kept switching off its "zombies wait 35 m away" rule (it needs 5 s under 1.5 km/h, and one higher reading started the 5 s again) and the zombies crept in; the run counted the wander as distance (100 to 170 m in 2 minutes in a model of a phone's GPS); the dot drifted on the map | The GPS filter knows when the runner stands still and then gives one spot with speed 0, until they really move off. With a GPS speed: under 0.5 m/s for 3 s near one spot; moving off is 1 m/s or more on two positions in a row. Without one (Wi-Fi positions inside): 10 s inside a circle of twice the GPS error (8 to 25 m), and moving off is two positions in a row outside it. In the model: 0 of 60 lives lost standing still for 5 minutes on every difficulty (27 to 60 before), and 0 m counted | `StandingStill` in `location/gps/`, used by `LocationFilter` (Anatoli's). `StandingStillTest` (`app/`) plays it through the filter, the chase and the run |
| Even with exact positions, the widest catch zone (35 m, at a GPS error of 14 m or more) reached as far as the zombies wait (35 m), so a waiting zombie caught a runner standing still on Normal and Hard (30 of 30 lives in Denzel's script too) | No catches while the zombies wait for a runner who stands still | `ZombieChaseEngine`, and the same line in the prototype copy (`runz-chase-engine.js`). The parity traces came out the same. Denzel's own file at the repository root is unchanged |
| After a gap in positions without a GPS speed, the chase divided the distance by at most 10 s, read a jogger as a bike and froze, and the run dropped that stretch | The speed uses the real time between the positions | `ZombieChaseEngine` and the prototype copy; traces the same |
| A position that still came in after the safehouse or warehouse was reached said "out of lives" | The chase remembers it was won, as Denzel's script does | `ZombieChaseEngine` |
| A damaged routes file with a huge tactic count would hang the app (the tactic picker draws that many random numbers) | Counts outside 0 to 10,000 make the file unreadable, so the next chase starts fresh. The app itself halves them past 100 | `ChaseModelText` |
| A catch was hard to see: "Caught!" showed for one GPS position, about a second, and a catch could seem to come from a distance | "Caught! 2 lives left" shows for 3 s of running time. The map shows the catch zone as a faint red circle around the runner, its real size in metres (20 to 35 m, from the chase), and the radar (map tiles off) shows it too | `RunSnapshot.lastCatchAtMs` and `caughtRecently()` (`app/`), `ChaseState.catchZoneM` (`core/`), `MapGeoJson.catchZone` and `RunMap`, Berk's `RunScreen` |
| The radar (map tiles off) showed a supply icon at a fixed place, also in Endless | It shows the real next goal, where it is | Berk's `RunScreen` |
| Opened again during a run (the run goes on in `RunService`), the app forgot the game mode and difficulty chosen on Home, so the run screen showed another mode's goal and "play again" could start at Normal | The run keeps its own game mode and difficulty until Reset, and the screens use those | `RunSnapshot.gameMode` and `difficulty` |
| Home's CREATE GAME could open on another game mode than the scoreboard showed, after a run or a cancelled dialog | It opens on the game mode the app has chosen | Berk's `HomeScreen` |
| Setting the phone's time during a run (a network time update, or by hand) moved the run clock by up to 15 s | The run clock ticks by a steady clock; only the start time is the time of day | `RunController` (`clock`, `wallClock`) |
| When the GPS moved the runner to a new spot after a jump, it says lost and back at once (so the jump isn't counted as distance), and that played the "GPS lost" cue | The cue plays once the signal has been gone for 2 s | `RunCues` |
| A catch and a supply on the same position: the supply's tone and buzz cut the catch's off (the phone plays one at a time) | Only the most important cue of a moment plays: the catch | `RunService` |
| Turning off run history deleted the runs on the phone, but a delete the server didn't get (no internet, a server error) was forgotten, and the run stayed on the server. A delete could also reach the server before the run's own upload, and the upload then left it there | Runs leave the phone's history at once, but the app keeps a run until the server confirms it's deleted, tries again after 10 s, 1 minute and 5 minutes, and again with every later delete. Requests to the server go one at a time, so a delete never overtakes the upload of the same run | `HttpRunRepository` (`data/`) |
| On Android 8 to 11, GPS positions too poor to use (worse than 40 m, under trees or between tall buildings) kept the usable Wi-Fi positions out, and after 45 s the run paused as "signal lost" | Only a usable GPS position keeps Wi-Fi positions out | `GpsLocationSource` (Anatoli's). Android 12 and later use the phone's own mix of the two |

Still open:
- Standing still without a GPS speed (Wi-Fi positions inside) can still cost a life when the position wanders more than a few metres: without the phone's speed, a wandering position can't be told from a slow walk within seconds.
- The GPS error the chase is given (Anatoli, Denzel): the filter passes on its own smoothed error, about half the phone's figure, so the catch zone stays at 20 m until the phone's error passes about 18 m, and the pickup zone at 25 m until about 27 m. Denzel's rule is 2.5 times the GPS error. Which figure is meant?
- The map's tile cache (Ellia): MapLibre keeps the map squares it loaded in the app's storage (`mbgl-offline.db`, seen on the emulator), each about 1.5 by 2.4 km, with when it was last used, so it shows roughly where and when the app was used. Keep it, clear it after each run, or switch it off?
- Hard mode: a life every 7 to 8 s after the first catch (5 s of grace, and zombies back off at 12 km/h, barely faster than a jogger). Denzel's numbers, left for later.
- A delete still failing after the tries is forgotten when the app closes. Deleting everything under the install reference would cover it (open with Ilias and Divs, under the leaderboard).

## The map

Decided by Rafiq: MapLibre with OpenStreetMap data (16 Nov 2026, locked in on 17 Nov). The code is in `map/`.

| What | Choice | Why |
|---|---|---|
| Library | MapLibre, the OpenGL build (`org.maplibre.gl:android-sdk-opengl`) | Open source, with no API key or billing account (Google Maps needs both), and the group chooses who gets the map requests (Ellia's rules). The OpenGL build runs on more phones and on the emulator than the default Vulkan build (`android-sdk`) |
| Map data | OpenStreetMap | Free, and the same everywhere |
| Map pictures (tiles) | OpenFreeMap's "liberty" style, for now | A placeholder until the group picks the host. Whoever serves the tiles sees the phone's IP address and the area on screen, so the consent text must name them (Ellia). Changing the host is one line: `MapStyle.TILES` in `map/.../RunMap.kt` |
| Credit | MapLibre's own credit button | OpenStreetMap's licence requires "© OpenStreetMap contributors" on the map |
| Permissions | `INTERNET` and `ACCESS_NETWORK_STATE`, which MapLibre adds | `ACCESS_WIFI_STATE`, which MapLibre also asks for, is removed in the app's manifest: MapLibre's code doesn't use it (checked 17 Nov 2026). Its code has no telemetry either |
| The route | In memory only (`RunSnapshot.route`) | Shown on the map and on the summary, gone at Reset, never saved (Rafiq, 16 Nov 2026; Ellia's rules, 17 Nov 2026) |
| Where it's shown | In Berk's screens, since 19 Nov 2026: the Create Game box, the Run screen and the Summary. Each has an optional map slot, and `app/RunZApp.kt` fills it with `RunMap`. Without one (in his previews) they show his placeholder, or the radar on the Run screen | The map is Raf's (project plan), so the `ui/` module doesn't need the map library. FR-01: the zombies as red dots on a map |
| Before the first position | The Run screen's map starts where the phone last knew it was (`lastKnownSpot` in `app/`, since 27 Nov 2026), zoomed in, so the tiles around the runner load while the GPS finds them. Without one, and in the Create Game box, it starts on the whole of the Netherlands | MapLibre's own start is the whole world, which flashed before the first fix, and the whole country made the run screen look slow until the first position. The last known place is read only once a run has started, only when the runner has allowed the map, and only for the map's first view. It's never counted or kept, and the place itself isn't sent, but the map asks OpenFreeMap for the tiles around it, so OpenFreeMap sees that area, as it does for the map during the run (Ilias, #35). The box doesn't read the phone's location before a run: the app only uses location during a run |
| The summary | Zoomed to the whole route (at least about 200 m across) | The runner sees where they went. The route is still the in-memory one, gone at Reset |
| Moving the dots | The runner's and the zombies' dots glide from one GPS position to the next over 0.9 s, and the map follows the runner's dot (`MapGlide`, since 27 Nov 2026). More than 150 m away, a dot jumps straight there | Rafiq, 27 Nov 2026: "smoother and more consistent". Before, the dots jumped once a second |
| The look | RunZ's own dark style (`map/src/main/assets/runz-dark-premium.json`, Rafiq, 30 Nov 2026), with quiet street names from zoom 15, faint buildings from zoom 14 to 16, dimmed tunnels and no flash while it loads (Rafiq, 1 Dec 2026) | Readable at a glance while running. Street names and buildings stay faint, so the dots stay what the runner sees first |

The cost: MapLibre's drawing code adds about 13 MB per kind of phone processor, and the app carries all four kinds for now.

## The leaderboard

Decided by Rafiq on 17 Nov 2026, and changed on 19 Nov 2026 to match Divs's server (FR-15). The server's side: `POST /api/v1/leaderboard` takes a display name, a score and a game mode, and `GET /api/v1/leaderboard?mode=…` gives a board back, already ranked.

| What | Choice | Why |
|---|---|---|
| Boards | One board per game mode (`GameMode` in `core/GameMode.kt`), with one score per player on each | That's how Divs's server keeps them. On 17 Nov the app ranked one board three ways (time survived, escaped or distance); the server's design replaced that. Since 8 Dec 2026 the server takes only the boards `endless`, `safehouse` and `supply_run` and drops any other score (Divs, after Ilias's security tests), so the Safe house mode sends `safehouse`, not its old name `distance` |
| The game mode's name | `endless`, Denzel's `ENDLESS` (in `chase/prototype`) in lower case. The only mode in the MVP | Rafiq: the mode name on the server is just the game mode. One line to change |
| The score | Worked out on the phone. Endless: time survived in whole seconds, without pauses | Divs's server takes the score as it is. Time survived was Rafiq's guess for endless survival, and it's what Denzel's end-of-run text shows first. Being ready for any of the three still holds: changing it is one line in `RunSummary.score`. The rule is Denzel's, so `GameMode.kt` asks him to review |
| When a score is sent | When the runner taps "share run data" on the run's summary, by `ScoreSender` (`app/`). Each run once: the button then says "shared to the leaderboard" and can't be tapped again. Until 2 Dec 2026 every run's score was sent by itself when the run ended | Rafiq, 2 Dec 2026: the summary's share button sends the run to the leaderboard. Nothing goes out without a tap, and the runner sees that it's shared. The app doesn't check for a new best: the server keeps the boards |
| Display name | Set by the runner in Settings, and kept on the phone only (`DisplayNameStore`, the app's private settings file, no backups). Setting it is how the runner agrees to be on the leaderboard, so without one nothing is sent: the share button then says "set a name to share" and opens Settings, and back from Settings the summary is still there. Remove takes the runner off: no more scores are sent | Rafiq, 17 Nov 2026. Ellia's rules: the leaderboard is optional, under a nickname |
| The name as it's kept | One line, trimmed, at most 20 characters (`DisplayName.clean` in `core/`). Empty means no name | Divs's server sets no limit. 20 characters fit on one line of a board |
| The score after a run | The summary shows the score the leaderboard gets (`RunSummary.score`), and the pace per kilometre from core's `Pace` | One score and one pace everywhere: the summary, the leaderboard and the server. The summary had its own score (distance plus 150 per escaped zombie) and showed metres per second |
| What's on it | A display name and a score only, never a route or a position | Ellia's rules |
| The order | The server's | The app shows the board in the order the server gives it |
| A send that fails | The button says "couldn't share, tap to try again". It never crashes the app and doesn't change the run | Without internet the server can't be reached. The runner decides whether to try again. Once they leave the summary, that run can't be shared any more |
| Talking to the server | `HttpLeaderboard` in `data/` (Ilias, #19): `POST /leaderboard` with `displayName`, `score` and `gameMode`; `GET /leaderboard?mode=…&limit=…` | `FakeLeaderboard` (`app/`) stays for tests |
| Where the board shows | In Home's Scoreboard box and, since 2 Dec 2026, in the summary's: top 10, best first, with the runner's own line marked. Home shows the board of the game mode chosen there (a cover card or the Create Game dropdown), and the summary the board of the run's game mode. It loads when the app opens, each time Home comes back, when a summary opens, and again once the run is shared, so the runner sees their score on it. Without the server it says "Couldn't load the scoreboard. Check your internet connection." with Try again |
| Which game mode a board is | The heading names it ("Scoreboard · Endless Survival"), a line under it says what the scores count ("Scores are seconds survived", or "metres run"), and each score has its unit ("358 s", "21 m") | Rafiq, 2 Dec 2026: the board changes with the game mode, and a bare number didn't say which mode or what it counted | The board was read from the server since #20, but no screen showed it (26 Nov 2026). Home already had the Scoreboard box. ui/ gets the board from the app, so it never talks to the server |

Still open:
- The install reference (Ilias, Divs): the wording about it in Settings and the consent text; whether the app should now list and delete everything under its reference when the runner withdraws; and when the reference itself should be forgotten. Divs: board reads send no `X-User-Ref`, and the server answers them without it.
- Reading the board asks no consent: it sends nothing about the runner and no reference, to the group's own server (Ilias to confirm). The design of the board, on Home and on the summary (Berk).
- The settings screen's design (Berk) and the name rules (Berk and Ellia: the 20 characters, and the "use a nickname, not your real name" line). Scores already sent stay on the board when the name is removed, until deleting scores is done.
- The Distance score: still the metres run, now that Distance ends at a safehouse 300 m away (Rafiq, 7 Dec 2026: keep it the same). Whether it should count something else, such as the time to reach the safehouse, is open (Denzel's rule).
- Deleting scores. The server has no way to delete one yet, and Ellia's rules say deleting your data removes the nickname and scores from the server. Someone else is on it (Rafiq, 19 Nov 2026).

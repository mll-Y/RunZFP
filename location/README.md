# location

Where the runner's position comes from. Both folders implement `LocationSource` from [`core/`](../core/). Owner: Anatoli.

| Folder | What's in it | Android code? |
|---|---|---|
| [`gps/`](gps/) | [`GpsLocationSource.kt`](gps/src/main/kotlin/com/runz/location/gps/GpsLocationSource.kt): the real phone GPS, cleaned up by the GPS filter | Yes |
| [`gpx/`](gpx/) | The fake GPS. [`GpxReader.kt`](gpx/src/main/kotlin/com/runz/location/gpx/GpxReader.kt) reads a GPX file (the common file format for a recorded route). [`GpxPlaybackSource.kt`](gpx/src/main/kotlin/com/runz/location/gpx/GpxPlaybackSource.kt) plays it back as if the runner were moving. [`SampleRoutes.kt`](gpx/src/main/kotlin/com/runz/location/gpx/SampleRoutes.kt) loads the made-up sample route | No |

The app uses `GpsLocationSource` since 19 Nov 2026. The fake GPS is still used by the tests and the map preview. How to play a route in a test or on the emulator is in the root `README.md`, "Play a GPX route".

Files in `gps/`:

| File | What it does |
|---|---|
| `GpsLocationSource.kt` | Reads the phone location once a second (GPS plus wifi and masts like Google Maps, so it works inside too) and sends the cleaned up fixes |
| `LocationFilter.kt` | Throws out bad positions: off by more than 40m, older than 10 sec, from before the run, or jumping faster than 12 m/s (unless the GPS says we're actually that fast, like on a bike), only trusts a new position once 3 fixes in a row agree (the first fix can be far off), smooths the position, and sends Lost after 45 s without a good fix and Recovered when it's back. Plain Kotlin, so its tests run on a laptop |

Lost pauses the run (`RunController`), so it waits 45 seconds: a short tunnel or underpass doesn't pause anything. All the numbers are first guesses, to be tuned after real runs.

Run only these tests:

```
./gradlew :location:gpx:test :location:gps:test
```

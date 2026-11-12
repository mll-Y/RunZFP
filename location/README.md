# location

Where the runner's position comes from. Both folders implement `LocationSource` from [`core/`](../core/). Owner: Anatoli.

| Folder | What's in it | Android code? |
|---|---|---|
| [`gps/`](gps/) | [`GpsLocationSource.kt`](gps/src/main/kotlin/com/runz/location/gps/GpsLocationSource.kt): the real phone GPS. A stub that sends nothing yet | Yes |
| [`gpx/`](gpx/) | The fake GPS. [`GpxReader.kt`](gpx/src/main/kotlin/com/runz/location/gpx/GpxReader.kt) reads a GPX file (the common file format for a recorded route). [`GpxPlaybackSource.kt`](gpx/src/main/kotlin/com/runz/location/gpx/GpxPlaybackSource.kt) plays it back as if the runner were moving. [`SampleRoutes.kt`](gpx/src/main/kotlin/com/runz/location/gpx/SampleRoutes.kt) loads the made-up sample route | No |

Until the real GPS works, the app plays the sample route. How to play a route in a test or on the emulator is in the root `README.md`, "Play a GPX route".

What the real GPS has to do is in the comment at the top of `GpsLocationSource.kt`.

Run only these tests (`gps/` has none yet):

```
./gradlew :location:gpx:test
```

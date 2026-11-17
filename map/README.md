# map

The map during and after a run (FR-01, FR-05), drawn by MapLibre from OpenStreetMap data. Owner: Raf. It's a separate piece, as Berk asked, so the screens stay small. Why MapLibre: [`docs/decisions.md`](../docs/decisions.md), "The map".

| File | What it does |
|---|---|
| [`RunMap.kt`](src/main/kotlin/com/runz/map/RunMap.kt) | `RunMap`: the runner as a blue dot, the zombies as red dots and the route as a line, following the runner. Also `MapStyle.TILES`, where the map pictures come from |
| [`MapGeoJson.kt`](src/main/kotlin/com/runz/map/MapGeoJson.kt) | Turns the runner, the zombies and the route into GeoJSON, the text MapLibre draws from |

**Where the map pictures come from:** OpenFreeMap for now, as a placeholder. Whoever serves them sees the phone's IP address and the area on screen, so the consent text must name them. The group picks the host (Ellia's rules, 17 Nov 2026). Changing it is one line, `MapStyle.TILES`.

**The route** is kept in memory only (`RunSnapshot.route` in `app/`). It's shown on the map and gone at Reset, and it's never saved.

**Showing it in the app:** Berk's Run and Summary screens need an optional map slot (the `TODO(Berk)` in `RunMap.kt` and `app/.../RunZApp.kt`). Until then, a debug build has a preview with a fake run (the sample route, four times as fast). With the app installed on a phone or the emulator:

```
adb shell am start -n com.runz/.MapPreviewActivity
```

Run only these tests:

```
./gradlew :map:test
```

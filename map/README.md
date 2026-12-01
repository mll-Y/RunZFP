# map

The map before, during and after a run (FR-01, FR-05), drawn by MapLibre from OpenStreetMap data. Owner: Raf. It's a separate piece, as Berk asked, so the screens stay small. Why MapLibre: [`docs/decisions.md`](../docs/decisions.md), "The map".

| File | What it does |
|---|---|
| [`RunMap.kt`](src/main/kotlin/com/runz/map/RunMap.kt) | `RunMap`: the runner as a blue dot, the zombies as red dots and the route as a line, following the runner. Also `MapStyle.TILES`, the map's style |
| [`MapGeoJson.kt`](src/main/kotlin/com/runz/map/MapGeoJson.kt) | Turns the runner, the zombies and the route into GeoJSON, the text MapLibre draws from |
| [`MapCamera.kt`](src/main/kotlin/com/runz/map/MapCamera.kt) | Where the map looks: the start (on the runner, or where the phone last knew it was, or the whole of the Netherlands) and the area around the whole route, for the summary |
| [`MapGlide.kt`](src/main/kotlin/com/runz/map/MapGlide.kt) | The dots move smoothly from one GPS position to the next (0.9 s) instead of jumping; more than 150 m away, a dot jumps straight there |

**How the map looks:** RunZ's own dark style, [`src/main/assets/runz-dark-premium.json`](src/main/assets/runz-dark-premium.json), in the app (Rafiq, 30 Nov 2026). It's OpenFreeMap's Dark with wider streets, a flat colour for motorways and darker colours. Borders, outlines, place names and motorway names are hidden. Since 1 Dec 2026: quiet grey street names from zoom 15, faint buildings that fade in from zoom 14 to 16, roads in tunnels at a third of their strength, a 0.3 s fade when the style changes, and the map's ground colour while it loads, so it doesn't flash.

**Where the map pictures come from:** OpenFreeMap for now, as a placeholder: the style asks it for the tiles, fonts and icons. Whoever serves them sees the phone's IP address and the area on screen, so the consent text must name them. The group picks the host (Ellia's rules, 17 Nov 2026). Changing it is changing the URLs in the style file.

**The route** is kept in memory only (`RunSnapshot.route` in `app/`). It's shown on the map and gone at Reset, and it's never saved.

**Showing it in the app:** Berk's screens have map slots, and `app/.../RunZApp.kt` passes `RunMap` into them (since 19 Nov 2026), so `ui/` doesn't need the map library:

- **Create Game box:** no run yet, so it shows the whole of the Netherlands.
- **Run screen:** the runner, the zombies as red dots and the route so far. The map follows the runner.
- **Summary:** the whole route (`fitRoute`), with where the run ended.

Without a runner, the map starts on the whole of the Netherlands instead of the whole world (`MapCamera`). A debug build also has a preview with a fake run (the sample route, four times as fast), to check the map without a run or GPS. With the app installed on a phone or the emulator:

```
adb shell am start -n com.runz/.MapPreviewActivity
```

Run only these tests:

```
./gradlew :map:test
```

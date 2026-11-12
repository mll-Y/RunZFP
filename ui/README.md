# ui

The screens and the theme, built with Jetpack Compose (Android's way of building screens in Kotlin code). All of them are placeholders for now. Owner: Berk.

| File | What it shows |
|---|---|
| [`HomeScreen.kt`](src/main/kotlin/com/runz/ui/HomeScreen.kt) | Start a run in one tap, or open the settings |
| [`RunScreen.kt`](src/main/kotlin/com/runz/ui/RunScreen.kt) | The runner in the middle and the zombies as red dots around them, with Pause, Resume and Stop. No map yet |
| [`SummaryScreen.kt`](src/main/kotlin/com/runz/ui/SummaryScreen.kt) | After a run: time, distance, and whether the runner escaped |
| [`SettingsScreen.kt`](src/main/kotlin/com/runz/ui/SettingsScreen.kt) | Settings and privacy. Ellia decides what it must offer |
| [`Format.kt`](src/main/kotlin/com/runz/ui/Format.kt) | Turns seconds and metres into text, like "2:05" and "1.23 km" |
| [`theme/Theme.kt`](src/main/kotlin/com/runz/ui/theme/Theme.kt) | Colours and the theme. Zombie dots are red |

Which screen shows when is decided in [`app/`](../app/), in `RunZApp.kt`.

To see a screen without a phone, open its file in IntelliJ IDEA and switch to the split or design view. Each screen has a `@Preview`.

There are no tests in this module yet.

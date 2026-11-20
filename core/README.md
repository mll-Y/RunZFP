# core

The shared types and interfaces. An interface says what a part must be able to do, without saying how. The other modules talk to each other only through these, so each owner can build their part on their own. Plain Kotlin, with no Android code. Owner: Raf, and each interface is agreed with the owner who implements it.

| File | What's in it | Implemented by |
|---|---|---|
| [`LocationSource.kt`](src/main/kotlin/com/runz/core/LocationSource.kt) | `LocationSource`, `Fix` (one GPS position) and `LocationEvent` (a new fix, or the signal was lost or came back) | Anatoli, in [`location/`](../location/) |
| [`ChaseEngine.kt`](src/main/kotlin/com/runz/core/ChaseEngine.kt) | `ChaseEngine` (with `end()`: the run is over, so a chase that learns can do that), `Zombie`, `ChaseState` (with the lives left, whether the chase is frozen, and how it ended: `ChaseOutcome`) and `Difficulty` | Denzel, in [`chase/`](../chase/) |
| [`RunRepository.kt`](src/main/kotlin/com/runz/core/RunRepository.kt) | `RunRepository` and `RunSummary` (what is kept after a run, with no route in it) | Divs, in [`data/`](../data/) |
| [`Leaderboard.kt`](src/main/kotlin/com/runz/core/Leaderboard.kt) | `Leaderboard` (read a game mode's board, send a score) and `LeaderboardEntry` (rank, display name and score, never a route) | Divs, on the server. A fake in [`app/`](../app/) until the app talks to it |
| [`GameMode.kt`](src/main/kotlin/com/runz/core/GameMode.kt) | `GameMode` (each one has its own board on the server; endless for now) and the score a run puts on that board | The score rule is Denzel's. Endless uses time survived for now |
| [`RunState.kt`](src/main/kotlin/com/runz/core/RunState.kt) | `RunState`: Idle, Running, Paused, Finished | Used by the run state machine in [`app/`](../app/) |
| [`Geo.kt`](src/main/kotlin/com/runz/core/Geo.kt) | `Geo`: distances in metres between GPS points | Used by everyone |
| [`Pace.kt`](src/main/kotlin/com/runz/core/Pace.kt) | `Pace`: seconds per kilometre from a run's time and distance, and km/h from the pace. Also `paceSecondsPerKm` and `speedKmh` on a `RunSummary` | Used by everyone: the summary, the leaderboard, and what's sent to the server |
| [`DisplayName.kt`](src/main/kotlin/com/runz/core/DisplayName.kt) | `DisplayName`: the runner's leaderboard nickname as it's kept and sent (one line, trimmed, at most 20 characters; empty means not on the leaderboard) | Used by the settings screen in [`ui/`](../ui/) and `DisplayNameStore` in [`app/`](../app/) |

Each interface also has a fake: a simple stand-in that behaves like the real thing, so the app already runs before the real part is ready.

A change to an interface affects everyone who uses it, so it needs Raf and the owner who implements it (`CONTRIBUTING.md`, rule 4).

Run only these tests:

```
./gradlew :core:test
```

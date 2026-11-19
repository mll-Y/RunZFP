# data

Where run summaries are kept, and the code that talks to Divs's server. It implements `RunRepository` and `Leaderboard` from [`core/`](../core/). Owner: Divs. The server code is Ilias's, and so are the privacy tests.

| File | What it does |
|---|---|
| [`ServerConfig.kt`](src/main/kotlin/com/runz/data/ServerConfig.kt) | Where Divs's server is (`http://10.1.51.73:8000/api/v1`, only inside the Fontys EduCloud VPN) and the `X-User-Ref` header it reads |
| [`HttpRunRepository.kt`](src/main/kotlin/com/runz/data/HttpRunRepository.kt) | Sends each finished run to `POST /runs` and keeps a copy in memory. Without the VPN the run stays in memory and nothing crashes |
| [`HttpLeaderboard.kt`](src/main/kotlin/com/runz/data/HttpLeaderboard.kt) | Sends a score to `POST /leaderboard` and reads a game mode's board from `GET /leaderboard`. Both throw when the server can't be reached; the app handles that |
| [`Json.kt`](src/main/kotlin/com/runz/data/Json.kt) | Just enough JSON to write a request safely and read the server's answers, with no extra library |
| [`InMemoryRunRepository.kt`](src/main/kotlin/com/runz/data/InMemoryRunRepository.kt) | A fake `RunRepository`: keeps summaries in memory only, so they're gone when the app closes |
| [`InMemoryRunRepositoryTest.kt`](src/test/kotlin/com/runz/data/InMemoryRunRepositoryTest.kt) | Tests for the fake |
| [`HttpRunRepositoryTest.kt`](src/test/kotlin/com/runz/data/HttpRunRepositoryTest.kt), [`HttpLeaderboardTest.kt`](src/test/kotlin/com/runz/data/HttpLeaderboardTest.kt) | What is sent to the server and how its answers are read, against `FakeServer` (a stand-in on the test computer, so no VPN is needed) |
| [`JsonTest.kt`](src/test/kotlin/com/runz/data/JsonTest.kt) | Names with quotes, backslashes and other odd characters come through unchanged |
| [`privacy/RunSummaryHasNoRouteTest.kt`](src/test/kotlin/com/runz/data/privacy/RunSummaryHasNoRouteTest.kt) | Ellia's: checks that a run summary has no field that could hold positions, because our project plan says GPS routes are never stored or uploaded |

What the storage has to do is in the comment at the top of `InMemoryRunRepository.kt`.

Run only these tests:

```
./gradlew :data:test
```

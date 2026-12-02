# data

Where run summaries are kept, and the code that talks to Divs's server. It implements `RunRepository` and `Leaderboard` from [`core/`](../core/). Owner: Divs. The server code is Ilias's, and so are the privacy tests.

| File | What it does |
|---|---|
| [`ServerConfig.kt`](src/main/kotlin/com/runz/data/ServerConfig.kt) | Where Divs's server is (`https://runz-api.runz.site/api/v1`, no VPN needed), the name of the `X-User-Ref` header, and the Cloudflare Access token sent on every request (`ServerAccess`; the token comes from the build, never from the repo) |
| [`InstallRef.kt`](src/main/kotlin/com/runz/data/InstallRef.kt) | This install's own reference on the server: a random ID, made the first time a score or a run summary is sent and kept on the phone. It goes in `X-User-Ref`, so each phone has its own line on a board |
| [`HttpRunRepository.kt`](src/main/kotlin/com/runz/data/HttpRunRepository.kt) | Sends each finished run to `POST /runs`, under this install's reference, and keeps a copy in memory. Without a network the run stays in memory and nothing crashes |
| [`HttpLeaderboard.kt`](src/main/kotlin/com/runz/data/HttpLeaderboard.kt) | Sends a score to `POST /leaderboard`, under this install's reference, and reads a game mode's board from `GET /leaderboard` (no reference). Both throw when the server can't be reached; the app handles that |
| [`Json.kt`](src/main/kotlin/com/runz/data/Json.kt) | Just enough JSON to write a request safely and read the server's answers, with no extra library |
| [`InMemoryRunRepository.kt`](src/main/kotlin/com/runz/data/InMemoryRunRepository.kt) | A fake `RunRepository`: keeps summaries in memory only, so they're gone when the app closes |
| [`InMemoryRunRepositoryTest.kt`](src/test/kotlin/com/runz/data/InMemoryRunRepositoryTest.kt) | Tests for the fake |
| [`HttpRunRepositoryTest.kt`](src/test/kotlin/com/runz/data/HttpRunRepositoryTest.kt), [`HttpLeaderboardTest.kt`](src/test/kotlin/com/runz/data/HttpLeaderboardTest.kt) | What is sent to the server and how its answers are read, against `FakeServer` (a stand-in on the test computer, so no VPN is needed) |
| [`JsonTest.kt`](src/test/kotlin/com/runz/data/JsonTest.kt) | Names with quotes, backslashes and other odd characters come through unchanged |
| [`InstallRefTest.kt`](src/test/kotlin/com/runz/data/InstallRefTest.kt) | The reference is made at the first send and stays the same, two installs get different ones, scores and runs go under it, and reading a board sends none and makes none |
| [`ServerAccessTest.kt`](src/test/kotlin/com/runz/data/ServerAccessTest.kt) | Every request carries the access token, a build without one sends none, and the secret is never printed |
| [`privacy/RunSummaryHasNoRouteTest.kt`](src/test/kotlin/com/runz/data/privacy/RunSummaryHasNoRouteTest.kt) | Ellia's: checks that a run summary has no field that could hold positions, because our project plan says GPS routes are never stored or uploaded |

What the storage has to do is in the comment at the top of `InMemoryRunRepository.kt`.

Run only these tests:

```
./gradlew :data:test
```

**The access token:** Divs's server is behind Cloudflare Access, so the app needs its token to build a working APK. It's never in git. Put it in `local.properties` or `~/.gradle/gradle.properties` as `runz.cfAccessClientId=…` and `runz.cfAccessClientSecret=…` (ask Divs or Raf for the values, in a private message). Without it the app builds and the tests pass, but the server says no.

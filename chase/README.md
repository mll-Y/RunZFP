# chase

The chase: where the zombies are and how they move toward the runner. It implements `ChaseEngine` from [`core/`](../core/). Plain Kotlin, so its tests run on any laptop in seconds. Owner: Denzel.

| File | What it does |
|---|---|
| [`SimpleChaseEngine.kt`](src/main/kotlin/com/runz/chase/SimpleChaseEngine.kt) | A fake chase: three zombies walk straight at the runner at 2 m/s. All its numbers are placeholders |
| [`SimpleChaseEngineTest.kt`](src/test/kotlin/com/runz/chase/SimpleChaseEngineTest.kt) | Tests for the fake |
| [`TracePlaybackExampleTest.kt`](src/test/kotlin/com/runz/chase/TracePlaybackExampleTest.kt) | Plays the sample route through the chase, fix by fix. An example to copy for trace tests |

What the real chase has to do, with the requirement IDs, is in the comment at the top of `SimpleChaseEngine.kt`.

Run only these tests:

```
./gradlew :chase:test
```

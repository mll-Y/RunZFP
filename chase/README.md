# chase

The chase: where the zombies are and how they move toward the runner. It implements `ChaseEngine` from [`core/`](../core/). Plain Kotlin, so its tests run on any laptop in seconds. Owner: Denzel.

| File | What it does |
|---|---|
| [`SimpleChaseEngine.kt`](src/main/kotlin/com/runz/chase/SimpleChaseEngine.kt) | A fake chase: three zombies walk straight at the runner at 2 m/s. All its numbers are placeholders |
| [`SimpleChaseEngineTest.kt`](src/test/kotlin/com/runz/chase/SimpleChaseEngineTest.kt) | Tests for the fake |
| [`TracePlaybackExampleTest.kt`](src/test/kotlin/com/runz/chase/TracePlaybackExampleTest.kt) | Plays the sample route through the chase, fix by fix. An example to copy for trace tests |
| [`prototype/zombie-ai-js/`](prototype/zombie-ai-js/) | Denzel's JavaScript prototype of the chase, with its own tests: route prediction, tactics, the difficulty levels, and the Endless and Supply run modes. A reference for porting to Kotlin. Gradle doesn't build or test it |

What the real chase has to do, with the requirement IDs, is in the comment at the top of `SimpleChaseEngine.kt`.

The prototype's tests run with Node.js. Run them from inside its folder, because `test-combined.js` reads `qtable.json` from the current folder (and `train-rl.js` writes it there):

```
cd chase/prototype/zombie-ai-js
node test-modes.js
node test-difficulties.js
node test-combined.js
```

Run only the Kotlin tests:

```
./gradlew :chase:test
```

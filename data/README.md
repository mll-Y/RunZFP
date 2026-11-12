# data

Where run summaries are kept. It implements `RunRepository` from [`core/`](../core/). Owner: Divs. The privacy tests in it are Ellia's.

| File | What it does |
|---|---|
| [`InMemoryRunRepository.kt`](src/main/kotlin/com/runz/data/InMemoryRunRepository.kt) | A fake `RunRepository`: keeps summaries in memory only, so they're gone when the app closes |
| [`InMemoryRunRepositoryTest.kt`](src/test/kotlin/com/runz/data/InMemoryRunRepositoryTest.kt) | Tests for the fake |
| [`privacy/RunSummaryHasNoRouteTest.kt`](src/test/kotlin/com/runz/data/privacy/RunSummaryHasNoRouteTest.kt) | Ellia's: checks that a run summary has no field that could hold positions, because our project plan says GPS routes are never stored or uploaded |

What the real storage has to do is in the comment at the top of `InMemoryRunRepository.kt`.

Run only these tests:

```
./gradlew :data:test
```

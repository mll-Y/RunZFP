package com.runz.data

import com.runz.core.RunSummary
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class InMemoryRunRepositoryTest {
    @Test
    fun keepsSavedSummariesInOrder() = runTest {
        val repository = InMemoryRunRepository()
        val first = RunSummary(startedAtMs = 1, durationS = 60, distanceM = 180.0, escaped = true, zombiesEscaped = 3)
        val second = first.copy(startedAtMs = 2, escaped = false, zombiesEscaped = 0)

        repository.save(first)
        repository.save(second)

        assertEquals(listOf(first, second), repository.all())
    }
}

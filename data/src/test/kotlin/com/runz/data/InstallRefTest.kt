package com.runz.data

import com.runz.core.GameMode
import com.runz.core.RunSummary
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Each install has its own reference on Divs's server (2 Dec 2026). Before, every phone sent the same
 * `demo-device-001`, so the server took all phones for one player and they shared one line on each board.
 */
class InstallRefTest {
    /** The phone's settings file, as a variable. */
    private class Phone(var kept: String? = null) {
        fun ref(): String = refOrNew(saved = kept, save = { kept = it })
    }

    @Test
    fun theFirstUseMakesAReferenceAndItStaysTheSame() {
        val phone = Phone()
        val first = phone.ref()

        assertEquals(first, phone.kept) // kept on the phone
        assertEquals(first, phone.ref())
        assertEquals(first, phone.ref())
    }

    @Test
    fun nothingIsMadeOrKeptUntilItsNeeded() {
        assertNull(Phone().kept)
    }

    @Test
    fun twoInstallsGetDifferentReferences() {
        assertNotEquals(Phone().ref(), Phone().ref())
    }

    @Test
    fun theReferenceIsRandomAndSaysNothingAboutThePhone() {
        val ref = Phone().ref()
        assertEquals(ref, java.util.UUID.fromString(ref).toString()) // a UUID, nothing else
        assertNotEquals("demo-device-001", ref)
    }

    @Test
    fun anEmptyKeptReferenceIsReplaced() {
        val phone = Phone(kept = " ")
        assertTrue(phone.ref().isNotBlank())
        assertEquals(phone.ref(), phone.kept)
    }

    @Test
    fun twoPhonesSharingScoresGoUnderTheirOwnReferences() = runTest {
        FakeServer(201, """{"ok":true}""").use { server ->
            HttpLeaderboard(userRef = { "berks-phone" }, baseUrl = server.baseUrl).submit("Berk", 205, GameMode.Endless)
            HttpLeaderboard(userRef = { "rafs-phone" }, baseUrl = server.baseUrl).submit("Raf", 25, GameMode.Endless)

            assertEquals(listOf("berks-phone", "rafs-phone"), server.requests.map { it.headers["x-user-ref"] })
        }
    }

    @Test
    fun readingABoardSendsNoReferenceAndMakesNone() = runTest {
        FakeServer(200, """{"entries":[]}""").use { server ->
            val phone = Phone()
            HttpLeaderboard(userRef = phone::ref, baseUrl = server.baseUrl).top(GameMode.Endless, 10)

            assertNull(server.requests.single().headers["x-user-ref"])
            assertNull(phone.kept) // opening Home doesn't give the phone a reference
        }
    }

    @Test
    fun everyRunRequestGoesUnderThisInstallsReference() = runTest {
        FakeServer(200, """{"ok":true}""").use { server ->
            val runs = HttpRunRepository(userRef = { "rafs-phone" }, baseUrl = server.baseUrl)
            runs.save(
                RunSummary(runId = "r1", startedAtMs = 0, durationS = 60, distanceM = 200.0, escaped = false, zombiesEscaped = 0),
            )
            runs.all()
            runs.delete("r1")

            assertEquals(listOf("POST", "GET", "DELETE"), server.requests.map { it.method })
            assertTrue(server.requests.all { it.headers["x-user-ref"] == "rafs-phone" })
        }
    }
}

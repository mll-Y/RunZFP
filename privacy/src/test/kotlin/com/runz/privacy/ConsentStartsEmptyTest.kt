package com.runz.privacy

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * One example consent test, from Ilias's consent rules (17 Nov 2026): tick boxes start empty,
 * and withdrawing is as easy as giving consent.
 *
 * TODO(Ilias): own and extend the consent tests.
 */
class ConsentStartsEmptyTest {
    @Test
    fun nothingIsAgreedBeforeTheRunnerChooses() = runTest {
        val consent = InMemoryConsentStore().consent.first()
        assertFalse(consent.oldEnough)
        assertFalse(consent.agreed)
    }

    @Test
    fun withdrawnConsentIsSaved() = runTest {
        val store = InMemoryConsentStore()
        store.save(Consent(oldEnough = true, agreed = true))
        store.save(Consent(oldEnough = true, agreed = false))
        assertEquals(Consent(oldEnough = true, agreed = false), store.consent.first())
    }
}

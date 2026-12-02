package com.runz.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The summary's "share run data" button: what it says and when it can be tapped. */
class ShareStatusTest {
    @Test
    fun theButtonSaysShareRunDataUntilTheRunIsShared() {
        assertEquals("share run data", ShareStatus.Ready.label)
    }

    @Test
    fun aRunBeingSentOrAlreadySentCantBeTappedAgain() {
        assertFalse(ShareStatus.Sending.canTap)
        assertFalse(ShareStatus.Shared.canTap)
    }

    @Test
    fun theOthersCanBeTapped() {
        assertTrue(ShareStatus.Ready.canTap)     // sends the score
        assertTrue(ShareStatus.NeedsName.canTap) // opens Settings to set a name
        assertTrue(ShareStatus.Failed.canTap)    // tries again
    }

    @Test
    fun everyStatusSaysSomethingDifferent() {
        assertEquals(ShareStatus.entries.size, ShareStatus.entries.map { it.label }.toSet().size)
    }
}

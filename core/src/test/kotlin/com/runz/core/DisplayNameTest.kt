package com.runz.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayNameTest {
    @Test
    fun aNameIsKeptAsTypedApartFromTheEnds() {
        assertEquals("swift otter", DisplayName.clean("  swift otter "))
        assertEquals("Zoë-42", DisplayName.clean("Zoë-42"))
    }

    @Test
    fun nothingButSpacesMeansNoName() {
        assertNull(DisplayName.clean(""))
        assertNull(DisplayName.clean("   \n\t "))
    }

    @Test
    fun lineBreaksAndRunsOfSpacesBecomeOneSpace() {
        assertEquals("a b c", DisplayName.clean("a\nb  \t c"))
        assertEquals("a b", DisplayName.clean("a\u0000b"))
    }

    @Test
    fun aLongNameIsCutToTheMaximum() {
        val cut = DisplayName.clean("abcdefghijklmnopqrstuvwxyz")
        assertEquals("abcdefghijklmnopqrst", cut)
        assertEquals(DisplayName.MAX_LENGTH, cut!!.length)
        // Cut where a space falls: the space at the end goes too.
        assertEquals("abcdefghijklmnopqrs", DisplayName.clean("abcdefghijklmnopqrs tuv"))
    }

    @Test
    fun anEmojiIsNeverCutInHalf() {
        val name = "a".repeat(DisplayName.MAX_LENGTH - 1) + "🧟" // 19 letters, then a zombie emoji
        assertEquals("a".repeat(DisplayName.MAX_LENGTH - 1), DisplayName.clean(name))
    }
}

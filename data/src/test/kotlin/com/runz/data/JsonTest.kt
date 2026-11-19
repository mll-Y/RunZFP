package com.runz.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class JsonTest {

    @Test
    fun aStringComesBackTheSameAfterWritingAndReading() {
        val tricky = "quote \" backslash \\ slash / newline \n tab \t bell \u0007 é 走"
        assertEquals(tricky, Json.parse(Json.string(tricky)))
        assertEquals("\"a\\\"b\\\\c\\n\\u0007\"", Json.string("a\"b\\c\n\u0007"))
    }

    @Test
    fun readsObjectsArraysNumbersAndWords() {
        val parsed = Json.parse(""" { "a": [1, -2.5, 3e2], "b": {"c": null, "d": true, "e": false}, "f": "é\/" } """)
        assertEquals(
            mapOf("a" to listOf(1.0, -2.5, 300.0), "b" to mapOf("c" to null, "d" to true, "e" to false), "f" to "é/"),
            parsed,
        )
        assertEquals(emptyList<Any?>(), Json.parse("[]"))
        assertEquals(emptyMap<String, Any?>(), Json.parse("{ }"))
    }

    @Test
    fun rejectsWhatIsNotJson() {
        listOf("", "{", "[1,", "{\"a\" 1}", "nope", "\"open", "[1] 2", "{\"a\":1,}").forEach { text ->
            assertThrows(text, IllegalArgumentException::class.java) { Json.parse(text) }
        }
    }
}

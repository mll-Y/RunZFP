package com.runz.data

/**
 * Just enough JSON for Divs's server: writing a string safely, and reading the server's answers.
 * data/ needs no extra library this way (Android's own org.json isn't there in unit tests).
 */
internal object Json {
    /** [value] as a JSON string, quotes included, with quotes, backslashes and control characters escaped. */
    fun string(value: String): String = buildString {
        append('"')
        for (c in value) {
            when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c == '\n' -> append("\\n")
                c == '\r' -> append("\\r")
                c == '\t' -> append("\\t")
                c < ' ' -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
                else -> append(c)
            }
        }
        append('"')
    }

    /**
     * Reads [text]. Objects become `Map<String, Any?>`, arrays `List<Any?>` and numbers `Double`; strings,
     * true, false and null stay as they are. Throws [IllegalArgumentException] when [text] isn't JSON.
     */
    fun parse(text: String): Any? {
        val reader = Reader(text)
        val value = reader.value()
        reader.skipSpace()
        require(reader.pos == text.length) { "Unexpected text at ${reader.pos}" }
        return value
    }

    private class Reader(private val s: String) {
        var pos = 0

        fun skipSpace() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun value(): Any? {
            skipSpace()
            require(pos < s.length) { "Unexpected end" }
            val c = s[pos]
            return when {
                c == '{' -> obj()
                c == '[' -> arr()
                c == '"' -> str()
                c == 't' -> word("true", true)
                c == 'f' -> word("false", false)
                c == 'n' -> word("null", null)
                c == '-' || c.isDigit() -> num()
                else -> throw IllegalArgumentException("Unexpected '$c' at $pos")
            }
        }

        private fun next(): Char {
            require(pos < s.length) { "Unexpected end" }
            return s[pos++]
        }

        private fun expect(c: Char) {
            skipSpace()
            val got = next()
            require(got == c) { "Expected '$c' at ${pos - 1}, got '$got'" }
        }

        private fun word(w: String, v: Any?): Any? {
            require(s.startsWith(w, pos)) { "Expected $w at $pos" }
            pos += w.length
            return v
        }

        private fun num(): Double {
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] in "+-.eE")) pos++
            return s.substring(start, pos).toDoubleOrNull() ?: throw IllegalArgumentException("Bad number at $start")
        }

        private fun str(): String {
            expect('"')
            val out = StringBuilder()
            while (true) {
                when (val c = next()) {
                    '"' -> return out.toString()
                    '\\' -> when (val e = next()) {
                        '"', '\\', '/' -> out.append(e)
                        'b' -> out.append('\b')
                        'f' -> out.append('\u000C')
                        'n' -> out.append('\n')
                        'r' -> out.append('\r')
                        't' -> out.append('\t')
                        'u' -> {
                            require(pos + 4 <= s.length) { "Unexpected end" }
                            out.append(s.substring(pos, pos + 4).toInt(16).toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Bad escape '\\$e' at ${pos - 1}")
                    }
                    else -> out.append(c)
                }
            }
        }

        private fun arr(): List<Any?> {
            expect('[')
            val out = mutableListOf<Any?>()
            skipSpace()
            if (pos < s.length && s[pos] == ']') {
                pos++
                return out
            }
            while (true) {
                out += value()
                skipSpace()
                when (next()) {
                    ',' -> continue
                    ']' -> return out
                    else -> throw IllegalArgumentException("Expected ',' or ']' at ${pos - 1}")
                }
            }
        }

        private fun obj(): Map<String, Any?> {
            expect('{')
            val out = LinkedHashMap<String, Any?>()
            skipSpace()
            if (pos < s.length && s[pos] == '}') {
                pos++
                return out
            }
            while (true) {
                skipSpace()
                val key = str()
                expect(':')
                out[key] = value()
                skipSpace()
                when (next()) {
                    ',' -> continue
                    '}' -> return out
                    else -> throw IllegalArgumentException("Expected ',' or '}' at ${pos - 1}")
                }
            }
        }
    }
}

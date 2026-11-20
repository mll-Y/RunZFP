package com.runz.core

/**
 * The runner's display name on the leaderboard (FR-15): a nickname they choose in the settings.
 * Setting one is how the runner agrees to be on the leaderboard, so with no name no score is sent
 * (Rafiq, 17 Nov 2026; Ellia's rules: the leaderboard is optional, under a nickname).
 */
object DisplayName {
    /** The longest name that's kept. Divs's server sets no limit; 20 characters fit on one line of a board. */
    const val MAX_LENGTH = 20

    /**
     * [input] as it's kept and sent: line breaks and other control characters become spaces, a run of spaces
     * becomes one, the ends are trimmed, and it's cut to [MAX_LENGTH]. Null when nothing is left, which means
     * the runner isn't on the leaderboard.
     */
    fun clean(input: String): String? {
        val oneLine = input.map { if (it.isISOControl()) ' ' else it }.joinToString("")
        var name = oneLine.replace(SPACES, " ").trim().take(MAX_LENGTH)
        // Don't keep half of a character that takes two (most emoji).
        if (name.isNotEmpty() && name.last().isHighSurrogate()) name = name.dropLast(1)
        return name.trimEnd().ifEmpty { null }
    }

    private val SPACES = Regex("\\s+")
}

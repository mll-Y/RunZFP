package com.runz.leaderboard

import android.content.Context
import androidx.core.content.edit
import com.runz.core.DisplayName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps the runner's display name (FR-15) on the phone, in the app's private settings file. Nothing else is kept
 * in it, and it's never backed up (see the backup rules in res/xml). ScoreSender reads it when the runner shares a
 * run. Removing the name takes the runner off the leaderboard: no more scores are sent.
 */
class DisplayNameStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val saved = MutableStateFlow(prefs.getString(KEY, null))

    /** The saved name, or null when the runner hasn't set one. The settings screen shows it. */
    val name: StateFlow<String?> = saved.asStateFlow()

    /** The saved name now, or null. */
    fun get(): String? = saved.value

    /**
     * Saves [input] as [DisplayName.clean] makes it, or removes the name when nothing is left.
     * Gives back what was saved.
     */
    fun set(input: String): String? {
        val name = DisplayName.clean(input)
        prefs.edit { if (name == null) remove(KEY) else putString(KEY, name) }
        saved.value = name
        return name
    }

    private companion object {
        const val FILE = "settings"
        const val KEY = "display_name"
    }
}

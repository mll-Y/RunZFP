package com.runz.run

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether a run plays sound cues and vibrates (FR-18), set in the settings. Both are on until the runner turns them
 * off (Rafiq, 7 Dec 2026). Kept in its own private file on the phone, never backed up (see the backup rules in
 * res/xml). RunService reads them at every cue, so a change counts straight away, also during a run.
 */
class CueSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val soundOn = MutableStateFlow(prefs.getBoolean(SOUND, true))
    private val vibrationOn = MutableStateFlow(prefs.getBoolean(VIBRATION, true))

    /** Sound cues on. The settings screen shows it. */
    val sound: StateFlow<Boolean> = soundOn.asStateFlow()

    /** Vibration on. The settings screen shows it. */
    val vibration: StateFlow<Boolean> = vibrationOn.asStateFlow()

    fun setSound(on: Boolean) {
        prefs.edit { putBoolean(SOUND, on) }
        soundOn.value = on
    }

    fun setVibration(on: Boolean) {
        prefs.edit { putBoolean(VIBRATION, on) }
        vibrationOn.value = on
    }

    private companion object {
        const val FILE = "cues"
        const val SOUND = "sound"
        const val VIBRATION = "vibration"
    }
}

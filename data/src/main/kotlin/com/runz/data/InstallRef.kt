package com.runz.data

import android.content.Context
import java.util.UUID

/**
 * This install's own reference on Divs's server: what `X-User-Ref` carries when the phone sends something of the
 * runner's, a score or a run summary (Divs, 2 Dec 2026). The server keeps one leaderboard line per reference, so
 * each phone needs its own. Until then every phone sent the same `demo-device-001`, and all phones shared one line.
 *
 * It's a random ID (a UUID), not made from anything on the phone, so it says nothing about the phone or the runner.
 * But it stays the same, so on the server it ties this install's scores and run summaries together.
 *
 * It's made the first time something is sent, not when the app is first opened, and kept in the app's private
 * settings file. That file is never backed up or copied to a new phone (the backup rules in app/res/xml), so a
 * reinstall or a new phone gets a new reference.
 */
class InstallRef(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** The reference: the one kept on the phone, or a new one that's kept from now on. */
    fun get(): String = synchronized(lock) {
        refOrNew(saved = preferences.getString(KEY, null), save = { preferences.edit().putString(KEY, it).apply() })
    }

    private companion object {
        const val FILE = "server_reference"
        const val KEY = "user_ref"

        /** One lock for the whole app, so two first sends at the same moment can't each make a reference. */
        val lock = Any()
    }
}

/** [saved] if the phone has a reference, or else a [new] one, handed to [save] to keep. */
internal fun refOrNew(
    saved: String?,
    new: () -> String = { UUID.randomUUID().toString() },
    save: (String) -> Unit,
): String = saved?.takeIf { it.isNotBlank() } ?: new().also(save)

package com.runz.run

import com.runz.chase.ChaseModel
import com.runz.chase.ChaseModelText
import java.io.File
import java.io.IOException

/**
 * The routes learning file: what the zombies learned between runs, in the app's private storage (Rafiq, 19 Nov 2026:
 * stored locally). Only on the phone: it's never sent, and the app has no backups (`docs/decisions.md`, "No backups").
 */
class ChaseModelFile(private val file: File) {
    /** What the zombies learned so far, or null on a first run, or if the file can't be read. */
    fun load(): ChaseModel? = try {
        if (file.exists()) ChaseModelText.read(file.readText()) else null
    } catch (e: IOException) {
        null
    }

    /** Replaces the file in one step, so a crash halfway through can't leave half a file. */
    fun save(model: ChaseModel) {
        try {
            val temp = File(file.parentFile, "${file.name}.new")
            temp.writeText(ChaseModelText.write(model))
            if (!temp.renameTo(file)) temp.delete()
        } catch (e: IOException) {
            // Not saved: the next run learns from what was kept before.
        }
    }
}

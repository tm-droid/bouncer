package com.tanush.bouncer.data.repository

import android.util.Log
import io.sentry.Sentry
import java.io.File

// The disk caches that are whole JSON files in the app's cache directory. Call from a background thread.

private const val TAG = "JsonFiles"

/** [file] decoded, or null when there is none or it cannot be read. */
internal fun <T> readJsonFile(file: File, decode: (String) -> T): T? {
    if (!file.isFile) return null
    return try {
        decode(file.readText())
    } catch (e: Exception) {
        // An unreadable file is a cache miss. It is deleted so it is not re-read every launch.
        Log.w(TAG, "Unreadable ${file.name}", e)
        Sentry.captureException(e)
        file.delete()
        null
    }
}

internal fun writeJsonFile(file: File, json: String) {
    try {
        file.parentFile?.mkdirs()
        // Written beside the file and renamed over it, so a kill mid-write cannot leave half.
        val staging = File(file.parentFile, "${file.name}.tmp")
        staging.writeText(json)
        if (!staging.renameTo(file)) staging.delete()
    } catch (e: Exception) {
        Log.w(TAG, "Could not save ${file.name}", e)
        Sentry.captureException(e)
    }
}

/** Keeps the [keep] most recently written files whose name starts with [prefix]. */
internal fun pruneJsonFiles(directory: File?, prefix: String, keep: Int) {
    val files = directory?.listFiles { f -> f.name.startsWith(prefix) && f.name.endsWith(".json") } ?: return
    files.sortedByDescending { it.lastModified() }.drop(keep).forEach { it.delete() }
}

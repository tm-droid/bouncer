package com.tanush.bouncer.services

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.tanush.bouncer.utils.sentryBreadcrumb
import io.sentry.Sentry
import io.sentry.SentryLevel
import java.io.File
import java.io.IOException

/**
 * The global topic every install used to join. `match-sync` sent it a message whenever the number
 * of live matches anywhere changed, many times a day in season, and each one cold-started the app
 * on every phone to refresh a widget most of them did not have and run a poll that exited at once.
 * Alerts for a followed match go to that match's own topic (`match_{id}`), which stays.
 */
internal const val LEGACY_LIVE_UPDATES_TOPIC = "cricket-live-updates"

/** Leaves an FCM topic and reports whether that succeeded. Replaced in tests. */
internal fun interface TopicLeaver {
    fun leave(topic: String, onComplete: (succeeded: Boolean) -> Unit)
}

/**
 * Takes this install off [LEGACY_LIVE_UPDATES_TOPIC], once. Nothing subscribes to it any more, but a
 * membership made by an older build lasts until it is left.
 */
internal object LegacyLiveTopic {
    private const val TAG = "LegacyLiveTopic"

    // No-backup: a topic membership belongs to this device's FCM registration, so the record of
    // having left it must not be restored onto another phone.
    private const val LEFT_MARKER = "legacy_live_topic_left"

    fun leaveOnce(context: Context): Boolean = leaveOnce(context.noBackupFilesDir, FirebaseTopicLeaver)

    /**
     * Asks to leave unless already done. The marker is written only on success, so a failure (no
     * Play services, offline past FCM's own retry) is retried on the next start. Returns whether a
     * request was made.
     */
    internal fun leaveOnce(markerDir: File, leaver: TopicLeaver): Boolean {
        val marker = File(markerDir, LEFT_MARKER)
        if (marker.exists()) return false
        leaver.leave(LEGACY_LIVE_UPDATES_TOPIC) { succeeded ->
            if (succeeded) {
                recordLeft(marker)
            } else {
                sentryBreadcrumb("fcm", "Leaving $LEGACY_LIVE_UPDATES_TOPIC failed; retrying next start", SentryLevel.WARNING)
            }
        }
        return true
    }

    private fun recordLeft(marker: File) {
        try {
            marker.createNewFile()
        } catch (e: IOException) {
            // Costs one more unsubscribe on the next start, which is harmless; reported because a
            // no-backup directory that cannot be written is not.
            Log.w(TAG, "Could not record leaving $LEGACY_LIVE_UPDATES_TOPIC", e)
            Sentry.captureException(e)
        }
    }

    private object FirebaseTopicLeaver : TopicLeaver {
        override fun leave(topic: String, onComplete: (succeeded: Boolean) -> Unit) {
            FirebaseMessaging.getInstance().unsubscribeFromTopic(topic).addOnCompleteListener { task ->
                if (!task.isSuccessful) Log.w(TAG, "unsubscribe $topic failed", task.exception)
                onComplete(task.isSuccessful)
            }
        }
    }
}

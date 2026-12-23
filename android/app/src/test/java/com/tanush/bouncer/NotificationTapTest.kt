package com.tanush.bouncer

import android.content.Intent
import com.tanush.bouncer.utils.NotificationHelper
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A notification tapped while the app is open must reach the running activity's `onNewIntent`,
 * keeping the reader's back stack and tab. With the default launch mode, CLEAR_TOP finished the
 * activity and started a new one, and the Live Update's flagless intent could stack a second copy.
 */
class NotificationTapTest {

    @Test
    fun `taps reuse the running activity`() {
        assertEquals(Intent.FLAG_ACTIVITY_SINGLE_TOP, NotificationHelper.TAP_FLAGS and Intent.FLAG_ACTIVITY_SINGLE_TOP)
        assertEquals(Intent.FLAG_ACTIVITY_CLEAR_TOP, NotificationHelper.TAP_FLAGS and Intent.FLAG_ACTIVITY_CLEAR_TOP)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, NotificationHelper.TAP_FLAGS and Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Test
    fun `the main activity is single-top`() {
        val manifest = locate("app/src/main/AndroidManifest.xml").readText()
        val activity = Regex("""<activity\s[^>]*android:name="\.BouncerActivity"[^>]*>""").find(manifest)?.value
        assertTrue("BouncerActivity not found in the manifest", activity != null)
        assertTrue(activity!!.contains("""android:launchMode="singleTop""""))
    }

    @Test
    fun `every notification that opens the app uses the shared flags`() {
        val sources = listOf(
            "app/src/main/kotlin/com/tanush/bouncer/services/BouncerFirebaseMessagingService.kt",
            "app/src/main/kotlin/com/tanush/bouncer/liveactivity/LiveUpdateNotifier.kt",
            "app/src/main/kotlin/com/tanush/bouncer/utils/NotificationHelper.kt",
        )
        sources.forEach { path ->
            val text = locate(path).readText()
            assertTrue("$path does not use TAP_FLAGS", text.contains("TAP_FLAGS"))
            assertTrue("$path still builds its own tap flags", !text.contains("FLAG_ACTIVITY_CLEAR_TASK"))
        }
    }

    private fun locate(relativePath: String): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relativePath)
            if (candidate.exists()) return candidate
            dir = dir.parentFile
        }
        error("could not find $relativePath from ${System.getProperty("user.dir")}")
    }
}
